#!/usr/bin/env bash
# Run key instrumented proofs against the minified, debug-signed qa variant.
# qa is non-debuggable so R8 optimizations stay on.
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
}

echo "Preparing minified qa verification on API ${API_LEVEL}"
adb wait-for-device
adb shell settings put global development_settings_enabled 1 || true
adb shell settings put system font_scale 1.0 || true
adb shell cmd uimode night no || true
enable_location

./gradlew --no-daemon :app:assembleQa :locationclient:assembleDebug :locationclient:assembleDebugAndroidTest
test -f app/build/outputs/mapping/qa/mapping.txt
adb install -r -t app/build/outputs/apk/qa/app-qa.apk
grant_runtime_permissions
select_mock_app
adb shell appops set "$PINMOVER" SYSTEM_ALERT_WINDOW allow || true

./gradlew --no-daemon :locationclient:installDebug :locationclient:installDebugAndroidTest
./gradlew --no-daemon :locationclient:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=io.github.vkrv.pinmover.locationclient.MinifiedLaunchSetupTest

adb install -r -t app/build/outputs/apk/qa/app-qa.apk
./gradlew --no-daemon :locationclient:installDebug :locationclient:installDebugAndroidTest
enable_location
grant_runtime_permissions
select_mock_app
adb shell appops set "$PINMOVER" SYSTEM_ALERT_WINDOW deny || true
./gradlew --no-daemon :locationclient:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=io.github.vkrv.pinmover.locationclient.MockLocationClientTest,io.github.vkrv.pinmover.locationclient.RoutePlaybackClientTest

adb install -r -t app/build/outputs/apk/qa/app-qa.apk
./gradlew --no-daemon :locationclient:installDebug :locationclient:installDebugAndroidTest
enable_location
grant_runtime_permissions
select_mock_app
adb shell appops set "$PINMOVER" SYSTEM_ALERT_WINDOW allow || true
./gradlew --no-daemon :locationclient:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=io.github.vkrv.pinmover.locationclient.OverlayControlsClientTest
