#!/usr/bin/env python3
"""Drive PinMover through the Play foreground-service demo shot list."""
from __future__ import annotations

import importlib.util
import subprocess
import sys
import time
from pathlib import Path

PAUSE = 2.0
NOTIFICATION_HOLD = 3.0


def load_driver(path: str):
    spec = importlib.util.spec_from_file_location("ui_driver", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def adb(*args: str, check: bool = True) -> subprocess.CompletedProcess:
    return subprocess.run(["adb", *args], check=check, text=True, capture_output=True)


def adb_ok(*args: str) -> None:
    subprocess.check_call(["adb", *args])


def apply_demo_mode() -> None:
    adb("shell", "settings", "put", "global", "sysui_demo_allowed", "1", check=False)
    for _ in range(3):
        adb("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "enter", check=False)
        time.sleep(0.4)
        adb(
            "shell", "am", "broadcast", "-a", "com.android.systemui.demo",
            "-e", "command", "clock", "-e", "hhmm", "1200", check=False,
        )
        adb(
            "shell", "am", "broadcast", "-a", "com.android.systemui.demo",
            "-e", "command", "battery", "-e", "level", "100", "-e", "plugged", "false", check=False,
        )
        adb(
            "shell", "am", "broadcast", "-a", "com.android.systemui.demo",
            "-e", "command", "network", "-e", "wifi", "show", "-e", "level", "4", check=False,
        )
        adb(
            "shell", "am", "broadcast", "-a", "com.android.systemui.demo",
            "-e", "command", "notifications", "-e", "visible", "true", check=False,
        )
        time.sleep(0.4)
    adb("shell", "settings", "put", "system", "show_touches", "1", check=False)


class DemoRecorder:
    def __init__(self, ui, out_dir: str, package: str, client: str, raw_video: str):
        self.ui = ui
        self.out_dir = Path(out_dir)
        self.package = package
        self.client = client
        self.raw_video = raw_video
        self.steps: list[str] = []
        self.record_started = 0.0
        self.record_proc: subprocess.Popen | None = None

    def log(self, message: str) -> None:
        elapsed = 0.0 if self.record_started == 0.0 else time.time() - self.record_started
        line = f"{elapsed:6.2f}s  {message}"
        print(line, flush=True)
        self.steps.append(line)

    def complete_setup(self) -> None:
        deadline = time.time() + 30
        while time.time() < deadline:
            if self.ui.exists(tag="pinmover_search") or self.ui.exists(tag="pinmover_start"):
                return
            root = self.ui.dump_ui()
            packages = {node.attrib.get("package", "") for node in root.iter("node")}
            if self.package not in packages:
                adb_ok("shell", "input", "keyevent", "KEYCODE_BACK")
                self.ui.launch(night_mode="no")
                continue
            if self.ui.exists(tag="pinmover_setup_go_to_map"):
                self.ui.tap(tag="pinmover_setup_go_to_map")
            elif self.ui.exists(tag="pinmover_setup_continue"):
                self.ui.tap(tag="pinmover_setup_continue")
            elif self.ui.exists(tag="pinmover_setup_secondary") and self.ui.exists(
                text="Select PinMover as the mock location app"
            ):
                self.ui.tap(tag="pinmover_setup_secondary")
            elif self.ui.exists(tag="pinmover_setup_primary"):
                self.ui.tap(tag="pinmover_setup_primary")
            elif self.ui.exists(tag="pinmover_finish_setup"):
                self.ui.tap(tag="pinmover_finish_setup")
            else:
                time.sleep(0.4)
        self.ui.wait_for(tag="pinmover_search", timeout=20)

    def wait_map(self) -> None:
        try:
            self.ui.wait_for(tag="pinmover_map_ready", timeout=40)
        except Exception:
            if self.ui.exists(tag="pinmover_map_fallback"):
                raise RuntimeError("map tiles failed; demo requires real OpenFreeMap tiles")
            time.sleep(4)
            if not self.ui.exists(tag="pinmover_map_ready"):
                raise RuntimeError("map tiles did not become ready")

    def seed_eiffel_pin(self) -> None:
        if not self.ui.exists(tag="pinmover_enter_coordinates"):
            self.ui.wait_for(tag="pinmover_enter_coordinates", timeout=15)
        self.ui.tap(tag="pinmover_enter_coordinates")
        self.ui.type_into("pinmover_latitude", "48.8584")
        self.ui.type_into("pinmover_longitude", "2.2945")
        self.ui.tap(tag="pinmover_confirm_coordinates")
        time.sleep(1.2)
        self.ui.wait_for(tag="pinmover_start", timeout=15)

    def wait_idle(self, timeout: float = 15) -> None:
        deadline = time.time() + timeout
        while time.time() < deadline:
            if self.ui.exists(tag="pinmover_start") and (
                self.ui.exists(text="Idle. Real location is unchanged.")
                or self.ui.exists(text="Real location is unchanged")
            ):
                return
            time.sleep(0.4)
        raise RuntimeError("PinMover did not reach the idle sheet")

    def wait_running(self, timeout: float = 15) -> None:
        deadline = time.time() + timeout
        while time.time() < deadline:
            if self.ui.exists(text="Mock location on") or self.ui.exists(tag="pinmover_stop"):
                return
            time.sleep(0.4)
        raise RuntimeError("Mock location on chip did not appear")

    def find_stop_action(self):
        root = self.ui.dump_ui()
        for node in root.iter("node"):
            text = node.attrib.get("text", "")
            desc = node.attrib.get("content-desc", "")
            if text == "Stop" or desc == "Stop":
                return node
        return None

    def wait_for_stop_action(self, timeout: float = 12.0):
        deadline = time.time() + timeout
        while time.time() < deadline:
            node = self.find_stop_action()
            if node is not None:
                return node
            time.sleep(0.4)
        raise RuntimeError("notification Stop action not found")

    def clear_dismissible_notifications(self) -> None:
        adb_ok("shell", "cmd", "statusbar", "expand-notifications")
        time.sleep(0.8)
        if self.ui.exists(text="Clear all"):
            self.ui.tap(text="Clear all")
            time.sleep(0.5)
        adb_ok("shell", "cmd", "statusbar", "collapse")
        time.sleep(0.4)

    def open_client(self) -> None:
        adb_ok(
            "shell",
            "am",
            "start",
            "-W",
            "-n",
            f"{self.client}/.ClientActivity",
        )

    def client_shows_mock(self) -> bool:
        root = self.ui.dump_ui()
        blob = " ".join(
            (node.attrib.get("text") or "") + " " + (node.attrib.get("content-desc") or "")
            for node in root.iter("node")
        )
        return "48.8584" in blob or "48.85840" in blob

    def prepare(self) -> tuple[tuple[int, int], tuple[int, int]]:
        apply_demo_mode()
        adb_ok("shell", "am", "force-stop", self.package)
        adb_ok("shell", "pm", "clear", self.package)
        adb_ok("shell", "appops", "set", self.package, "android:mock_location", "allow")
        adb_ok("shell", "pm", "grant", self.package, "android.permission.ACCESS_COARSE_LOCATION")
        adb_ok("shell", "pm", "grant", self.package, "android.permission.POST_NOTIFICATIONS")
        self.ui.launch(night_mode="no")
        self.complete_setup()
        self.wait_map()
        self.seed_eiffel_pin()
        self.wait_map()
        start = self.ui.wait_for(tag="pinmover_start", timeout=15)
        self.wait_idle()
        start_xy = self.ui.bounds_center(start)
        self.clear_dismissible_notifications()
        self.ui.launch(night_mode="no")
        self.wait_idle()

        # Warm the client so the recorded launch is not a cold splash.
        self.ui.tap(tag="pinmover_start")
        self.wait_running()
        self.open_client()
        warm_deadline = time.time() + 12
        while time.time() < warm_deadline and not self.client_shows_mock():
            time.sleep(0.4)
        # Cache Stop after the shade layout is stable.
        adb_ok("shell", "cmd", "statusbar", "expand-notifications")
        stop_xy = self.ui.bounds_center(self.wait_for_stop_action())
        adb_ok("shell", "cmd", "statusbar", "collapse")
        time.sleep(0.4)
        adb_ok("shell", "input", "keyevent", "KEYCODE_HOME")
        time.sleep(0.5)
        self.ui.launch(night_mode="no")
        self.ui.tap(tag="pinmover_stop")
        self.wait_idle()
        self.wait_map()
        apply_demo_mode()
        self.ui.launch(night_mode="no")
        self.wait_idle()
        start = self.ui.wait_for(tag="pinmover_start", timeout=10)
        start_xy = self.ui.bounds_center(start)
        return start_xy, stop_xy

    def start_recording(self) -> None:
        adb("shell", "rm", "-f", self.raw_video, check=False)
        self.record_proc = subprocess.Popen(
            [
                "adb",
                "shell",
                "screenrecord",
                "--bit-rate",
                "8000000",
                "--time-limit",
                "90",
                self.raw_video,
            ]
        )
        time.sleep(1.2)
        self.record_started = time.time()
        self.log("recording started")

    def stop_recording(self) -> None:
        adb("shell", "killall", "-SIGINT", "screenrecord", check=False)
        if self.record_proc is not None:
            try:
                self.record_proc.wait(timeout=15)
            except subprocess.TimeoutExpired:
                self.record_proc.kill()
        time.sleep(1.0)
        self.log("recording stopped")

    def tap_xy(self, x: int, y: int) -> None:
        # A short press keeps the show_touches indicator on screen long enough
        # for the emulator screenrecord frame rate to capture it.
        adb_ok("shell", "input", "swipe", str(x), str(y), str(x), str(y), "450")

    def run_sequence(self, start_xy: tuple[int, int], stop_xy: tuple[int, int]) -> None:
        apply_demo_mode()
        self.start_recording()
        self.log("step 1: idle Map with selected pin")
        time.sleep(PAUSE + 0.5)

        self.log("step 2: tap Start mock location")
        self.tap_xy(*start_xy)
        time.sleep(PAUSE + 1.0)
        self.log("step 2: Mock location on chip visible")

        self.log("step 3: Home, then PinMover Client")
        adb_ok("shell", "input", "keyevent", "KEYCODE_HOME")
        time.sleep(PAUSE)
        self.open_client()
        time.sleep(PAUSE + 0.8)
        self.log("step 3: background client visible")

        self.log("step 4: expand notification shade")
        adb_ok("shell", "cmd", "statusbar", "expand-notifications")
        time.sleep(NOTIFICATION_HOLD)
        self.log("step 4: notification with Stop visible")

        self.log("step 5: tap Stop in the notification")
        self.tap_xy(*stop_xy)
        time.sleep(PAUSE)
        self.log("step 5: notification dismissed after Stop")

        self.log("step 6: return to PinMover idle")
        adb_ok("shell", "cmd", "statusbar", "collapse")
        time.sleep(0.3)
        self.ui.launch(night_mode="no")
        time.sleep(PAUSE + 2.0)
        self.log("step 6: idle sheet visible again")
        self.stop_recording()

        # Verify after the camera is off so dumps do not stretch the video.
        self.wait_idle(timeout=12)
        if self.find_stop_action() is not None:
            raise RuntimeError("notification Stop was still present after the demo")

    def write_log(self) -> None:
        self.out_dir.mkdir(parents=True, exist_ok=True)
        (self.out_dir / "fgs-demo-steps.txt").write_text("\n".join(self.steps) + "\n", encoding="utf-8")


def main() -> None:
    driver_path, out_dir, package, client, raw_video = sys.argv[1:6]
    ui = load_driver(driver_path)
    recorder = DemoRecorder(ui, out_dir, package, client, raw_video)
    start_xy, stop_xy = recorder.prepare()
    recorder.run_sequence(start_xy, stop_xy)
    recorder.write_log()


if __name__ == "__main__":
    main()
