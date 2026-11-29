#!/bin/bash
# Decompile a Twitch apk / split bundle for porting research (step 2-3).
# Same pipeline as ./disassemble (verify Twitch signature, merge splits with
# APKEditor, apktool d) but with a chosen apktool jar and a chosen output dir,
# so two Twitch versions can be decoded with the *same* apktool and compared.
#
# usage: porting/tools/decompile.sh <bundle.zip|.apkm|.apk> <out-dir> [apktool.jar]
#   default apktool jar: ../apktool_3.0.3.jar next to the repo
#   out-dir must be outside the repo (decompiled Twitch code is never committed)
#
# env: IMAGE (default bttv-builder:baseline)

set -euo pipefail
[ $# -lt 2 ] && sed -n '2,11p' "$0" && exit 1

REPO=$(cd "$(dirname "$0")/../.." && pwd)
INPUT=$(cd "$(dirname "$1")" && pwd)/$(basename "$1")
mkdir -p "$2"; OUT=$(cd "$2" && pwd)
APKTOOL=${3:-"$REPO/../apktool_3.0.3.jar"}
APKTOOL=$(cd "$(dirname "$APKTOOL")" && pwd)/$(basename "$APKTOOL")
IMAGE=${IMAGE:-bttv-builder:baseline}

case "$OUT/" in "$REPO"/*) echo "refusing: $OUT is inside the repo"; exit 1;; esac
[ -n "$(ls -A "$OUT")" ] && echo "refusing: $OUT is not empty" && exit 1

winpath() { if command -v cygpath >/dev/null; then cygpath -m "$1"; else echo "$1"; fi; }

MSYS_NO_PATHCONV=1 docker run --rm --entrypoint bash \
  -v "$(winpath "$INPUT"):/in/input:ro" \
  -v "$(winpath "$APKTOOL"):/opt/apktool-research.jar:ro" \
  -v "$(winpath "$OUT"):/out" \
  "$IMAGE" -c '
set -e
mkdir -p /tmp/s && cd /tmp
if unzip -l /in/input "*.apk" >/dev/null 2>&1; then unzip -q /in/input "*.apk" -d s; else cp /in/input s/base.apk; fi
TWITCH_SHA=1338F9B049893CC70B78432A177582F90BD4BC6296EA4ED35BCC7DF59687AC53
java -jar $UBER_APK_SIGNER_PATH -y --verifySha256 $TWITCH_SHA -a s > verify.log 2>&1 || { tail -30 verify.log; echo "ERROR: not signed by Twitch"; exit 1; }
grep -E "verify with provided hash|Successfully processed" verify.log | sort | uniq -c
if [ "$(ls s/*.apk | wc -l)" -gt 1 ]; then java -Xmx4g -jar $APKEDITOR_PATH m -i s -o merged.apk > merge.log 2>&1 || { tail merge.log; exit 1; }; else cp s/*.apk merged.apk; fi
java -jar /opt/apktool-research.jar --version | sed "s/^/apktool /"
java -Xmx6g -jar /opt/apktool-research.jar d -f merged.apk -o /tmp/d
cp -a /tmp/d/. /out/
echo "decoded to /out: $(find /out -name "*.smali" | wc -l) smali files"
'
