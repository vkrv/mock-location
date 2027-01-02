#!/usr/bin/env bash
# Build the Play native-debug-symbols zip for this release.
# AGP extracts symbol tables from libraries it can strip. MapLibre ships
# prebuilt stripped libmaplibre.so files, so this script also downloads the
# matching unstripped OpenGL release symbols published with MapLibre Android.
set -euo pipefail

VERSION_NAME="${1:?versionName is required}"
MAPLIBRE_VERSION="$(awk -F'"' '/^maplibre[[:space:]]*=/ {print $2; exit}' gradle/libs.versions.toml)"
if [ -z "$MAPLIBRE_VERSION" ]; then
  echo "Could not read MapLibre version from gradle/libs.versions.toml" >&2
  exit 1
fi

OUT_DIR="dist"
mkdir -p "$OUT_DIR"
WORKDIR="$(mktemp -d)"
trap 'rm -rf "$WORKDIR"' EXIT

AGP_ZIP="app/build/outputs/native-debug-symbols/release/native-debug-symbols.zip"
SYMBOLS_DIR="$WORKDIR/native-debug-symbols"
mkdir -p "$SYMBOLS_DIR"

if [ -f "$AGP_ZIP" ]; then
  unzip -q "$AGP_ZIP" -d "$SYMBOLS_DIR"
  echo "Included AGP native debug symbols from $AGP_ZIP"
else
  echo "AGP native-debug-symbols.zip was not produced; packaging MapLibre symbols only"
fi

ASSET="debug-symbols-maplibre-android-opengl-release-android-v${MAPLIBRE_VERSION}.tar.gz"
URL="https://github.com/maplibre/maplibre-native/releases/download/android-v${MAPLIBRE_VERSION}/${ASSET}"
echo "Downloading MapLibre $MAPLIBRE_VERSION native symbols"
curl -fL --retry 4 --retry-delay 4 -o "$WORKDIR/maplibre-symbols.tar.gz" "$URL"
mkdir -p "$WORKDIR/maplibre"
tar -xzf "$WORKDIR/maplibre-symbols.tar.gz" -C "$WORKDIR/maplibre"

# MapLibre archives contain <abi>/libmaplibre.so. Copy every ABI present.
FOUND=0
while IFS= read -r -d '' so; do
  ABI="$(basename "$(dirname "$so")")"
  mkdir -p "$SYMBOLS_DIR/$ABI"
  cp "$so" "$SYMBOLS_DIR/$ABI/libmaplibre.so"
  echo "Added MapLibre symbols for $ABI"
  FOUND=1
done < <(find "$WORKDIR/maplibre" -type f -name 'libmaplibre.so' -print0)

if [ "$FOUND" -ne 1 ]; then
  echo "MapLibre symbol archive did not contain libmaplibre.so" >&2
  find "$WORKDIR/maplibre" -maxdepth 3 -type f | head -50 >&2
  exit 1
fi

ZIP_PATH="$OUT_DIR/pinmover-${VERSION_NAME}-native-debug-symbols.zip"
rm -f "$ZIP_PATH"
(
  cd "$SYMBOLS_DIR"
  zip -qr "$OLDPWD/$ZIP_PATH" .
)
echo "Wrote $ZIP_PATH"
unzip -l "$ZIP_PATH"
