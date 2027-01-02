#!/usr/bin/env python3
"""Minimal UiAutomator driver for PinMover screenshot capture."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.check_output(["adb", *args], text=True)


def overlay_dump_text():
    commands = [
        ["adb", "shell", "cat", "/sdcard/Android/data/com.rzr2.pinmover/files/overlay-ui.xml"],
        ["adb", "shell", "run-as", "com.rzr2.pinmover", "cat", "files/overlay-ui.xml"],
    ]
    for command in commands:
        try:
            xml = subprocess.check_output(command, text=True, stderr=subprocess.DEVNULL)
        except subprocess.CalledProcessError:
            continue
        if xml.strip():
            return xml
    return ""


def dump_overlays():
    xml = overlay_dump_text()
    if not xml.strip():
        return None
    try:
        return ET.fromstring(xml)
    except ET.ParseError:
        return None


def dump_ui():
    subprocess.check_call(
        ["adb", "shell", "uiautomator", "dump", "/sdcard/uidump.xml"],
        stdout=subprocess.DEVNULL,
    )
    xml = subprocess.check_output(["adb", "exec-out", "cat", "/sdcard/uidump.xml"])
    root = ET.fromstring(xml)
    overlay = dump_overlays()
    if overlay is not None:
        for node in overlay.iter("node"):
            root.append(node)
    return root


def bounds_center(node):
    match = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
    if not match:
        raise RuntimeError(f"missing bounds for {node.attrib}")
    left, top, right, bottom = map(int, match.groups())
    return (left + right) // 2, (top + bottom) // 2


def find_node(root, tag=None, text=None):
    for node in root.iter("node"):
        resource_id = node.attrib.get("resource-id", "")
        content_desc = node.attrib.get("content-desc", "")
        if tag and (
            resource_id == tag
            or resource_id.endswith("/" + tag)
            or resource_id.endswith(":" + tag)
            or content_desc == tag
            or tag in content_desc
        ):
            return node
        if text and (
            node.attrib.get("text") == text or node.attrib.get("content-desc") == text
        ):
            return node
    return None


def wait_for(tag=None, text=None, timeout=20):
    deadline = time.time() + timeout
    last = None
    while time.time() < deadline:
        last = dump_ui()
        node = find_node(last, tag=tag, text=text)
        if node is not None:
            return node
        time.sleep(0.4)
    raise RuntimeError(f"UI node tag={tag} text={text} not found")


def exists(tag=None, text=None):
    return find_node(dump_ui(), tag=tag, text=text) is not None


def tap(tag=None, text=None):
    node = wait_for(tag=tag, text=text)
    x, y = bounds_center(node)
    subprocess.check_call(["adb", "shell", "input", "tap", str(x), str(y)])
    time.sleep(0.4)


def screen_size():
    output = subprocess.check_output(["adb", "shell", "wm", "size"], text=True)
    override = None
    physical = None
    for line in output.splitlines():
        if "Override size:" in line:
            override = line.split(":")[-1].strip()
        elif "Physical size:" in line:
            physical = line.split(":")[-1].strip()
    size = override or physical or "720x1280"
    width, height = size.split("x")
    return int(width), int(height)


def swipe_up():
    width, height = screen_size()
    x = width // 2
    subprocess.check_call(
        ["adb", "shell", "input", "swipe", str(x), str(int(height * 0.78)), str(x), str(int(height * 0.32)), "200"]
    )
    time.sleep(0.3)


def ime_shown():
    dump = subprocess.check_output(["adb", "shell", "dumpsys", "input_method"], text=True)
    return "mInputShown=true" in dump or "mIsInputViewShown=true" in dump


def hide_ime_keep_sheet():
    if exists(tag="pinmover_confirm_coordinates") and not ime_shown():
        return
    # BACK and Escape dismiss the coordinate sheet on API 29. Tap the sheet
    # title so the IME can close without hitting the scrim. A tap at 42% of a
    # 360 dp screen lands on the scrim and closes the sheet.
    root = dump_ui()
    target = find_node(root, text="Enter coordinates")
    if target is None:
        return
    x, y = bounds_center(target)
    subprocess.check_call(["adb", "shell", "input", "tap", str(x), str(y)])
    time.sleep(0.4)


def swipe_sheet_up():
    root = dump_ui()
    anchor = (
        find_node(root, tag="pinmover_longitude")
        or find_node(root, tag="pinmover_latitude")
        or find_node(root, tag="pinmover_paste_coordinates")
    )
    if anchor is None:
        swipe_up()
        return
    x, y = bounds_center(anchor)
    end_y = max(80, y - 280)
    subprocess.check_call(
        ["adb", "shell", "input", "swipe", str(x), str(y), str(x), str(end_y), "200"]
    )
    time.sleep(0.3)


def reveal(tag=None, text=None, attempts=6):
    for _ in range(attempts):
        if exists(tag=tag, text=text):
            return
        swipe_sheet_up()
    wait_for(tag=tag, text=text)


def confirm_coordinates():
    hide_ime_keep_sheet()
    if not exists(tag="pinmover_confirm_coordinates") and not exists(text="Use this pin"):
        if not exists(tag="pinmover_latitude"):
            root = dump_ui()
            texts = [node.attrib.get("text", "") for node in root.iter("node") if node.attrib.get("text")]
            ids = [node.attrib.get("resource-id", "") for node in root.iter("node") if node.attrib.get("resource-id")]
            raise RuntimeError(
                f"Coordinate sheet closed before Confirm texts={texts[:20]} ids={ids[:30]}"
            )
        reveal(tag="pinmover_confirm_coordinates")
    if exists(tag="pinmover_confirm_coordinates"):
        tap(tag="pinmover_confirm_coordinates")
        return
    tap(text="Use this pin")


def type_into(tag, value):
    tap(tag=tag)
    time.sleep(0.2)
    subprocess.check_call(["adb", "shell", "input", "keyevent", "KEYCODE_MOVE_END"])
    for _ in range(16):
        subprocess.check_call(["adb", "shell", "input", "keyevent", "KEYCODE_DEL"])
    subprocess.check_call(["adb", "shell", "input", "text", value])
    # Leave the IME up. BACK and Escape dismiss the coordinate sheet on API 29.
    time.sleep(0.3)


def hide_ime():
    dump = subprocess.check_output(["adb", "shell", "dumpsys", "input_method"], text=True)
    if "mInputShown=true" not in dump:
        return
    # BACK hides the IME first. A second BACK would leave search, so tap the
    # app bar instead of sending another key. y=120 hits the search field and
    # leaves the keyboard up.
    subprocess.check_call(["adb", "shell", "input", "tap", "220", "72"])
    time.sleep(0.3)


def screenshot(path):
    png = subprocess.check_output(["adb", "exec-out", "screencap", "-p"])
    if not png:
        raise RuntimeError(f"empty screenshot for {path}")
    with open(path, "wb") as handle:
        handle.write(png)
    print(f"Wrote {path}")


def launch(night_mode=None, extras=None):
    command = [
        "adb", "shell", "am", "start", "-W", "-n",
        "com.rzr2.pinmover/.MainActivity",
    ]
    if night_mode in ("yes", "no"):
        command.extend(["--es", "pinmover_night_mode", night_mode])
    if extras:
        for key, value in extras.items():
            command.extend(["--es", key, value])
    subprocess.check_call(command)
    time.sleep(1.2)
    dismiss_location_off_warning()


def dismiss_location_off_warning():
    deadline = time.time() + 2.0
    while time.time() < deadline:
        root = dump_ui()
        packages = {node.attrib.get("package", "") for node in root.iter("node")}
        if "com.google.android.gms" in packages:
            for label in ("No thanks", "No, thanks", "Close", "OK", "Cancel"):
                node = find_node(root, text=label)
                if node is not None:
                    x, y = bounds_center(node)
                    subprocess.check_call(["adb", "shell", "input", "tap", str(x), str(y)])
                    time.sleep(0.4)
                    return
            subprocess.check_call(["adb", "shell", "input", "keyevent", "KEYCODE_BACK"])
            time.sleep(0.4)
            return
        time.sleep(0.2)


def dismiss_crash_dialog():
    root = dump_ui()
    packages = {node.attrib.get("package", "") for node in root.iter("node")}
    if "android" not in packages and "com.android.systemui" not in packages:
        return
    for label in ("Close app", "Close", "OK", "Wait"):
        node = find_node(root, text=label)
        if node is not None:
            x, y = bounds_center(node)
            subprocess.check_call(["adb", "shell", "input", "tap", str(x), str(y)])
            time.sleep(0.4)
            return


def stop_session_if_running():
    try:
        launch()
        dismiss_crash_dialog()
        dismiss_location_off_warning()
        if exists(tag="pinmover_stop"):
            tap(tag="pinmover_stop")
            time.sleep(0.8)
    except Exception:
        pass


def force_stop():
    # Step 8 resumes a live persisted session on the next launch. Design-QA
    # must Stop first so later idle screenshots are not a resumed mock.
    stop_session_if_running()
    subprocess.check_call(["adb", "shell", "am", "force-stop", "com.rzr2.pinmover"])
    time.sleep(0.4)


if __name__ == "__main__":
    print("ui-driver is a library", file=sys.stderr)
