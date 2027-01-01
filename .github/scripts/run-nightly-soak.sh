#!/usr/bin/env bash
# 30-minute screen-off soak on API 36. Not part of the pull-request matrix.
set -euo pipefail

PINMOVER="io.github.vkrv.pinmover"
CLIENT="io.github.vkrv.pinmover.locationclient"

adb wait-for-device
adb shell settings put global development_settings_enabled 1 || true
adb shell settings put secure location_mode 3 || true
adb shell cmd location set-location-enabled true || true

./gradlew --no-daemon :app:installDebug :locationclient:installDebug :locationclient:installDebugAndroidTest
adb shell pm grant "$PINMOVER" android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant "$PINMOVER" android.permission.POST_NOTIFICATIONS || true
adb shell pm grant "$CLIENT" android.permission.ACCESS_FINE_LOCATION || true
adb shell pm grant "$CLIENT" android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant "$CLIENT" android.permission.ACCESS_BACKGROUND_LOCATION || true
adb shell appops set "$PINMOVER" android:mock_location allow

./gradlew --no-daemon :locationclient:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=io.github.vkrv.pinmover.locationclient.ReliabilityClientTest\#screenOffSoakKeepsFreshMockFixes \
  -Pandroid.testInstrumentationRunnerArguments.pinmoverSoakMs=1800000
