#!/bin/bash
# One-command local build of the mod inside the bttv-builder Docker image.
#
# usage: porting/tools/docker-build.sh <twitch.zip|twitch.apk> [out-dir]
#
# env:
#   IMAGE      builder image tag            (default: bttv-builder:baseline)
#   KEYS_DIR   dir with bttv.jks + keystore.env (KS=/keys/bttv.jks, KSPASS=...)
#              (default: ../keys next to the repo; debug-signed if missing)
#   CACHE_TAG  suffix of the docker volume that caches the disassembled apk
#              (default: derived from the input file name)
#
# The Twitch apk/zip and the signing key never enter the repo: they are bind-mounted.

set -euo pipefail

[ $# -lt 1 ] && sed -n '2,12p' "$0" && exit 1

REPO=$(cd "$(dirname "$0")/../.." && pwd)
INPUT=$(cd "$(dirname "$1")" && pwd)/$(basename "$1")
OUT=${2:-"$REPO/../work/out"}
mkdir -p "$OUT"
OUT=$(cd "$OUT" && pwd)
IMAGE=${IMAGE:-bttv-builder:baseline}
KEYS_DIR=${KEYS_DIR:-"$REPO/../keys"}
CACHE_TAG=${CACHE_TAG:-$(basename "$INPUT" | sha256sum | cut -c1-12)}

case "$INPUT" in
  *.apk) TARGET=/usr/build/twitch.apk ;;
  *)     TARGET=/usr/build/twitch.zip ;;  # .zip / .apkm bundles of split apks
esac

# docker on Windows wants D:/x paths, git-bash gives /d/x
winpath() { if command -v cygpath >/dev/null; then cygpath -m "$1"; else echo "$1"; fi; }

ARGS=(
  -v "$(winpath "$INPUT"):$TARGET:ro"
  -v "$(winpath "$REPO/patches"):/usr/build/patches"
  -v "$(winpath "$REPO/mod"):/usr/build/mod"
  -v "$(winpath "$REPO/.all-contributorsrc"):/usr/build/.all-contributorsrc:ro"
  -v "$(winpath "$REPO/bttv.manifest.json"):/usr/build/bttv.manifest.json:ro"
  -v "$(winpath "$OUT"):/usr/build/dist"
  -v "bttv-cache-$CACHE_TAG:/usr/build/.bttv-cache"
  # use the repo's scripts, not the copies baked into the image
  -v "$(winpath "$REPO/initworkspace"):/usr/build/initworkspace:ro"
  -v "$(winpath "$REPO/disassemble"):/usr/build/disassemble:ro"
  -v "$(winpath "$REPO/buildsource"):/usr/build/buildsource:ro"
  -v "$(winpath "$REPO/patch"):/usr/build/patch:ro"
  -v "$(winpath "$REPO/build"):/usr/build/build:ro"
  -v bttv-gradle-caches:/root/.gradle/caches
  -v bttv-gradle-wrapper:/root/.gradle/wrapper
)

if [ -f "$KEYS_DIR/bttv.jks" ] && [ -f "$KEYS_DIR/keystore.env" ]; then
  ARGS+=(-v "$(winpath "$(cd "$KEYS_DIR" && pwd)"):/keys:ro" --env-file "$(winpath "$KEYS_DIR/keystore.env")")
  echo "signing with $KEYS_DIR/bttv.jks"
else
  echo "WARNING: no keystore in $KEYS_DIR, the apk will be debug-signed"
fi

MSYS_NO_PATHCONV=1 docker run --rm "${ARGS[@]}" "$IMAGE"
echo "apk: $OUT/twitch.apk"
