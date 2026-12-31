#!/usr/bin/env bash
# Reinstall PinMover, select it as the mock location app, start a fixed mock
# from the UI, and capture a screenshot of the running engine.
set -euo pipefail

API_LEVEL="${1:?API level is required}"
SCREENSHOT="screenshot-api-${API_LEVEL}.png"
PACKAGE="io.github.vkrv.pinmover"
ACTIVITY="${PACKAGE}/.MainActivity"

./gradlew --no-daemon :app:installDebug
adb shell settings put secure location_mode 3 || true
adb shell cmd location set-location-enabled true || true
adb shell pm grant "$PACKAGE" android.permission.ACCESS_COARSE_LOCATION || true
if [ "$API_LEVEL" -ge 33 ]; then
  adb shell pm grant "$PACKAGE" android.permission.POST_NOTIFICATIONS || true
fi
adb shell appops set "$PACKAGE" android:mock_location allow

adb shell am start -W -n "$ACTIVITY"

ready=0
for _ in $(seq 1 30); do
  if adb shell dumpsys activity activities | grep -F "$ACTIVITY" >/dev/null; then
    ready=1
    break
  fi
  sleep 1
done

if [ "$ready" -ne 1 ]; then
  echo "MainActivity did not become visible" >&2
  adb shell dumpsys activity activities >&2 || true
  exit 1
fi

python3 - "$PACKAGE" <<'PY'
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

package = sys.argv[1]

def adb(*args):
    return subprocess.check_output(["adb", *args], text=True)

def dump_ui():
    subprocess.check_call(["adb", "shell", "uiautomator", "dump", "/sdcard/uidump.xml"], stdout=subprocess.DEVNULL)
    xml = subprocess.check_output(["adb", "exec-out", "cat", "/sdcard/uidump.xml"])
    return ET.fromstring(xml)

def bounds_center(node):
    match = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
    if not match:
        raise RuntimeError(f"missing bounds for {node.attrib}")
    left, top, right, bottom = map(int, match.groups())
    return (left + right) // 2, (top + bottom) // 2

def find_node(root, tag):
    for node in root.iter("node"):
        resource_id = node.attrib.get("resource-id", "")
        if resource_id == tag or resource_id.endswith("/" + tag) or resource_id.endswith(":" + tag):
            return node
        if node.attrib.get("content-desc") == tag:
            return node
    return None

def wait_for(tag, timeout=20):
    deadline = time.time() + timeout
    last = None
    while time.time() < deadline:
        last = dump_ui()
        node = find_node(last, tag)
        if node is not None:
            return node
        time.sleep(0.5)
    raise RuntimeError(f"UI node {tag} not found")

def tap(tag):
    node = wait_for(tag)
    x, y = bounds_center(node)
    subprocess.check_call(["adb", "shell", "input", "tap", str(x), str(y)])

def unfocus():
    root = dump_ui()
    for node in root.iter("node"):
        if node.attrib.get("text") == "Engine status":
            x, y = bounds_center(node)
            subprocess.check_call(["adb", "shell", "input", "tap", str(x), str(y)])
            time.sleep(0.3)
            return

def type_into(tag, value):
    unfocus()
    tap(tag)
    time.sleep(0.3)
    subprocess.check_call(["adb", "shell", "input", "keyevent", "KEYCODE_MOVE_END"])
    for _ in range(16):
        subprocess.check_call(["adb", "shell", "input", "keyevent", "KEYCODE_DEL"])
    # adb input text does not like some punctuation; coordinates here are plain decimals.
    subprocess.check_call(["adb", "shell", "input", "text", value])
    unfocus()

type_into("pinmover_latitude", "48.8584")
type_into("pinmover_longitude", "2.2945")
unfocus()
root = dump_ui()
start = None
for node in root.iter("node"):
    if node.attrib.get("text") == "Start" or node.attrib.get("resource-id", "").endswith("pinmover_start"):
        start = node
        break
if start is None:
    raise SystemExit("Start button not found")
x, y = bounds_center(start)
subprocess.check_call(["adb", "shell", "input", "tap", str(x), str(y)])

deadline = time.time() + 20
while time.time() < deadline:
    root = dump_ui()
    texts = " ".join(node.attrib.get("text", "") for node in root.iter("node"))
    if "Mock location on" in texts or "Mocking" in texts:
        print("Engine is running")
        sys.exit(0)
    subprocess.check_call(["adb", "shell", "input", "swipe", "540", "1400", "540", "500", "200"])
    time.sleep(0.5)

raise SystemExit("Engine did not reach the running state before screenshot")
PY

sleep 1
adb exec-out screencap -p > "$SCREENSHOT"

if [ ! -s "$SCREENSHOT" ]; then
  echo "Screenshot $SCREENSHOT is missing or empty" >&2
  exit 1
fi

echo "Wrote $SCREENSHOT"
