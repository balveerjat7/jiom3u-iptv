#!/usr/bin/env bash
# Always embed the latest upstream jiotv_go Android binaries (never a pinned version).
set -euo pipefail

REPO="jiotv-go/jiotv_go"
DEST="${1:-app/src/main/jniLibs}"

TAG="$(gh api "repos/$REPO/releases/latest" --jq '.tag_name' | tr -d '\r\n')"
if [ -z "$TAG" ] || [ "$TAG" = "null" ]; then
  echo "ERROR: Could not resolve latest $REPO release tag" >&2
  exit 1
fi
echo "Using latest JioTV Go release: $TAG"

mkdir -p "$DEST/arm64-v8a" "$DEST/armeabi-v7a"
gh release download "$TAG" -R "$REPO" -p "jiotv_go-android-arm64" -O "$DEST/arm64-v8a/libjiotv_go.so"
gh release download "$TAG" -R "$REPO" -p "jiotv_go-android5-armv7" -O "$DEST/armeabi-v7a/libjiotv_go.so"
chmod +x "$DEST/arm64-v8a/libjiotv_go.so" "$DEST/armeabi-v7a/libjiotv_go.so"

if [ -n "${GITHUB_OUTPUT:-}" ]; then
  echo "jiotv_go_tag=$TAG" >> "$GITHUB_OUTPUT"
fi
