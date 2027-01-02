#!/usr/bin/env bash
# Record the Play foreground-service demo on a prepared API 36 emulator.
# Installs the minified qa APK, seeds an Eiffel Tower pin, then captures a
# paced Start / background / notification Stop sequence.
set -euo pipefail

PACKAGE="com.rzr2.pinmover"
CLIENT="com.rzr2.pinmover.locationclient"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
DRIVER="$ROOT/.github/scripts/ui-driver.py"
RECORDER="$ROOT/.github/scripts/record-fgs-demo.py"
OUT_DIR="${1:-play-assets}"
RAW_VIDEO="/sdcard/pinmover-fgs-demo-raw.mp4"
mkdir -p "$OUT_DIR"

adb wait-for-device
adb shell wm size 1080x2400
adb shell wm density 420
adb shell settings put global sysui_demo_allowed 1 || true
sleep 1
adb shell am broadcast -a com.android.systemui.demo -e command enter || true
sleep 1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 || true
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false || true
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 || true
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible true || true
adb shell settings put system font_scale 1.0
adb shell settings put system show_touches 1
adb shell settings put system pointer_location 0
adb shell cmd uimode night no || true
adb shell settings put global development_settings_enabled 1
adb shell settings put secure location_mode 3 || true
adb shell cmd location set-location-enabled true || true

./gradlew --no-daemon :app:assembleQa :locationclient:assembleDebug
test -f app/build/outputs/mapping/qa/mapping.txt
adb install -r -t app/build/outputs/apk/qa/app-qa.apk
adb install -r -t locationclient/build/outputs/apk/debug/locationclient-debug.apk

adb shell pm grant "$PACKAGE" android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant "$PACKAGE" android.permission.POST_NOTIFICATIONS || true
adb shell pm grant "$CLIENT" android.permission.ACCESS_FINE_LOCATION || true
adb shell pm grant "$CLIENT" android.permission.ACCESS_COARSE_LOCATION || true
adb shell appops set "$PACKAGE" android:mock_location allow
adb shell appops set "$PACKAGE" SYSTEM_ALERT_WINDOW deny || true

python3 "$RECORDER" "$DRIVER" "$OUT_DIR" "$PACKAGE" "$CLIENT" "$RAW_VIDEO"

adb pull "$RAW_VIDEO" "$OUT_DIR/pinmover-fgs-demo-raw.mp4"
test -s "$OUT_DIR/pinmover-fgs-demo-raw.mp4"

if ! command -v ffmpeg >/dev/null 2>&1; then
  echo "ffmpeg is required to encode the demo video" >&2
  exit 1
fi

ffmpeg -y -i "$OUT_DIR/pinmover-fgs-demo-raw.mp4" \
  -c:v libx264 -profile:v high -pix_fmt yuv420p -crf 23 -preset medium \
  -movflags +faststart -an \
  "$OUT_DIR/pinmover-fgs-demo.mp4"

DURATION="$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$OUT_DIR/pinmover-fgs-demo.mp4")"
python3 - "$DURATION" <<'PY'
import sys
duration = float(sys.argv[1])
print(f"Encoded demo duration: {duration:.2f}s")
if duration < 20 or duration > 40:
    raise SystemExit(f"demo duration {duration:.2f}s is outside the 20-40s window")
PY

# Keep a Play-console-sized copy as well.
ffmpeg -y -i "$OUT_DIR/pinmover-fgs-demo.mp4" \
  -c:v libx264 -profile:v high -pix_fmt yuv420p -crf 28 -preset medium \
  -movflags +faststart -an \
  "$OUT_DIR/fgs-demo.mp4"

ls -l "$OUT_DIR"/pinmover-fgs-demo.mp4 "$OUT_DIR"/fgs-demo.mp4
test -s "$OUT_DIR/pinmover-fgs-demo.mp4"

adb shell wm size reset || true
adb shell wm density reset || true
adb shell settings put system show_touches 0 || true
adb shell am broadcast -a com.android.systemui.demo -e command exit || true
