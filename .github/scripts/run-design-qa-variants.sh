#!/usr/bin/env bash
# Install the debug APK and capture the P0 configuration screenshot variants.
set -euo pipefail

API_LEVEL="${1:?API level is required}"
PINMOVER="com.rzr2.pinmover"

adb wait-for-device
adb shell settings put global development_settings_enabled 1 || true
adb shell settings put system font_scale 1.0 || true
adb shell cmd uimode night no || true
adb shell settings put secure location_mode 3 || true
adb shell cmd location set-location-enabled true || true

./gradlew --no-daemon :app:installDebug
adb shell pm grant "$PINMOVER" android.permission.ACCESS_COARSE_LOCATION || true
if [ "${API_LEVEL%%.*}" -ge 33 ]; then
  adb shell pm grant "$PINMOVER" android.permission.POST_NOTIFICATIONS || true
fi
adb shell appops set "$PINMOVER" android:mock_location allow

export PYTHONUNBUFFERED=1
bash .github/scripts/capture-design-qa-variants.sh "$API_LEVEL"
