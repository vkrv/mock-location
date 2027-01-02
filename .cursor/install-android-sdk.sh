#!/usr/bin/env bash
# Idempotent Android SDK setup for Linux x86_64 Cloud Agents and Linux machines.
# This script downloads the Linux command-line tools and is not supported on
# macOS or Windows. Those hosts should install the SDK with Android Studio.
set -euo pipefail

if [ "$(uname -s)" != "Linux" ]; then
  echo "install-android-sdk.sh supports Linux only. Install the Android SDK with Android Studio on this OS." >&2
  exit 1
fi

if [ "$(uname -m)" != "x86_64" ]; then
  echo "install-android-sdk.sh supports Linux x86_64 only." >&2
  exit 1
fi

ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
CMDLINE_TOOLS_VERSION="17093898"
CMDLINE_TOOLS_ZIP="commandlinetools-linux-${CMDLINE_TOOLS_VERSION}_latest.zip"
CMDLINE_TOOLS_URL="https://dl.google.com/android/repository/${CMDLINE_TOOLS_ZIP}"

mkdir -p "$ANDROID_HOME/cmdline-tools"

if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
  tmpdir="$(mktemp -d)"
  curl -fsSL -o "$tmpdir/$CMDLINE_TOOLS_ZIP" "$CMDLINE_TOOLS_URL"
  unzip -q "$tmpdir/$CMDLINE_TOOLS_ZIP" -d "$tmpdir"
  rm -rf "$ANDROID_HOME/cmdline-tools/latest"
  mv "$tmpdir/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
  rm -rf "$tmpdir"
fi

SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
yes | "$SDKMANAGER" --sdk_root="$ANDROID_HOME" --licenses >/dev/null || true
"$SDKMANAGER" --sdk_root="$ANDROID_HOME" \
  "platform-tools" \
  "platforms;android-37.2" \
  "build-tools;36.0.0" \
  "ndk;28.2.13676358"

# Make the SDK visible to later login shells without relying on ~/.bashrc.
if command -v sudo >/dev/null 2>&1; then
  sudo tee /etc/profile.d/pinmover-android.sh >/dev/null <<EOF
export ANDROID_HOME="$ANDROID_HOME"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="\$ANDROID_HOME/cmdline-tools/latest/bin:\$ANDROID_HOME/platform-tools:\$PATH"
EOF
  sudo ln -sfn "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" /usr/local/bin/sdkmanager
  sudo ln -sfn "$ANDROID_HOME/platform-tools/adb" /usr/local/bin/adb
fi

# Gradle reads sdk.dir from local.properties when ANDROID_HOME is unset.
if [ -d "$(pwd)" ] && [ -f settings.gradle.kts ]; then
  printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
fi

echo "Android SDK ready at $ANDROID_HOME (Linux x86_64)"
