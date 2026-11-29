#!/usr/bin/env python3
"""Rename the mod's references to Twitch classes to their obfuscated names.

usage: python3 remap.py <obfuscation.map> <smali-dir> [--strict]

The mod is compiled against readable stubs (mod/twitch, e.g.
tv.twitch.chat.library.model.ChatMessageInfo). Since Twitch 2x, R8 renames
almost every class and member of the app (ChatMessageInfo is `u46` in 32.2.0,
its field `tokens` is `e`). Java cannot reference classes of the default
package, so the mod keeps the readable names and this step rewrites the
baksmali output of the mod (smali files) before they are copied into the app.

Map format (one entry per line, `#` comments, descriptors in smali syntax,
member descriptors written with the *readable* type names):

    Ltv/twitch/chat/library/model/ChatMessageInfo; -> Lu46;
        tokens:Ljava/util/List; -> e
        getUserInfo()Ltv/twitch/chat/library/model/ChatUserInfo; -> a

A class line without members only renames the class. A member line belongs to
the last class line above it. Unmapped members of a renamed class are reported
(R8 renamed them too, the call would fail at runtime with NoSuchMethodError).
"""
import os
import re
import sys

RE_CLASS_LINE = re.compile(r"^(L[^;\s]+;)\s*->\s*(L[^;\s]+;)\s*$")
RE_MEMBER_LINE = re.compile(r"^\s+(\S+?)\s*->\s*(\S+)\s*$")
# a type descriptor; ":" and "<>" excluded so that "->ALL:Lfoo;" does not match from the L of "ALL"
RE_TYPE = re.compile(r"L[^;\s():<>]+;")
# Lowner;->name(args)ret   or   Lowner;->name:type
RE_MEMBER_REF = re.compile(r"(L[^;\s]+;)->([^\s(:]+)(\([^)\s]*\)\S+|:\S+)")
RE_DEF_METHOD = re.compile(r"^(\.method\s+(?:[a-z\-]+\s+)*)([^\s(]+)(\([^)\s]*\)\S+)\s*$")

# member names R8 never renames (framework overrides, constructors, enums)
KEPT = {"<init>", "<clinit>", "toString", "equals", "hashCode", "getClass",
        "values", "valueOf", "ordinal", "name", "compareTo", "run", "call",
        "invoke", "apply", "accept", "get", "onClick", "close", "iterator"}


def load_map(path):
    classes, members = {}, {}
    owner = None
    with open(path, encoding="utf-8") as fh:
        for n, raw in enumerate(fh, 1):
            line = raw.split("#", 1)[0].rstrip()
            if not line.strip():
                continue
            m = RE_CLASS_LINE.match(line)
            if m:
                owner = m.group(1)
                classes[owner] = m.group(2)
                continue
            m = RE_MEMBER_LINE.match(line)
            if m and owner:
                sig, new = m.group(1), m.group(2)
                name = re.split(r"[(:]", sig, 1)[0]
                members[owner + "->" + sig] = new
                continue
            raise SystemExit(f"{path}:{n}: cannot parse: {raw.rstrip()}")
    return classes, members


class Remapper:
    def __init__(self, classes, members):
        self.classes, self.members = classes, members
        self.missing = {}

    def cls(self, text):
        return RE_TYPE.sub(lambda m: self.classes.get(m.group(0), m.group(0)), text)

    def member_ref(self, m, where):
        owner, name, desc = m.group(1), m.group(2), m.group(3)
        key = owner + "->" + name + desc
        new = self.members.get(key)
        if new is None:
            if owner in self.classes and name not in KEPT and self.classes[owner] != owner:
                self.missing.setdefault(key, where)
            new = name
        return owner + "->" + new + desc

    def line(self, line, supers, where):
        if "->" in line:
            line = RE_MEMBER_REF.sub(lambda m: self.member_ref(m, where), line)
        elif supers and line.startswith(".method"):
            # overriding a renamed method of a Twitch super class / interface
            m = RE_DEF_METHOD.match(line.rstrip("\n"))
            if m:
                for s in supers:
                    new = self.members.get(s + "->" + m.group(2) + m.group(3))
                    if new:
                        line = m.group(1) + new + m.group(3) + "\n"
                        break
        return self.cls(line)

    def file(self, path):
        with open(path, encoding="utf-8") as fh:
            lines = fh.readlines()
        supers = [l.split()[1] for l in lines if l.startswith((".super ", ".implements "))]
        supers = [s for s in supers if s in self.classes]
        out = [self.line(l, supers, os.path.basename(path)) for l in lines]
        if out != lines:
            with open(path, "w", encoding="utf-8", newline="\n") as fh:
                fh.writelines(out)
            return True
        return False


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    strict = "--strict" in sys.argv
    if len(args) != 2:
        print(__doc__)
        sys.exit(1)
    classes, members = load_map(args[0])
    r = Remapper(classes, members)
    changed = total = 0
    for dp, _, fs in os.walk(args[1]):
        for f in fs:
            if f.endswith(".smali"):
                total += 1
                changed += r.file(os.path.join(dp, f))
    print(f"remap: {len(classes)} classes, {len(members)} members mapped; {changed}/{total} smali files rewritten")
    for key, where in sorted(r.missing.items()):
        print(f"remap: WARNING unmapped member of a renamed class: {key} (in {where})")
    if strict and r.missing:
        sys.exit(1)


if __name__ == "__main__":
    main()
