#!/usr/bin/env python3
"""Survey how many of the mod's targets survive (same class path) in a new Twitch version.

usage: python -I porting/tools/survey.py <old-decompiled-dir> <new-decompiled-dir>

Reads the targets from the repo:
  - smali files touched by patches/ (from their `diff --git` headers)
  - stub classes in mod/twitch/src/main/java
Prints the package distribution of both decompilations and which targets keep
their path. Writes index-<version>.txt (one class path per line) next to each
decompiled dir, for grep-based lookups by the other tools.
"""
import collections
import os
import re
import sys

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def index(root):
    classes = set()
    tops = collections.Counter()
    for d in sorted(os.listdir(root)):
        if not d.startswith("smali"):
            continue
        base = os.path.join(root, d)
        for dp, _, fs in os.walk(base):
            rel = os.path.relpath(dp, base).replace(os.sep, "/")
            for f in fs:
                if not f.endswith(".smali"):
                    continue
                p = f if rel == "." else rel + "/" + f
                classes.add(p)
                tops[p.split("/")[0] if "/" in p else "<default package>"] += 1
    return classes, tops


def patch_targets():
    out = []
    for dp, _, fs in os.walk(os.path.join(REPO, "patches")):
        for f in fs:
            with open(os.path.join(dp, f), encoding="utf-8") as fh:
                for line in fh:
                    if line.startswith("diff --git "):
                        path = line.split()[2][2:]
                        if path.endswith(".smali"):
                            out.append(re.sub(r"^smali(_classes\d+)?/", "", path))
    return sorted(set(out))


def stub_targets():
    root = os.path.join(REPO, "mod", "twitch", "src", "main", "java")
    out = []
    for dp, _, fs in os.walk(root):
        for f in fs:
            if f.endswith(".java"):
                rel = os.path.relpath(os.path.join(dp, f), root).replace(os.sep, "/")
                out.append(rel[:-5] + ".smali")
    return sorted(out)


def main():
    if len(sys.argv) != 3:
        print(__doc__)
        sys.exit(1)
    old_dir, new_dir = sys.argv[1:]
    old, old_tops = index(old_dir)
    new, new_tops = index(new_dir)
    for name, d, cls, tops in (("old", old_dir, old, old_tops), ("new", new_dir, new, new_tops)):
        print(f"{name}: {d}: {len(cls)} classes, tv/twitch/*: {sum(1 for c in cls if c.startswith('tv/twitch/'))}")
        print("   top packages:", ", ".join(f"{k} {v}" for k, v in tops.most_common(10)))
        with open(os.path.join(os.path.dirname(os.path.abspath(d)), f"index-{os.path.basename(os.path.abspath(d))}.txt"), "w") as fh:
            fh.write("\n".join(sorted(cls)) + "\n")

    for label, targets in (("patched smali files", patch_targets()), ("stub classes", stub_targets())):
        in_old = [t for t in targets if t in old]
        kept = [t for t in targets if t in new]
        print(f"\n{label}: {len(targets)} (in old: {len(in_old)}), same path in new: {len(kept)}")
        for t in kept:
            print("   kept:", t)


if __name__ == "__main__":
    main()
