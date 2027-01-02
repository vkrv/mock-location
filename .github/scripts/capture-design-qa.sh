#!/usr/bin/env bash
# Capture design-QA screenshots of guided setup and the map home in light,
# dark, and 200% font scale.
set -euo pipefail

API_LEVEL="${1:?API level is required}"
API_MAJOR="${API_LEVEL%%.*}"
PACKAGE="com.rzr2.pinmover"
OUT_DIR="screenshots-api-${API_LEVEL}"
DRIVER="$(dirname "$0")/ui-driver.py"

mkdir -p "$OUT_DIR"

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
  # `cmd uimode` exists from API 29. API 26 design-QA still forces the Compose
  # theme with the debug night-mode extra.
  local uimode
  uimode="$(adb shell cmd uimode night 2>/dev/null | tr -d '\r' || true)"
  echo "Requested theme=${theme}; uimode=${uimode:-unavailable}"
}

set_font() {
  adb shell settings put system font_scale "$1"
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

assert_theme_pixels() {
  local path="$1"
  local theme="$2"
  python3 - "$path" "$theme" <<'PY'
import struct, sys, zlib

path, theme = sys.argv[1], sys.argv[2]
data = open(path, "rb").read()
if data[:8] != b"\x89PNG\r\n\x1a\n":
    raise SystemExit(f"{path} is not a PNG")

def chunks(buf):
    offset = 8
    while offset + 8 <= len(buf):
        length = struct.unpack(">I", buf[offset:offset + 4])[0]
        ctype = buf[offset + 4:offset + 8]
        payload = buf[offset + 8:offset + 8 + length]
        yield ctype, payload
        offset += 12 + length

width = height = None
bit_depth = color_type = None
idat = b""
for ctype, payload in chunks(data):
    if ctype == b"IHDR":
        width, height, bit_depth, color_type = struct.unpack(">IIBB", payload[:10])
    elif ctype == b"IDAT":
        idat += payload
    elif ctype == b"IEND":
        break

if width is None or bit_depth != 8 or color_type not in (2, 6):
    raise SystemExit(f"{path}: unsupported PNG format")

raw = zlib.decompress(idat)
bpp = 3 if color_type == 2 else 4
stride = width * bpp
rows = []
i = 0
prev = bytearray(stride)
for _ in range(height):
    filter_type = raw[i]
    i += 1
    row = bytearray(raw[i:i + stride])
    i += stride
    if filter_type == 1:
        for x in range(stride):
            left = row[x - bpp] if x >= bpp else 0
            row[x] = (row[x] + left) & 255
    elif filter_type == 2:
        for x in range(stride):
            row[x] = (row[x] + prev[x]) & 255
    elif filter_type == 3:
        for x in range(stride):
            left = row[x - bpp] if x >= bpp else 0
            row[x] = (row[x] + ((left + prev[x]) // 2)) & 255
    elif filter_type == 4:
        def paeth(a, b, c):
            p = a + b - c
            pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
            if pa <= pb and pa <= pc:
                return a
            if pb <= pc:
                return b
            return c
        for x in range(stride):
            left = row[x - bpp] if x >= bpp else 0
            up = prev[x]
            up_left = prev[x - bpp] if x >= bpp else 0
            row[x] = (row[x] + paeth(left, up, up_left)) & 255
    elif filter_type != 0:
        raise SystemExit(f"{path}: unsupported PNG filter {filter_type}")
    rows.append(row)
    prev = row

# Setup samples the welcome surface. Map samples the floating search bar.
sample_y = 0.82 if "setup-" in path or "welcome" in path else 0.10
cx, cy = width // 2, int(height * sample_y)
idx = cx * bpp
r, g, b = rows[cy][idx], rows[cy][idx + 1], rows[cy][idx + 2]
luma = 0.2126 * r + 0.7152 * g + 0.0722 * b
print(f"{path}: sample=({r},{g},{b}) luma={luma:.1f} theme={theme}")
if theme == "dark" and luma > 110:
    raise SystemExit(f"{path} is not dark (luma {luma:.1f})")
if theme != "dark" and luma < 120:
    raise SystemExit(f"{path} is not light (luma {luma:.1f})")
PY
}

capture_variant() {
  local variant="$1"
  python3 - "$OUT_DIR" "$variant" "$DRIVER" "${PINMOVER_NIGHT_MODE:-no}" <<'PY'
import importlib.util
import sys
import time

out_dir, variant, driver_path, night_mode = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
spec = importlib.util.spec_from_file_location("ui_driver", driver_path)
ui = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ui)

def shot(name):
    time.sleep(0.8)
    ui.screenshot(f"{out_dir}/{name}-{variant}.png")

ui.force_stop()
ui.launch(night_mode=night_mode)
ui.wait_for(tag="pinmover_setup_welcome")
shot("setup-welcome")

ui.tap(tag="pinmover_setup_continue")
if ui.exists(text="Turn on Developer options"):
    shot("setup-developer-options")
    ui.tap(tag="pinmover_setup_primary")
ui.wait_for(text="Select PinMover as the mock location app")
shot("setup-mock-app")

ui.tap(tag="pinmover_setup_back")
if ui.exists(tag="pinmover_setup_back"):
    ui.tap(tag="pinmover_setup_back")
ui.wait_for(tag="pinmover_setup_not_now")
ui.tap(tag="pinmover_setup_not_now")
ui.wait_for(tag="pinmover_readiness_banner")
shot("setup-blocked-home")
PY

  prepare_ready
  python3 - "$OUT_DIR" "$variant" "$DRIVER" "${PINMOVER_NIGHT_MODE:-no}" <<'PY'
import importlib.util
import sys
import time

out_dir, variant, driver_path, night_mode = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
spec = importlib.util.spec_from_file_location("ui_driver", driver_path)
ui = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ui)
import subprocess

def shot(name, wait=0.8):
    time.sleep(wait)
    ui.screenshot(f"{out_dir}/{name}-{variant}.png")

def wait_for_map_or_fallback(timeout=20):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if (
            ui.exists(tag="pinmover_map_fallback")
            or ui.exists(tag="pinmover_map_ready")
            or ui.exists(tag="pinmover_map")
        ):
            return
        time.sleep(0.4)
    root = ui.dump_ui()
    texts = [node.attrib.get("text", "") for node in root.iter("node") if node.attrib.get("text")]
    ids = [node.attrib.get("resource-id", "") for node in root.iter("node") if node.attrib.get("resource-id")]
    raise RuntimeError(f"Map home did not appear texts={texts[:20]} ids={ids[:30]}")

ui.force_stop()
ui.launch(night_mode=night_mode)
ui.wait_for(tag="pinmover_search")
wait_for_map_or_fallback()
# Give vector tiles time to paint when the network can reach OpenFreeMap.
deadline = time.time() + 32
while time.time() < deadline:
    if ui.exists(tag="pinmover_map_ready"):
        break
    time.sleep(0.5)
if not ui.exists(tag="pinmover_map_ready"):
    ui.force_stop()
    ui.launch(night_mode=night_mode)
    ui.wait_for(tag="pinmover_search")
    deadline = time.time() + 32
    while time.time() < deadline:
        if ui.exists(tag="pinmover_map_ready"):
            break
        time.sleep(0.5)
time.sleep(2)
shot("map-idle", wait=0.2)

ui.tap(tag="pinmover_nav_places")
ui.wait_for(tag="pinmover_places")
shot("places-empty")
ui.tap(tag="pinmover_places_tab_history")
shot("places-empty-history")
ui.tap(tag="pinmover_nav_map")
ui.wait_for(tag="pinmover_search")
wait_for_map_or_fallback()

ui.tap(tag="pinmover_enter_coordinates")
ui.wait_for(tag="pinmover_latitude")
shot("coordinate-entry")
ui.type_into("pinmover_latitude", "48.8584")
ui.type_into("pinmover_longitude", "2.2945")
ui.tap(tag="pinmover_confirm_coordinates")
ui.wait_for(tag="pinmover_pin_coordinate")
deadline = time.time() + 25
while time.time() < deadline:
    if ui.exists(tag="pinmover_map_pin"):
        break
    time.sleep(0.4)
else:
    root = ui.dump_ui()
    texts = [node.attrib.get("text", "") for node in root.iter("node") if node.attrib.get("text")]
    ids = [node.attrib.get("resource-id", "") for node in root.iter("node") if node.attrib.get("resource-id")]
    raise RuntimeError(f"Map pin did not appear texts={texts[:20]} ids={ids[:30]}")
time.sleep(1)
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
# searchOpen is saveable, so relaunching MainActivity can leave search on screen.
if ui.exists(tag="pinmover_search_back"):
    ui.tap(tag="pinmover_search_back")
ui.wait_for(tag="pinmover_start")

ui.tap(tag="pinmover_start")
deadline = time.time() + 20
while time.time() < deadline:
    texts = " ".join(
        (node.attrib.get("text", "") + " " + node.attrib.get("content-desc", ""))
        for node in ui.dump_ui().iter("node")
    )
    if "Mock location on" in texts or "Mocking" in texts:
        break
    time.sleep(0.4)
else:
    raise SystemExit("Engine did not reach the running state before screenshot")
shot("map-running")
shot("map-running-status")
ui.tap(tag="pinmover_stop")

ui.tap(tag="pinmover_nav_map")
ui.wait_for(tag="pinmover_start")
ui.tap(tag="pinmover_favorite")
ui.tap(tag="pinmover_start")
deadline = time.time() + 20
while time.time() < deadline:
    texts = " ".join(
        (node.attrib.get("text", "") + " " + node.attrib.get("content-desc", ""))
        for node in ui.dump_ui().iter("node")
    )
    if "Mock location on" in texts or "Mocking" in texts:
        break
    time.sleep(0.4)
ui.tap(tag="pinmover_stop")
ui.tap(tag="pinmover_nav_places")
ui.wait_for(tag="pinmover_place_row")
shot("places-populated")
ui.tap(tag="pinmover_place_overflow")
ui.wait_for(tag="pinmover_place_rename")
ui.tap(tag="pinmover_place_rename")
ui.wait_for(tag="pinmover_places_rename_dialog")
shot("places-rename-dialog")
ui.tap(text="Cancel")
ui.tap(tag="pinmover_place_overflow")
ui.wait_for(tag="pinmover_place_delete")
ui.tap(tag="pinmover_place_delete")
ui.wait_for(text="Undo")
shot("places-delete-undo")
ui.tap(text="Undo")

ui.tap(tag="pinmover_nav_settings")
ui.wait_for(tag="pinmover_settings")
shot("settings")
deadline = time.time() + 12
while time.time() < deadline and not ui.exists(tag="pinmover_settings_theme"):
    ui.swipe_up()
shot("settings-appearance")
deadline = time.time() + 12
while time.time() < deadline and not ui.exists(tag="pinmover_settings_keep_running"):
    ui.swipe_up()
ui.tap(tag="pinmover_settings_keep_running")
ui.wait_for(tag="pinmover_keep_running")
shot("keep-running")
subprocess.check_call(["adb", "shell", "input", "keyevent", "KEYCODE_BACK"])
ui.wait_for(tag="pinmover_settings")
deadline = time.time() + 12
while time.time() < deadline and not ui.exists(tag="pinmover_licenses"):
    ui.swipe_up()
ui.tap(tag="pinmover_licenses")
ui.wait_for(tag="pinmover_license_screen")
shot("licenses")
PY

  # Routes, GPX error, playback sheet, and notification playback actions.
  python3 - "$DRIVER" <<'PY'
import importlib.util
import sys
driver_path = sys.argv[1]
spec = importlib.util.spec_from_file_location("ui_driver", driver_path)
ui = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ui)
ui.force_stop()
PY
  python3 - "$OUT_DIR" "$variant" "$DRIVER" "${PINMOVER_NIGHT_MODE:-no}" <<'PY'
import importlib.util
import subprocess
import sys
import time

out_dir, variant, driver_path, night_mode = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
spec = importlib.util.spec_from_file_location("ui_driver", driver_path)
ui = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ui)

def shot(name, wait=0.8):
    time.sleep(wait)
    ui.screenshot(f"{out_dir}/{name}-{variant}.png")

def launch_extra(*pairs):
    command = [
        "adb", "shell", "am", "start", "-W", "-n",
        "com.rzr2.pinmover/.MainActivity",
    ]
    if night_mode in ("yes", "no"):
        command.extend(["--es", "pinmover_night_mode", night_mode])
    quoted = []
    for item in pairs:
        if " " in item:
            quoted.append("'" + item.replace("'", "'\\''") + "'")
        else:
            quoted.append(item)
    command.extend(quoted)
    subprocess.check_call(command)
    time.sleep(1.2)

def wait_for_editor_map(timeout=32):
    ui.wait_for(tag="pinmover_route_editor", timeout=20)
    deadline = time.time() + timeout
    while time.time() < deadline:
        if ui.exists(tag="pinmover_map_ready") or ui.exists(tag="pinmover_map_fallback"):
            time.sleep(1.5)
            return
        time.sleep(0.4)

ui.force_stop()
ui.launch(night_mode=night_mode)
ui.wait_for(tag="pinmover_search")
ui.tap(tag="pinmover_nav_routes")
ui.wait_for(tag="pinmover_routes")
shot("routes-empty")
ui.tap(tag="pinmover_route_new")
wait_for_editor_map()
shot("route-editor")
ui.tap(tag="pinmover_route_add_coordinates")
ui.wait_for(tag="pinmover_latitude")
ui.type_into("pinmover_latitude", "48.8584")
ui.type_into("pinmover_longitude", "2.2945")
ui.tap(tag="pinmover_confirm_coordinates")
ui.tap(tag="pinmover_route_add_coordinates")
ui.wait_for(tag="pinmover_latitude")
ui.type_into("pinmover_latitude", "48.8602")
ui.type_into("pinmover_longitude", "2.2978")
ui.tap(tag="pinmover_confirm_coordinates")
time.sleep(0.8)
shot("route-editor-waypoints")

ui.force_stop()
launch_extra("--ez", "pinmover_seed_route", "true")
wait_for_editor_map()
ui.wait_for(text="Seine loop", timeout=15)
shot("route-editor-seeded")
subprocess.check_call(["adb", "shell", "input", "keyevent", "KEYCODE_BACK"])
ui.wait_for(tag="pinmover_routes")
ui.wait_for(tag="pinmover_route_row")
shot("routes-populated")

ui.force_stop()
launch_extra("--es", "pinmover_gpx_error", "This file is not valid GPX.")
ui.wait_for(tag="pinmover_route_import_error", timeout=20)
shot("gpx-import-error")

ui.force_stop()
launch_extra(
    "--ez", "pinmover_start_route", "true",
    "--es", "pinmover_playback_rate", "2.0",
)
ui.wait_for(tag="pinmover_playback_sheet", timeout=20)
deadline = time.time() + 20
while time.time() < deadline:
    if ui.exists(tag="pinmover_map_ready") or ui.exists(tag="pinmover_map_fallback"):
        break
    time.sleep(0.4)
time.sleep(1.2)
shot("playback-playing-2x")
ui.tap(tag="pinmover_playback_pause")
time.sleep(0.8)
shot("playback-paused-2x")

subprocess.check_call(["adb", "shell", "cmd", "statusbar", "expand-notifications"])
time.sleep(1.0)
shot("notification-playback")
subprocess.check_call(["adb", "shell", "cmd", "statusbar", "collapse"])
if ui.exists(tag="pinmover_stop"):
    ui.tap(tag="pinmover_stop")
PY

  # Step 7 overlays, rationale, tile, and revised editor.
  ./gradlew --no-daemon :locationclient:installDebug
  # Reinstall clears runtime grants. ClientActivity now asks for location so the
  # Play demo can show the received coordinate; grant it before launching.
  adb shell pm grant com.rzr2.pinmover.locationclient android.permission.ACCESS_FINE_LOCATION || true
  adb shell pm grant com.rzr2.pinmover.locationclient android.permission.ACCESS_COARSE_LOCATION || true
  if [ "$API_MAJOR" -ge 29 ]; then
    adb shell pm grant com.rzr2.pinmover.locationclient android.permission.ACCESS_BACKGROUND_LOCATION || true
  fi
  adb shell appops set "$PACKAGE" SYSTEM_ALERT_WINDOW allow || true
  python3 - "$OUT_DIR" "$variant" "$DRIVER" "${PINMOVER_NIGHT_MODE:-no}" <<'PY'
import importlib.util
import subprocess
import sys
import time

out_dir, variant, driver_path, night_mode = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
spec = importlib.util.spec_from_file_location("ui_driver", driver_path)
ui = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ui)

def shot(name, wait=0.8):
    time.sleep(wait)
    ui.screenshot(f"{out_dir}/{name}-{variant}.png")

def launch_extra(*pairs):
    command = [
        "adb", "shell", "am", "start", "-W", "-n",
        "com.rzr2.pinmover/.MainActivity",
    ]
    if night_mode in ("yes", "no"):
        command.extend(["--es", "pinmover_night_mode", night_mode])
    command.extend(pairs)
    subprocess.check_call(command)
    time.sleep(1.2)

ui.force_stop()
launch_extra("--ez", "pinmover_overlay_rationale", "true")
ui.wait_for(tag="pinmover_overlay_rationale", timeout=20)
shot("overlay-rationale")

ui.force_stop()
launch_extra("--ez", "pinmover_seed_route", "true")
deadline = time.time() + 32
ui.wait_for(tag="pinmover_route_editor", timeout=20)
ui.wait_for(text="Seine loop", timeout=15)
while time.time() < deadline:
    if ui.exists(tag="pinmover_map_ready") or ui.exists(tag="pinmover_map_fallback"):
        time.sleep(1.5)
        break
    time.sleep(0.4)
shot("route-editor-collapsed")
if ui.exists(tag="pinmover_route_sheet_expand"):
    ui.tap(tag="pinmover_route_sheet_expand")
    time.sleep(0.6)
shot("route-editor-revised")

ui.force_stop()
launch_extra("--ez", "pinmover_start_route", "true", "--es", "pinmover_playback_rate", "2.0")
ui.wait_for(tag="pinmover_playback_sheet", timeout=20)
time.sleep(1.0)
subprocess.check_call(["adb", "shell", "input", "keyevent", "KEYCODE_HOME"])
time.sleep(0.6)
subprocess.check_call([
    "adb", "shell", "am", "start", "-W", "-n",
    "com.rzr2.pinmover.locationclient/.ClientActivity",
])
deadline = time.time() + 20
while time.time() < deadline:
    if ui.exists(tag="pinmover_widget") or ui.exists(tag="pinmover_widget_pause"):
        break
    time.sleep(0.4)
else:
    root = ui.dump_ui()
    ids = [node.attrib.get("resource-id", "") for node in root.iter("node") if node.attrib.get("resource-id")]
    descs = [node.attrib.get("content-desc", "") for node in root.iter("node") if node.attrib.get("content-desc")]
    windows = subprocess.check_output(["adb", "shell", "dumpsys", "window", "windows"], text=True)
    overlay_lines = [line.strip() for line in windows.splitlines() if "pinmover" in line.lower() or "APPLICATION_OVERLAY" in line or "ty=2038" in line]
    raise SystemExit(
        "Playback widget did not appear over the other app "
        f"ids={ids[:40]} descs={descs[:20]} windows={overlay_lines[:12]} "
        f"overlay_dump={ui.overlay_dump_text()[:500]!r}"
    )
shot("widget-expanded-over-app")
ui.tap(tag="pinmover_widget_collapse")
deadline = time.time() + 10
while time.time() < deadline:
    if ui.exists(tag="pinmover_widget_puck"):
        break
    time.sleep(0.4)
else:
    raise SystemExit("Collapsed playback puck did not appear")
shot("widget-collapsed-over-app")
if variant == "dark":
    shot("widget-collapsed-over-app-dark")
    ui.tap(tag="pinmover_widget_puck")
    time.sleep(0.6)
    shot("widget-expanded-over-app-dark")
    ui.tap(tag="pinmover_widget_collapse")
subprocess.check_call(["adb", "shell", "cmd", "statusbar", "expand-notifications"])
time.sleep(1.0)
shot("notification-playback-redesign")
subprocess.check_call(["adb", "shell", "cmd", "statusbar", "collapse"])

ui.force_stop()
launch_extra("--ez", "pinmover_start_joystick", "true")
deadline = time.time() + 20
while time.time() < deadline:
    if ui.exists(tag="pinmover_joystick") or ui.exists(tag="pinmover_joystick_pad"):
        break
    time.sleep(0.4)
subprocess.check_call(["adb", "shell", "input", "keyevent", "KEYCODE_HOME"])
time.sleep(0.6)
subprocess.check_call([
    "adb", "shell", "am", "start", "-W", "-n",
    "com.rzr2.pinmover.locationclient/.ClientActivity",
])
deadline = time.time() + 20
while time.time() < deadline:
    if ui.exists(tag="pinmover_joystick") or ui.exists(tag="pinmover_joystick_pad"):
        break
    time.sleep(0.4)
else:
    root = ui.dump_ui()
    ids = [node.attrib.get("resource-id", "") for node in root.iter("node") if node.attrib.get("resource-id")]
    raise SystemExit(
        f"Joystick overlay did not appear over the other app ids={ids[:40]} "
        f"overlay_dump={ui.overlay_dump_text()[:500]!r}"
    )
shot("joystick-overlay")
if variant == "dark":
    shot("joystick-overlay-dark")

subprocess.call(["adb", "shell", "cmd", "statusbar", "add-tile", "com.rzr2.pinmover/.tile.PinMoverTileService"])
subprocess.check_call(["adb", "shell", "cmd", "statusbar", "expand-settings"])
time.sleep(1.0)
shot("quick-settings-tile")
subprocess.check_call(["adb", "shell", "cmd", "statusbar", "collapse"])
if ui.exists(tag="pinmover_stop"):
    ui.tap(tag="pinmover_stop")
ui.force_stop()
PY

  # Offline / tile-failure fallback, forced with unreachable endpoints.
  python3 - "$DRIVER" <<'PY'
import importlib.util
import sys
driver_path = sys.argv[1]
spec = importlib.util.spec_from_file_location("ui_driver", driver_path)
ui = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ui)
ui.force_stop()
PY
  python3 - "$OUT_DIR" "$variant" "$DRIVER" "${PINMOVER_NIGHT_MODE:-no}" <<'PY'
import importlib.util
import subprocess
import sys
import time

out_dir, variant, driver_path, night_mode = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
spec = importlib.util.spec_from_file_location("ui_driver", driver_path)
ui = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ui)

command = [
    "adb", "shell", "am", "start", "-W", "-n",
    "com.rzr2.pinmover/.MainActivity",
    "--es", "pinmover_map_style_url", "https://127.0.0.1:1/unreachable-style.json",
    "--es", "pinmover_photon_base_url", "https://127.0.0.1:1",
]
if night_mode in ("yes", "no"):
    command.extend(["--es", "pinmover_night_mode", night_mode])
# -S force-stops first so debug style overrides apply in a fresh process.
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
ui.screenshot(f"{out_dir}/map-offline-fallback-{variant}.png")
PY

  local theme="light"
  if [ "$variant" = "dark" ]; then
    theme="dark"
  fi
  assert_theme_pixels "$OUT_DIR/setup-welcome-${variant}.png" "$theme"
  assert_theme_pixels "$OUT_DIR/map-idle-${variant}.png" "$theme"
  if [ "$variant" = "dark" ]; then
    assert_theme_pixels "$OUT_DIR/map-idle-dark.png" "dark"
  fi
}

./gradlew --no-daemon :app:installDebug
adb wait-for-device
# Keep overlays off for the earlier map and playback captures.
adb shell appops set "$PACKAGE" SYSTEM_ALERT_WINDOW deny || true

for variant in light dark font2; do
  case "$variant" in
    light) set_theme light; set_font 1.0 ;;
    dark) set_theme dark; set_font 1.0 ;;
    font2) set_theme light; set_font 2.0 ;;
  esac
  prepare_incomplete_setup
  capture_variant "$variant"
done

set_theme light
set_font 1.0
prepare_ready

if [ "$API_LEVEL" = "36" ]; then
  adb shell wm size 1080x2400
  adb shell wm density 420
  sleep 2
  COMPACT_DIR="screenshots-compact-api-${API_LEVEL}"
  mkdir -p "$COMPACT_DIR"
  python3 - "$COMPACT_DIR" "$DRIVER" <<'PY'
import importlib.util
import subprocess
import sys
import time

out_dir, driver_path = sys.argv[1], sys.argv[2]
spec = importlib.util.spec_from_file_location("ui_driver", driver_path)
ui = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ui)

def shot(name, wait=0.8):
    time.sleep(wait)
    ui.screenshot(f"{out_dir}/{name}-compact.png")

ui.force_stop()
ui.launch(night_mode="no")
ui.wait_for(tag="pinmover_search")
ui.wait_for(tag="pinmover_nav_bar")
if ui.exists(tag="pinmover_nav_rail"):
    raise SystemExit("Compact phone layout showed the navigation rail")
time.sleep(2)
shot("map-idle")
ui.tap(tag="pinmover_nav_places")
ui.wait_for(tag="pinmover_places")
shot("places-empty")
ui.tap(tag="pinmover_nav_map")
ui.wait_for(tag="pinmover_enter_coordinates")
ui.tap(tag="pinmover_enter_coordinates")
ui.wait_for(tag="pinmover_latitude")
ui.type_into("pinmover_latitude", "48.8584")
ui.type_into("pinmover_longitude", "2.2945")
ui.tap(tag="pinmover_confirm_coordinates")
ui.wait_for(tag="pinmover_start")
ui.tap(tag="pinmover_start")
deadline = time.time() + 20
while time.time() < deadline:
    texts = " ".join(
        (node.attrib.get("text", "") + " " + node.attrib.get("content-desc", ""))
        for node in ui.dump_ui().iter("node")
    )
    if "Mock location on" in texts or "Mocking" in texts:
        break
    time.sleep(0.4)
else:
    raise SystemExit("Engine did not reach the running state before compact screenshot")
shot("map-running")
ui.tap(tag="pinmover_stop")
ui.tap(tag="pinmover_nav_routes")
ui.wait_for(tag="pinmover_routes")
shot("routes-empty")
ui.tap(tag="pinmover_route_new")
ui.wait_for(tag="pinmover_route_editor")
shot("route-editor-collapsed")
subprocess.check_call(["adb", "shell", "input", "keyevent", "KEYCODE_BACK"])
ui.tap(tag="pinmover_nav_settings")
ui.wait_for(tag="pinmover_settings")
shot("settings")
deadline = time.time() + 12
while time.time() < deadline and not ui.exists(tag="pinmover_settings_theme"):
    ui.swipe_up()
shot("settings-appearance")
deadline = time.time() + 12
while time.time() < deadline and not ui.exists(tag="pinmover_settings_keep_running"):
    ui.swipe_up()
ui.tap(tag="pinmover_settings_keep_running")
ui.wait_for(tag="pinmover_keep_running")
shot("keep-running")
subprocess.check_call(["adb", "shell", "input", "keyevent", "KEYCODE_BACK"])
ui.tap(tag="pinmover_nav_map")
ui.wait_for(tag="pinmover_search")
shot("map-idle-after-settings")
PY
  adb shell am start -W -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:com.rzr2.pinmover
  sleep 1
  adb exec-out screencap -p > "$COMPACT_DIR/launcher-icon-compact.png"
  adb shell wm size reset || true
  adb shell wm density reset || true
fi

adb shell am start -W -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:"$PACKAGE"
sleep 1
adb exec-out screencap -p > "$OUT_DIR/launcher-icon-light.png"

cp "$OUT_DIR/map-running-light.png" "screenshot-api-${API_LEVEL}.png"
bash "$(dirname "$0")/check-screenshot-manifest.sh" "$OUT_DIR" "$(dirname "$0")/manifests/design-qa.txt"
if [ "$API_LEVEL" = "36" ]; then
  bash "$(dirname "$0")/check-screenshot-manifest.sh" "screenshots-compact-api-${API_LEVEL}" "$(dirname "$0")/manifests/design-qa-compact.txt"
fi
echo "Wrote design-QA screenshots in $OUT_DIR"
