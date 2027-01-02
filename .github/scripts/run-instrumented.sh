#!/usr/bin/env bash
# Run PinMover UI tests, then the separate location-client tests, then capture
# design-QA screenshots of setup and the running engine.
set -euo pipefail

API_LEVEL="${1:?API level is required}"
API_MAJOR="${API_LEVEL%%.*}"
PINMOVER="com.rzr2.pinmover"
CLIENT="com.rzr2.pinmover.locationclient"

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

uninstall_pkg() {
  local package="$1"
  adb uninstall "$package" >/dev/null 2>&1 || true
  if adb shell pm path "$package" 2>/dev/null | grep -q package:; then
    echo "Failed to uninstall $package" >&2
    exit 1
  fi
}

# AGP's connected test installer uses `adb install` without replace. API 26
# rejects that with INSTALL_FAILED_ALREADY_EXISTS when the APK is already on
# the device, then Gradle still reports success and writes a 0-test report.
uninstall_for_connected_tests() {
  local package="$1"
  uninstall_pkg "$package"
  uninstall_pkg "${package}.test"
}

assert_tests_ran() {
  local report_glob="$1"
  python3 - "$report_glob" <<'PY'
import glob
import sys
import xml.etree.ElementTree as ET

paths = glob.glob(sys.argv[1])
if not paths:
    raise SystemExit(f"No instrumented test report matched {sys.argv[1]}")
total = 0
for path in paths:
    root = ET.parse(path).getroot()
    total += int(root.attrib.get("tests", "0"))
if total <= 0:
    raise SystemExit(f"Instrumented tests did not run: {paths}")
print(f"Instrumented tests ran: {total} from {paths}")
PY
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
uninstall_for_connected_tests "$PINMOVER"
./gradlew --no-daemon :app:connectedDebugAndroidTest
assert_tests_ran "app/build/outputs/androidTest-results/connected/debug/TEST-*.xml"

# connectedAndroidTest uninstalls the apps under test. Reinstall PinMover, then
# run the separate-UID setup revoke checks and the location client proof.
./gradlew --no-daemon :app:installDebug :setupcheck:installDebug :setupcheck:installDebugAndroidTest
enable_location
grant_runtime_permissions
select_mock_app
uninstall_for_connected_tests "com.rzr2.pinmover.setupcheck"
./gradlew --no-daemon :setupcheck:connectedDebugAndroidTest
assert_tests_ran "setupcheck/build/outputs/androidTest-results/connected/debug/TEST-*.xml"

./gradlew --no-daemon :app:installDebug :locationclient:installDebug :locationclient:installDebugAndroidTest
enable_location
grant_runtime_permissions
select_mock_app
# Overlay permission stays denied for the existing route-client tests so the
# playback widget does not cover in-app controls. OverlayControlsClientTest
# grants SYSTEM_ALERT_WINDOW itself.
adb shell appops set "$PINMOVER" SYSTEM_ALERT_WINDOW deny || true
uninstall_for_connected_tests "$CLIENT"
./gradlew --no-daemon :locationclient:connectedDebugAndroidTest
assert_tests_ran "locationclient/build/outputs/androidTest-results/connected/debug/TEST-*.xml"

bash .github/scripts/capture-design-qa.sh "$API_LEVEL"
