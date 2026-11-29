#!/bin/bash
# Export one file's changes from a patch workspace as a patch for ./patch.
#
# usage: porting/tools/mkpatch.sh <workspace> <file-in-workspace> <dest.patch>
#   workspace: a git repo of the decoded Twitch app with a `base` tag
#              (see porting/STATUS.md, "Espace de travail des patches")
#   dest:      e.g. patches/emotes/ChatMessageInfo.u46.smali.patch
#
# Same output format as ./genmonke (git diff from base, no index lines), but
# the patch name is chosen by hand: with R8 class names (u46.smali) the file
# name alone says nothing, so name it <ReadableName>.<obf>.smali.patch.
set -euo pipefail
[ $# -ne 3 ] && sed -n '2,10p' "$0" && exit 1
mkdir -p "$(dirname "$3")"
git -C "$1" diff --minimal base -- "$2" | sed '/^index /d' > "$3"
[ -s "$3" ] || { echo "no changes for $2" >&2; rm -f "$3"; exit 1; }
echo "$3: $(grep -c '^[+-][^+-]' "$3") changed lines"
