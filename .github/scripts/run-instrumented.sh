#!/usr/bin/env bash
# Run PinMover UI tests, then the separate location-client tests, then capture
# design-QA screenshots of setup and the running engine.
set -euo pipefail

API_LEVEL="${1:?API level is required}"
API_MAJOR="${API_LEVEL%%.*}"
PINMOVER="io.github.vkrv.pinmover"
CLIENT="io.github.vkrv.pinmover.locationclient"

enable_location() {
  adb shell settings put secure location_mode 3 || true
  adb shell cmd location set-location-enabled true || true
}

grant_runtime_permissions() {
  adb shell pm grant "$PINMOVER" android.permission.ACCESS_COARSE_LOCATION || true
  if adb shell pm path "$CLIENT" >/dev/null 2>&1; then
    adb shell pm grant "$CLIENT" android.permission.ACCESS_FINE_LOCATION || true
    adb shell pm grant "$CLIENT" android.permission.ACCESS_COARSE_LOCATION || true
    if [ "$API_MAJOR" -ge 29 ]; then
      adb shell pm grant "$CLIENT" android.permission.ACCESS_BACKGROUND_LOCATION || true
    fi
  fi
  if [ "$API_MAJOR" -ge 33 ]; then
    adb shell pm grant "$PINMOVER" android.permission.POST_NOTIFICATIONS || true
  fi
}

select_mock_app() {
  adb shell appops set "$PINMOVER" android:mock_location allow
  adb shell appops get "$PINMOVER" android:mock_location
}

allow_overlay() {
  adb shell appops set "$PINMOVER" SYSTEM_ALERT_WINDOW allow || true
}

echo "Preparing emulator for mock-location tests on API ${API_LEVEL}"
adb wait-for-device
adb shell settings put global development_settings_enabled 1 || true
adb shell settings put system font_scale 1.0 || true
adb shell cmd uimode night no || true
enable_location

./gradlew --no-daemon :app:installDebug :app:installDebugAndroidTest
grant_runtime_permissions
select_mock_app
./gradlew --no-daemon :app:connectedDebugAndroidTest

# connectedAndroidTest uninstalls the apps under test. Reinstall PinMover, then
# run the separate-UID setup revoke checks and the location client proof.
./gradlew --no-daemon :app:installDebug :setupcheck:installDebug :setupcheck:installDebugAndroidTest
enable_location
grant_runtime_permissions
select_mock_app
./gradlew --no-daemon :setupcheck:connectedDebugAndroidTest

./gradlew --no-daemon :app:installDebug :locationclient:installDebug :locationclient:installDebugAndroidTest
enable_location
grant_runtime_permissions
select_mock_app
# Overlay permission stays denied for the existing route-client tests so the
# playback widget does not cover in-app controls. OverlayControlsClientTest
# grants SYSTEM_ALERT_WINDOW itself.
adb shell appops set "$PINMOVER" SYSTEM_ALERT_WINDOW deny || true
./gradlew --no-daemon :locationclient:connectedDebugAndroidTest

bash .github/scripts/capture-design-qa.sh "$API_LEVEL"
