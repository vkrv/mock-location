#!/usr/bin/env bash
# Capture landscape, small-width, tablet, and RTL design-QA screenshots
# in light and dark. Intended for the API 36 CI emulator.
set -euo pipefail

API_LEVEL="${1:?API level is required}"
API_MAJOR="${API_LEVEL%%.*}"
PACKAGE="com.rzr2.pinmover"
DRIVER="$(dirname "$0")/ui-driver.py"
MANIFEST="$(dirname "$0")/manifests/design-qa-variant.txt"
CHECKER="$(dirname "$0")/check-screenshot-manifest.sh"

enable_location() {
  adb shell settings put secure location_mode 3 || true
  adb shell cmd location set-location-enabled true || true
}

grant_runtime() {
  adb shell pm grant "$PACKAGE" android.permission.ACCESS_COARSE_LOCATION || true
  if [ "$API_MAJOR" -ge 33 ]; then
    adb shell pm grant "$PACKAGE" android.permission.POST_NOTIFICATIONS || true
  fi
}

set_theme() {
  local theme="$1"
  if [ "$theme" = "dark" ]; then
    adb shell cmd uimode night yes || true
    adb shell settings put secure ui_night_mode 2 || true
    export PINMOVER_NIGHT_MODE=yes
  else
    adb shell cmd uimode night no || true
    adb shell settings put secure ui_night_mode 1 || true
    export PINMOVER_NIGHT_MODE=no
  fi
  sleep 1
}

prepare_incomplete_setup() {
  adb shell am force-stop "$PACKAGE"
  adb shell pm clear "$PACKAGE" >/dev/null
  adb shell settings put global development_settings_enabled 1
  enable_location
  grant_runtime
  adb shell appops set "$PACKAGE" android:mock_location deny
}

prepare_ready() {
  adb shell am force-stop "$PACKAGE"
  adb shell pm clear "$PACKAGE" >/dev/null
  adb shell settings put global development_settings_enabled 1
  enable_location
  grant_runtime
  adb shell appops set "$PACKAGE" android:mock_location allow
}

reset_display() {
  adb shell wm size reset || true
  adb shell wm density reset || true
  adb shell settings put system accelerometer_rotation 1 || true
  adb shell settings put system user_rotation 0 || true
  adb shell settings put global debug.force_rtl 0 || true
  adb shell settings put system system_locales en-US || true
  adb shell cmd uimode night no || true
  adb shell settings put system font_scale 1.0 || true
}

apply_variant() {
  local variant="$1"
  reset_display
  case "$variant" in
    landscape)
      adb shell settings put system accelerometer_rotation 0
      adb shell settings put system user_rotation 1
      ;;
    small)
      adb shell wm size 720x1280
      adb shell wm density 320
      ;;
    tablet)
      adb shell wm size 1600x2560
      adb shell wm density 320
      ;;
    rtl)
      adb shell settings put global debug.force_rtl 1
      adb shell settings put system system_locales ar-XB || true
      adb shell setprop persist.sys.locale ar-XB || true
      ;;
    *)
      echo "Unknown variant: $variant" >&2
      exit 1
      ;;
  esac
  sleep 2
}

capture_theme() {
  local out_dir="$1"
  local theme="$2"
  python3 - "$out_dir" "$theme" "$DRIVER" "${PINMOVER_NIGHT_MODE:-no}" <<'PY'
import importlib.util
import subprocess
import sys
import time

out_dir, theme, driver_path, night_mode = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
spec = importlib.util.spec_from_file_location("ui_driver", driver_path)
ui = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ui)

def shot(name, wait=0.8):
    time.sleep(wait)
    ui.screenshot(f"{out_dir}/{name}-{theme}.png")

def wait_for_map_or_fallback(timeout=24):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if (
            ui.exists(tag="pinmover_map_fallback")
            or ui.exists(tag="pinmover_map_ready")
            or ui.exists(tag="pinmover_map")
        ):
            return
        time.sleep(0.4)
    raise RuntimeError("Map home did not appear")

def wait_for_map_ready(timeout=28):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if ui.exists(tag="pinmover_map_ready") or ui.exists(tag="pinmover_map_fallback"):
            return
        time.sleep(0.5)

ui.force_stop()
ui.launch(night_mode=night_mode)
ui.wait_for(tag="pinmover_setup_welcome")
shot("setup-welcome")
PY

  prepare_ready
  python3 - "$out_dir" "$theme" "$DRIVER" "${PINMOVER_NIGHT_MODE:-no}" <<'PY'
import importlib.util
import subprocess
import sys
import time

out_dir, theme, driver_path, night_mode = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
spec = importlib.util.spec_from_file_location("ui_driver", driver_path)
ui = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ui)

def shot(name, wait=0.8):
    time.sleep(wait)
    ui.screenshot(f"{out_dir}/{name}-{theme}.png")

def wait_for_map_or_fallback(timeout=24):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if (
            ui.exists(tag="pinmover_map_fallback")
            or ui.exists(tag="pinmover_map_ready")
            or ui.exists(tag="pinmover_map")
        ):
            return
        time.sleep(0.4)
    raise RuntimeError("Map home did not appear")

def wait_for_map_ready(timeout=28):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if ui.exists(tag="pinmover_map_ready") or ui.exists(tag="pinmover_map_fallback"):
            time.sleep(1.0)
            return
        time.sleep(0.5)

ui.force_stop()
ui.launch(night_mode=night_mode)
ui.wait_for(tag="pinmover_search")
wait_for_map_or_fallback()
wait_for_map_ready()
shot("map-idle", wait=0.2)

ui.tap(tag="pinmover_enter_coordinates")
ui.wait_for(tag="pinmover_latitude")
shot("coordinate-entry")
ui.type_into("pinmover_latitude", "48.8584")
ui.type_into("pinmover_longitude", "2.2945")
# Small width plus the IME can hide Confirm. Close the keyboard without Back,
# then scroll the sheet if the button is still off screen.
ui.hide_ime_keep_sheet()
ui.reveal(tag="pinmover_confirm_coordinates")
ui.tap(tag="pinmover_confirm_coordinates")
ui.wait_for(tag="pinmover_pin_coordinate")
deadline = time.time() + 20
while time.time() < deadline:
    if ui.exists(tag="pinmover_map_pin") or ui.exists(tag="pinmover_map_fallback"):
        break
    time.sleep(0.4)
shot("map-pin-selected")

ui.tap(tag="pinmover_search")
ui.wait_for(tag="pinmover_search_field")
ui.type_into("pinmover_search_field", "Eiffel")
deadline = time.time() + 12
while time.time() < deadline:
    if ui.exists(tag="pinmover_search_result") or ui.exists(tag="pinmover_search_error") or ui.exists(tag="pinmover_search_empty"):
        break
    time.sleep(0.4)
ui.hide_ime()
shot("search-results")
if ui.exists(tag="pinmover_search_back"):
    ui.tap(tag="pinmover_search_back")
ui.wait_for(tag="pinmover_search")

ui.tap(tag="pinmover_nav_places")
ui.wait_for(tag="pinmover_places")
shot("places-empty")

ui.tap(tag="pinmover_nav_routes")
ui.wait_for(tag="pinmover_routes")
shot("routes-empty")
ui.tap(tag="pinmover_route_new")
ui.wait_for(tag="pinmover_route_editor", timeout=20)
wait_for_map_ready()
shot("route-editor")
subprocess.check_call(["adb", "shell", "input", "keyevent", "KEYCODE_BACK"])

ui.tap(tag="pinmover_nav_settings")
ui.wait_for(tag="pinmover_settings")
shot("settings")

ui.force_stop()
command = [
    "adb", "shell", "am", "start", "-W", "-n",
    "com.rzr2.pinmover/.MainActivity",
    "--es", "pinmover_map_style_url", "https://127.0.0.1:1/unreachable-style.json",
    "--es", "pinmover_photon_base_url", "https://127.0.0.1:1",
]
if night_mode in ("yes", "no"):
    command.extend(["--es", "pinmover_night_mode", night_mode])
command[4:4] = ["-S"]
subprocess.check_call(command)
try:
    ui.wait_for(tag="pinmover_map_fallback", timeout=50)
except RuntimeError:
    root = ui.dump_ui()
    texts = [node.attrib.get("text", "") for node in root.iter("node") if node.attrib.get("text")]
    ids = [node.attrib.get("resource-id", "") for node in root.iter("node") if node.attrib.get("resource-id")]
    raise RuntimeError(f"Map fallback did not appear texts={texts[:20]} ids={ids[:30]}")
time.sleep(0.6)
ui.screenshot(f"{out_dir}/map-offline-fallback-{theme}.png")
PY
}

./gradlew --no-daemon :app:installDebug
adb wait-for-device
adb shell settings put global development_settings_enabled 1 || true
adb shell appops set "$PACKAGE" SYSTEM_ALERT_WINDOW deny || true
adb shell settings put system font_scale 1.0 || true

trap reset_display EXIT

for variant in landscape small tablet rtl; do
  out_dir="screenshots-${variant}-api-${API_LEVEL}"
  mkdir -p "$out_dir"
  apply_variant "$variant"
  for theme in light dark; do
    set_theme "$theme"
    prepare_incomplete_setup
    capture_theme "$out_dir" "$theme"
  done
  bash "$CHECKER" "$out_dir" "$MANIFEST"
done

reset_display
echo "Wrote landscape, small, tablet, and RTL design-QA screenshots"
