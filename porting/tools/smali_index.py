#!/usr/bin/env python3
"""Build a feature index of every class of an apktool-decoded Twitch app.

usage: python -I porting/tools/smali_index.py <decompiled-dir> <out.pkl>

Per class it records what survives R8 obfuscation and can be compared across
Twitch versions:
  strings   const-string literals
  res       resource *names* (type/name) of 0x7f...... literals, resolved via
            res/values/public.xml (ids change between versions, names do not)
  super, interfaces, fields (types), methods (name + descriptor), flags
  refs      every type descriptor referenced in the class body
  calls     invoked methods as "Lowner;->name(desc)ret"
  file      path of the smali file (relative to the decompiled dir)

The index is a pickle: {"classes": {descriptor: {...}}, "public": {id: "type/name"}}.
Keep it outside the repo (it is derived from Twitch code).
"""
import os
import pickle
import re
import sys

RE_CLASS = re.compile(r"^\.class (.*?)(L[^;]+;)\s*$")
RE_SUPER = re.compile(r"^\.super (L[^;]+;)")
RE_IMPL = re.compile(r"^\.implements (L[^;]+;)")
RE_FIELD = re.compile(r"^\.field (.*?)([^\s:]+):(\S+)")
RE_METHOD = re.compile(r"^\.method (.*?)(\S+\(.*)$")
RE_STR = re.compile(r'^\s*const-string(?:/jumbo)? [vp]\d+, "(.*)"\s*$')
RE_RES = re.compile(r"\b(0x7f[0-9a-f]{6})\b")
RE_TYPE = re.compile(r"L[A-Za-z0-9_$/\-]+;")
RE_CALL = re.compile(r"invoke-\S+ \{[^}]*\}, (L[^;]+;->[^\s]+)")
RE_PUBLIC = re.compile(r'<public type="([^"]+)" name="([^"]+)" id="(0x[0-9a-f]+)"')


def load_public(root):
    out = {}
    path = os.path.join(root, "res", "values", "public.xml")
    with open(path, encoding="utf-8") as fh:
        for m in RE_PUBLIC.finditer(fh.read()):
            out[m.group(3)] = m.group(1) + "/" + m.group(2)
    return out


def parse(path, public):
    c = {"strings": set(), "res": set(), "interfaces": [], "fields": [], "methods": [],
         "refs": set(), "calls": set(), "super": None, "flags": "", "name": None}
    with open(path, encoding="utf-8", errors="replace") as fh:
        for line in fh:
            if line.startswith("."):
                m = RE_CLASS.match(line)
                if m:
                    c["flags"], c["name"] = m.group(1).strip(), m.group(2)
                    continue
                m = RE_SUPER.match(line)
                if m:
                    c["super"] = m.group(1)
                    continue
                m = RE_IMPL.match(line)
                if m:
                    c["interfaces"].append(m.group(1))
                    continue
                m = RE_FIELD.match(line)
                if m:
                    c["fields"].append((m.group(1).strip(), m.group(2), m.group(3)))
                    c["refs"].update(RE_TYPE.findall(m.group(3)))
                    continue
                m = RE_METHOD.match(line)
                if m:
                    c["methods"].append((m.group(1).strip(), m.group(2)))
                    c["refs"].update(RE_TYPE.findall(m.group(2)))
                    continue
                continue
            s = line.lstrip()
            if s.startswith("const-string"):
                m = RE_STR.match(line)
                if m:
                    c["strings"].add(m.group(1))
                continue
            if s.startswith("const") and "0x7f" in s:
                for rid in RE_RES.findall(s):
                    c["res"].add(public.get(rid, "?" + rid))
                continue
            if s.startswith("invoke-"):
                m = RE_CALL.search(s)
                if m:
                    c["calls"].add(m.group(1))
            if "L" in s:
                c["refs"].update(RE_TYPE.findall(s))
    return c


def main():
    if len(sys.argv) != 3:
        print(__doc__)
        sys.exit(1)
    root, out = sys.argv[1:]
    public = load_public(root)
    classes = {}
    n = 0
    for d in sorted(os.listdir(root)):
        if not d.startswith("smali"):
            continue
        base = os.path.join(root, d)
        for dp, _, fs in os.walk(base):
            for f in fs:
                if not f.endswith(".smali"):
                    continue
                p = os.path.join(dp, f)
                c = parse(p, public)
                if not c["name"]:
                    continue
                c["file"] = os.path.relpath(p, root).replace(os.sep, "/")
                c["refs"].discard(c["name"])
                classes[c["name"]] = c
                n += 1
                if n % 10000 == 0:
                    print(f"  {n} classes", flush=True)
    with open(out, "wb") as fh:
        pickle.dump({"classes": classes, "public": public, "root": os.path.abspath(root)}, fh,
                    protocol=pickle.HIGHEST_PROTOCOL)
    print(f"indexed {len(classes)} classes, {len(public)} public resources -> {out}")


if __name__ == "__main__":
    main()
