#!/usr/bin/env bash
# Prepares the TV app source: chiaki-ng (pinned) + our patch + our files + the subtitle page.
# Usage: ./prepare.sh [output-dir]   (default: ./build-src)
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="${1:-$HERE/build-src}"
REPO="https://github.com/streetpea/chiaki-ng.git"
COMMIT="43728af2e639fecb8a7af1cd68c29820a40de973"

if [ ! -d "$OUT/.git" ]; then
  git clone "$REPO" "$OUT"
fi
cd "$OUT"
git fetch --depth 1 origin "$COMMIT" 2>/dev/null || true
git checkout -f "$COMMIT"
git submodule update --init --recursive

git apply --check "$HERE/patches/chiaki-ng.patch"
git apply "$HERE/patches/chiaki-ng.patch"
cp -R "$HERE/overlay/." "$OUT/"
mkdir -p android/app/src/main/assets
cp "$HERE/../tv.html" android/app/src/main/assets/tv.html
echo "Ready: $OUT/android  (build with: cd $OUT/android && ./gradlew assembleDebug)"
