#!/usr/bin/env bash
# Fail the release if MapLibre or another library merges precise or background
# location into PinMover. Coarse location remains the only location grant.
set -euo pipefail

APK="${1:-app/build/outputs/apk/release/app-release.apk}"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
AAPT="$(ls -1 "$SDK"/build-tools/*/aapt 2>/dev/null | tail -n 1 || true)"
if [ -z "$AAPT" ]; then
  AAPT="$(command -v aapt || true)"
fi
if [ -z "$AAPT" ]; then
  echo "aapt not found" >&2
  exit 1
fi
if [ ! -f "$APK" ]; then
  echo "Release APK not found: $APK" >&2
  exit 1
fi

PERMISSIONS="$("$AAPT" dump permissions "$APK")"
echo "$PERMISSIONS"

if echo "$PERMISSIONS" | grep -q "android.permission.ACCESS_FINE_LOCATION"; then
  echo "Release APK still declares ACCESS_FINE_LOCATION" >&2
  exit 1
fi
if echo "$PERMISSIONS" | grep -q "android.permission.ACCESS_BACKGROUND_LOCATION"; then
  echo "Release APK still declares ACCESS_BACKGROUND_LOCATION" >&2
  exit 1
fi
if ! echo "$PERMISSIONS" | grep -q "android.permission.ACCESS_COARSE_LOCATION"; then
  echo "Release APK is missing ACCESS_COARSE_LOCATION" >&2
  exit 1
fi

MANIFEST="$("$AAPT" dump xmltree "$APK" AndroidManifest.xml)"
if echo "$MANIFEST" | grep -q "android.permission.ACCESS_FINE_LOCATION"; then
  echo "Merged release manifest still contains ACCESS_FINE_LOCATION" >&2
  exit 1
fi
if echo "$MANIFEST" | grep -q "android.permission.ACCESS_BACKGROUND_LOCATION"; then
  echo "Merged release manifest still contains ACCESS_BACKGROUND_LOCATION" >&2
  exit 1
fi

echo "Release permission check passed"
