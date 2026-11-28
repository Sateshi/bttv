#!/usr/bin/env python3
"""Find the 32.2.0 counterpart of a 19.0.1 class from obfuscation-proof features.

usage:
  python -I porting/tools/match.py OLD.pkl NEW.pkl <class> [<class> ...] [-n N] [-v]
  python -I porting/tools/match.py OLD.pkl NEW.pkl --targets patches|stubs [-n N]
  python -I porting/tools/match.py OLD.pkl NEW.pkl --show-new <descriptor>   # dump a new class
  python -I porting/tools/match.py OLD.pkl NEW.pkl --grep-string <text>       # new classes with that literal
  python -I porting/tools/match.py OLD.pkl NEW.pkl --grep-res <type/name>     # new classes using that resource

<class> is a descriptor (Ltv/twitch/Foo;) or a dotted name (tv.twitch.Foo).
Indexes come from smali_index.py.

Features compared (names of obfuscated types are replaced by "?"):
  strings (x3), resource names (x3), calls to stable methods (x2),
  method shapes (x1.5), field types (x1), super/interfaces (x1).
A type is "stable" when it is a framework type (not defined in the app) or a
class whose readable name exists in both versions.
"""
import collections
import math
import os
import pickle
import re
import sys

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RE_TYPE = re.compile(r"\[*(L[^;]+;|[ZBSCIJFDV])")
W = {"S": 3.0, "R": 3.0, "T": 2.5, "C": 2.0, "M": 1.5, "F": 1.0, "H": 1.0}


def descriptor(name):
    if name.startswith("L") and name.endswith(";"):
        return name
    return "L" + name.replace(".", "/") + ";"


def readable(desc):
    """Heuristic: looks like a real (non-obfuscated) class name."""
    inner = desc[1:-1]
    if "/" not in inner:
        return False
    last = inner.rsplit("/", 1)[1].split("$")[0]
    return len(last) > 3


class Side:
    def __init__(self, path):
        with open(path, "rb") as fh:
            d = pickle.load(fh)
        self.classes = d["classes"]
        self.public = d["public"]
        self.root = d["root"]


def build_stable(old, new):
    both = {c for c in old.classes if c in new.classes and readable(c)}
    defined = set(old.classes) | set(new.classes)
    return both, defined


class Norm:
    """Type normalizer for one side. `known` maps a type of this side to a
    name shared by both sides (identity for stable types, the new name for
    types confirmed in mapping.tsv)."""

    def __init__(self, stable, defined, known):
        self.stable, self.defined, self.known = stable, defined, known

    def __call__(self, t):
        dims = len(t) - len(t.lstrip("["))
        base = t[dims:]
        if len(base) == 1:
            return t
        if base in self.known:
            return "[" * dims + self.known[base]
        if base in self.stable or base not in self.defined:
            return t
        return "[" * dims + "?"


def norm_type(t, norm):
    return norm(t)


def norm_desc(desc, norm):
    # "(Lfoo;I)Lbar;" -> normalized
    out = []
    for m in RE_TYPE.finditer(desc):
        out.append(norm(m.group(0)))
    if ")" in desc:
        n_params = len(RE_TYPE.findall(desc.split(")")[0]))
        return "(" + "".join(out[:n_params]) + ")" + "".join(out[n_params:])
    return "".join(out)


def features(c, norm):
    stable, defined = norm.stable, norm.defined
    f = {"S": collections.Counter(c["strings"]), "R": collections.Counter(c["res"])}
    calls = collections.Counter()
    for call in c["calls"]:
        owner, rest = call.split(";->", 1)
        owner += ";"
        if owner in norm.known or owner in stable or owner not in defined:
            name, desc = rest.split("(", 1)
            keep_name = owner in stable or owner not in defined
            calls[norm(owner) + "->" + (name if keep_name else "") + norm_desc("(" + desc, norm)] += 1
    f["C"] = calls
    meth = collections.Counter()
    for flags, sig in c["methods"]:
        name, desc = sig.split("(", 1)
        nd = norm_desc("(" + desc, norm)
        static = "static" in flags.split()
        meth[("s" if static else "i") + nd] += 1
        if len(name) > 3 and not name.startswith("access$"):
            meth[name + nd] += 1
    f["M"] = meth
    f["F"] = collections.Counter(("s" if "static" in fl.split() else "i") + norm(t) for fl, _, t in c["fields"])
    h = collections.Counter()
    if c["super"]:
        h["super:" + norm(c["super"])] += 1
    for i in c["interfaces"]:
        h["impl:" + norm(i)] += 1
    for kw in ("enum", "interface", "abstract", "final"):
        if kw in c["flags"].split():
            h["flag:" + kw] += 1
    f["H"] = h
    # referenced types that are meaningful on both sides (mapped or readable app classes)
    f["T"] = collections.Counter(norm(t) for t in c["refs"]
                                 if t in norm.known or (t in stable and t in defined))
    return f


def sim(a, b):
    if not a and not b:
        return 0.0
    inter = sum((a & b).values())
    union = sum((a | b).values())
    return inter / union if union else 0.0


def load_mapping(path):
    m = {}
    if path and os.path.exists(path):
        with open(path, encoding="utf-8") as fh:
            for line in fh:
                if not line.strip() or line.startswith("#"):
                    continue
                cols = line.rstrip("\r\n").split("\t")
                if len(cols) >= 2 and cols[1].startswith("L"):
                    m[cols[0]] = cols[1]
    return m


class Matcher:
    def __init__(self, old_pkl, new_pkl, mapping=os.path.join(REPO, "porting", "mapping.tsv")):
        self.old, self.new = Side(old_pkl), Side(new_pkl)
        self.stable, self.defined = build_stable(self.old, self.new)
        self.mapping = load_mapping(mapping)
        self.norm_old = Norm(self.stable, self.defined, self.mapping)
        self.norm_new = Norm(self.stable, self.defined, {v: v for v in self.mapping.values()})
        self._newf = {}
        self.refinv = collections.defaultdict(set)
        mapped_new = set(self.mapping.values())
        for name, c in self.new.classes.items():
            for t in c["refs"]:
                if t in mapped_new:
                    self.refinv[t].add(name)
        # inverted index on rare-ish tokens of the new side
        self.inv = collections.defaultdict(set)
        for name, c in self.new.classes.items():
            for s in c["strings"]:
                self.inv["S" + s].add(name)
            for r in c["res"]:
                self.inv["R" + r].add(name)
        self.shape = collections.defaultdict(set)
        for name, c in self.new.classes.items():
            self.shape[self._shape_key(c)].add(name)

    def _shape_key(self, c):
        return ((c["super"] or "") if (c["super"] or "") in self.stable else "?", len(c["methods"]) // 3, len(c["fields"]) // 3)

    def nf(self, name):
        if name not in self._newf:
            self._newf[name] = features(self.new.classes[name], self.norm_new)
        return self._newf[name]

    def candidates(self, oc):
        cands = collections.Counter()
        for s in oc["strings"]:
            hits = self.inv.get("S" + s, ())
            if 0 < len(hits) <= 50:
                for h in hits:
                    cands[h] += 1.0 / math.log2(1 + len(hits))
        for r in oc["res"]:
            hits = self.inv.get("R" + r, ())
            if 0 < len(hits) <= 50:
                for h in hits:
                    cands[h] += 1.0 / math.log2(1 + len(hits))
        for t in oc["refs"]:
            nt = self.mapping.get(t)
            hits = self.refinv.get(nt, ()) if nt else ()
            if 0 < len(hits) <= 200:
                for h in hits:
                    cands[h] += 2.0 / math.log2(1 + len(hits))
        if oc["name"] in self.new.classes:
            cands[oc["name"]] += 100
        pool = [n for n, _ in cands.most_common(300)]
        if len(pool) < 50:
            pool += list(self.shape.get(self._shape_key(oc), ()))[:2000]
        return set(pool)

    def match(self, name, n=5):
        oc = self.old.classes.get(descriptor(name))
        if oc is None:
            return None
        of = features(oc, self.norm_old)
        scored = []
        for cand in self.candidates(oc):
            cf = self.nf(cand)
            parts = {k: sim(of[k], cf[k]) for k in W}
            weight = sum(W[k] for k in W if of[k] or cf[k])
            score = sum(W[k] * parts[k] for k in W) / weight if weight else 0.0
            scored.append((score, cand, parts))
        scored.sort(key=lambda x: -x[0])
        return oc, of, scored[:n]

    def evidence(self, of, cand):
        cf = self.nf(cand)
        return {k: sorted((of[k] & cf[k]).keys())[:6] for k in ("S", "R", "T", "C")}


def targets(kind):
    out = []
    if kind == "patches":
        for dp, _, fs in os.walk(os.path.join(REPO, "patches")):
            for f in fs:
                with open(os.path.join(dp, f), encoding="utf-8") as fh:
                    for line in fh:
                        if line.startswith("diff --git ") and line.split()[2].endswith(".smali"):
                            p = re.sub(r"^a/smali(_classes\d+)?/", "", line.split()[2])
                            out.append("L" + p[:-6] + ";")
    else:
        root = os.path.join(REPO, "mod", "twitch", "src", "main", "java")
        for dp, _, fs in os.walk(root):
            for f in fs:
                if f.endswith(".java"):
                    rel = os.path.relpath(os.path.join(dp, f), root).replace(os.sep, "/")
                    out.append("L" + rel[:-5] + ";")
    return sorted(set(out))


def main():
    args = sys.argv[1:]
    if len(args) < 3:
        print(__doc__)
        sys.exit(1)
    n = 5
    verbose = "-v" in args
    args = [a for a in args if a != "-v"]
    if "-n" in args:
        i = args.index("-n")
        n = int(args[i + 1])
        del args[i:i + 2]
    m = Matcher(args[0], args[1])
    rest = args[2:]
    if rest[0] == "--show-new":
        c = m.new.classes[descriptor(rest[1])]
        for k in ("file", "flags", "super", "interfaces"):
            print(f"{k}: {c[k]}")
        print("fields:", *[f"  {fl} {nm}:{t}" for fl, nm, t in c["fields"]], sep="\n")
        print("methods:", *[f"  {fl} {s}" for fl, s in c["methods"]], sep="\n")
        print("strings:", sorted(c["strings"])[:40])
        print("res:", sorted(c["res"])[:40])
        return
    if rest[0] == "--grep-string":
        for name, c in m.new.classes.items():
            if any(rest[1] in s for s in c["strings"]):
                print(name, c["file"])
        return
    if rest[0] == "--grep-res":
        for name, c in m.new.classes.items():
            if rest[1] in c["res"]:
                print(name, c["file"])
        return
    names = targets(rest[1]) if rest[0] == "--targets" else rest
    for name in names:
        r = m.match(name, n)
        if r is None:
            print(f"\n{name}: not in old index")
            continue
        oc, of, top = r
        print(f"\n{descriptor(name)}  (old: {oc['file']}, {len(oc['methods'])} methods, "
              f"{len(oc['strings'])} strings, {len(oc['res'])} res)")
        for score, cand, parts in top:
            nc = m.new.classes[cand]
            detail = " ".join(f"{k}={parts[k]:.2f}" for k in W)
            print(f"  {score:.3f}  {cand:50s} {nc['file']}  [{detail}]")
            if verbose:
                for k, v in m.evidence(of, cand).items():
                    if v:
                        print(f"           {k}: {v}")


if __name__ == "__main__":
    main()
