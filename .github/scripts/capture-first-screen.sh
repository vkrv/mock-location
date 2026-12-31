#!/usr/bin/env bash
# Reinstall after connectedDebugAndroidTest (which uninstalls the app), launch
# MainActivity, and capture a screenshot. Fail if the activity or file is missing.
set -euo pipefail

API_LEVEL="${1:?API level is required}"
SCREENSHOT="screenshot-api-${API_LEVEL}.png"
PACKAGE="io.github.vkrv.pinmover"
ACTIVITY="${PACKAGE}/.MainActivity"

./gradlew --no-daemon installDebug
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

# Give Compose a moment to draw the first frame.
sleep 2
adb exec-out screencap -p > "$SCREENSHOT"

if [ ! -s "$SCREENSHOT" ]; then
  echo "Screenshot $SCREENSHOT is missing or empty" >&2
  exit 1
fi

echo "Wrote $SCREENSHOT"
