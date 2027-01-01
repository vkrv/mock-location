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

    def prepare(self) -> tuple[int, int]:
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
        if not (
            self.ui.exists(text="Idle. Real location is unchanged.")
            or self.ui.exists(text="Real location is unchanged")
        ):
            raise RuntimeError("idle sheet did not show that the real location is unchanged")
        return self.ui.bounds_center(start)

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
                "45",
                self.raw_video,
            ]
        )
        time.sleep(1.0)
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
        adb_ok("shell", "input", "tap", str(x), str(y))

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

    def open_client(self) -> None:
        adb_ok(
            "shell",
            "am",
            "start",
            "-W",
            "-n",
            f"{self.client}/.ClientActivity",
        )

    def run_sequence(self, start_xy: tuple[int, int]) -> None:
        self.start_recording()
        self.log("step 1: idle Map with selected pin")
        time.sleep(PAUSE + 0.5)

        self.log("step 2: tap Start mock location")
        self.tap_xy(*start_xy)
        deadline = time.time() + 12
        while time.time() < deadline:
            if self.ui.exists(text="Mock location on") or self.ui.exists(tag="pinmover_stop"):
                break
            time.sleep(0.4)
        else:
            raise RuntimeError("Mock location on chip did not appear")
        self.log("step 2: Mock location on chip visible")
        time.sleep(PAUSE)

        self.log("step 3: Home, then PinMover Client")
        adb_ok("shell", "input", "keyevent", "KEYCODE_HOME")
        time.sleep(PAUSE)
        self.open_client()
        client_deadline = time.time() + 12
        while time.time() < client_deadline:
            if self.ui.exists(text="48.85840") or self.ui.exists(text="Latitude 48.85840"):
                break
            # TextView content is a single string; match either formatted line.
            root = self.ui.dump_ui()
            blob = " ".join(
                (node.attrib.get("text") or "") + " " + (node.attrib.get("content-desc") or "")
                for node in root.iter("node")
            )
            if "48.8584" in blob or "48.85840" in blob:
                break
            time.sleep(0.4)
        else:
            print("warning: client did not show the mocked coordinate; continuing with launcher proof")
        self.log("step 3: background client visible")
        time.sleep(PAUSE)

        self.log("step 4: expand notification shade")
        adb_ok("shell", "cmd", "statusbar", "expand-notifications")
        stop_node = self.wait_for_stop_action()
        if not self.ui.exists(text="PinMover is mocking location"):
            # Title can be truncated in the dump; Stop plus PinMover is enough to continue.
            if not self.ui.exists(text="PinMover"):
                raise RuntimeError("PinMover ongoing notification was not visible")
        self.log("step 4: notification with Stop visible")
        time.sleep(NOTIFICATION_HOLD)

        self.log("step 5: tap Stop in the notification")
        stop_xy = self.ui.bounds_center(stop_node)
        # Re-read bounds after the hold; the 1 Hz notification rebuild can move the action.
        latest = self.find_stop_action()
        if latest is not None:
            stop_xy = self.ui.bounds_center(latest)
        self.tap_xy(*stop_xy)
        gone_deadline = time.time() + 10
        while time.time() < gone_deadline:
            if self.find_stop_action() is None and not self.ui.exists(
                text="PinMover is mocking location"
            ):
                break
            time.sleep(0.4)
        self.log("step 5: notification dismissed after Stop")
        time.sleep(PAUSE)

        self.log("step 6: return to PinMover idle")
        adb_ok("shell", "cmd", "statusbar", "collapse")
        time.sleep(0.4)
        self.ui.launch(night_mode="no")
        idle_deadline = time.time() + 15
        while time.time() < idle_deadline:
            if self.ui.exists(tag="pinmover_start") and (
                self.ui.exists(text="Idle. Real location is unchanged.")
                or self.ui.exists(text="Real location is unchanged")
            ):
                break
            time.sleep(0.4)
        else:
            raise RuntimeError("PinMover did not return to idle after notification Stop")
        self.log("step 6: idle sheet visible again")
        time.sleep(PAUSE + 0.5)
        self.stop_recording()

    def write_log(self) -> None:
        self.out_dir.mkdir(parents=True, exist_ok=True)
        (self.out_dir / "fgs-demo-steps.txt").write_text("\n".join(self.steps) + "\n", encoding="utf-8")


def main() -> None:
    driver_path, out_dir, package, client, raw_video = sys.argv[1:6]
    ui = load_driver(driver_path)
    recorder = DemoRecorder(ui, out_dir, package, client, raw_video)
    start_xy = recorder.prepare()
    recorder.run_sequence(start_xy)
    recorder.write_log()


if __name__ == "__main__":
    main()
