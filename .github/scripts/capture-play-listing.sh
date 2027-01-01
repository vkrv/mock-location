#!/usr/bin/env bash
# Capture Play phone screenshots and the location foreground-service demo video.
set -euo pipefail

PACKAGE="io.github.vkrv.pinmover"
DRIVER="$(dirname "$0")/ui-driver.py"
SHOT_DIR="fastlane/metadata/android/en-US/images/phoneScreenshots"
VIDEO_DIR="play-assets"
mkdir -p "$SHOT_DIR" "$VIDEO_DIR"

adb wait-for-device
adb shell settings put global sysui_demo_allowed 1 || true
adb shell am broadcast -a com.android.systemui.demo -e command enter || true
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 || true
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false || true
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 || true
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false || true
adb shell wm size 1080x2400
adb shell wm density 420
adb shell settings put system font_scale 1.0
adb shell cmd uimode night no || true
adb shell settings put global development_settings_enabled 1
adb shell settings put secure location_mode 3 || true
adb shell cmd location set-location-enabled true || true
adb shell pm grant "$PACKAGE" android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant "$PACKAGE" android.permission.POST_NOTIFICATIONS || true
adb shell appops set "$PACKAGE" android:mock_location allow
adb shell appops set "$PACKAGE" SYSTEM_ALERT_WINDOW allow || true

python3 - "$DRIVER" "$SHOT_DIR" "$VIDEO_DIR" "$PACKAGE" <<'PY'
import importlib.util
import subprocess
import sys
import time

driver_path, shot_dir, video_dir, PACKAGE = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
spec = importlib.util.spec_from_file_location("ui_driver", driver_path)
ui = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ui)

def adb(*args):
    subprocess.check_call(["adb", *args])

def shot(name):
    time.sleep(1.0)
    ui.screenshot(f"{shot_dir}/{name}.png")

def complete_setup():
    deadline = time.time() + 25
    while time.time() < deadline:
        if ui.exists(tag="pinmover_search") or ui.exists(tag="pinmover_start"):
            return
        root = ui.dump_ui()
        packages = {node.attrib.get("package", "") for node in root.iter("node")}
        if "io.github.vkrv.pinmover" not in packages:
            adb("shell", "input", "keyevent", "KEYCODE_BACK")
            ui.launch(night_mode="no")
            continue
        if ui.exists(tag="pinmover_setup_go_to_map"):
            ui.tap(tag="pinmover_setup_go_to_map")
        elif ui.exists(tag="pinmover_setup_continue"):
            ui.tap(tag="pinmover_setup_continue")
        elif ui.exists(tag="pinmover_setup_secondary") and ui.exists(
            text="Select PinMover as the mock location app"
        ):
            ui.tap(tag="pinmover_setup_secondary")
        elif ui.exists(tag="pinmover_setup_primary"):
            ui.tap(tag="pinmover_setup_primary")
        elif ui.exists(tag="pinmover_finish_setup"):
            ui.tap(tag="pinmover_finish_setup")
        else:
            time.sleep(0.4)
    ui.wait_for(tag="pinmover_search", timeout=20)

def wait_map():
    try:
        ui.wait_for(tag="pinmover_map_ready", timeout=35)
    except Exception:
        time.sleep(4)

# Setup screenshot from a fresh install.
adb("shell", "am", "force-stop", PACKAGE)
adb("shell", "pm", "clear", PACKAGE)
adb("shell", "appops", "set", PACKAGE, "android:mock_location", "deny")
ui.launch(night_mode="no")
ui.wait_for(tag="pinmover_setup_welcome")
ui.tap(tag="pinmover_setup_continue")
ui.wait_for(text="Select PinMover as the mock location app")
shot("02-setup")

adb("shell", "appops", "set", PACKAGE, "android:mock_location", "allow")
adb("shell", "pm", "grant", PACKAGE, "android.permission.ACCESS_COARSE_LOCATION")
adb("shell", "pm", "grant", PACKAGE, "android.permission.POST_NOTIFICATIONS")
adb("shell", "appops", "set", PACKAGE, "SYSTEM_ALERT_WINDOW", "allow")
ui.force_stop()
ui.launch(
    night_mode="no",
    extras=None,
)
complete_setup()
wait_map()

# Seed a recognizable pin through the coordinate sheet.
if ui.exists(tag="pinmover_enter_coordinates"):
    ui.tap(tag="pinmover_enter_coordinates")
    ui.type_into("pinmover_latitude", "48.8584")
    ui.type_into("pinmover_longitude", "2.2945")
    ui.tap(tag="pinmover_confirm_coordinates")
    time.sleep(1.2)
wait_map()
shot("01-map-home")

ui.tap(tag="pinmover_search")
ui.wait_for(tag="pinmover_search_field")
ui.tap(tag="pinmover_search_field")
adb("shell", "input", "text", "Eiffel")
time.sleep(2.5)
shot("03-search")
ui.hide_ime()
if ui.exists(tag="pinmover_search_back"):
    ui.tap(tag="pinmover_search_back")
elif ui.exists(tag="pinmover_search_field"):
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(0.4)
    if ui.exists(tag="pinmover_search_back"):
        ui.tap(tag="pinmover_search_back")

ui.wait_for(tag="pinmover_start")
ui.tap(tag="pinmover_start")
ui.wait_for(tag="pinmover_stop", timeout=20)
shot("04-running")

# Record the Play foreground-service demo while the session is live.
record = subprocess.Popen(
    ["adb", "shell", "screenrecord", "--time-limit", "25", "/sdcard/pinmover-fgs-demo.mp4"]
)
time.sleep(1.5)
adb("shell", "cmd", "statusbar", "expand-notifications")
time.sleep(2.5)
adb("shell", "cmd", "statusbar", "collapse")
time.sleep(0.8)
if ui.exists(tag="pinmover_stop"):
    ui.tap(tag="pinmover_stop")
time.sleep(2.0)
record.wait(timeout=30)
adb("pull", "/sdcard/pinmover-fgs-demo.mp4", f"{video_dir}/pinmover-fgs-demo.mp4")

# Route playback and widget via debug extras on the qa/debug hooks build.
ui.force_stop()
adb(
    "shell", "am", "start", "-W", "-n", f"{PACKAGE}/.MainActivity",
    "--ez", "pinmover_start_route", "true",
    "--es", "pinmover_night_mode", "no",
)
time.sleep(2)
complete_setup()
try:
    ui.wait_for(tag="pinmover_playback_sheet", timeout=20)
except Exception:
    time.sleep(2)
shot("05-route-playback")
adb("shell", "input", "keyevent", "KEYCODE_HOME")
time.sleep(1.5)
shot("06-floating-widget")

ui.force_stop()
adb(
    "shell", "am", "start", "-W", "-n", f"{PACKAGE}/.MainActivity",
    "--ez", "pinmover_start_joystick", "true",
    "--es", "pinmover_night_mode", "no",
)
time.sleep(2)
complete_setup()
time.sleep(1.5)
shot("07-joystick")

ui.force_stop()
ui.launch(night_mode="no")
complete_setup()
if ui.exists(tag="pinmover_favorite"):
    ui.tap(tag="pinmover_favorite")
    time.sleep(0.6)
ui.tap(tag="pinmover_nav_places")
ui.wait_for(tag="pinmover_places")
shot("08-places")
print("Play listing captures complete")
PY

for shot in 01-map-home 02-setup 03-search 04-running 05-route-playback 06-floating-widget 07-joystick 08-places; do
  test -s "$SHOT_DIR/${shot}.png"
done
test -s "$VIDEO_DIR/pinmover-fgs-demo.mp4"

adb shell wm size reset || true
adb shell wm density reset || true
adb shell am broadcast -a com.android.systemui.demo -e command exit || true
