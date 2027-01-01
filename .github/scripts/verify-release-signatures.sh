#!/usr/bin/env bash
# Verify signed AAB/APK certificates and print the SHA-256 fingerprint.
set -euo pipefail

APK="${1:?release APK path is required}"
AAB="${2:?release AAB path is required}"
EXPECTED="37:7C:71:AF:06:AD:3B:46:07:25:08:9E:86:8B:4F:AB:54:6B:6E:7D:D7:12:1C:4A:9F:58:C0:61:3C:95:90:B8"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
APKSIGNER="$(ls -1 "$SDK"/build-tools/*/apksigner 2>/dev/null | tail -n 1 || true)"
if [ -z "$APKSIGNER" ]; then
  APKSIGNER="$(command -v apksigner || true)"
fi
if [ -z "$APKSIGNER" ]; then
  echo "apksigner not found" >&2
  exit 1
fi

echo "Verifying APK signature"
"$APKSIGNER" verify --verbose --print-certs "$APK"
APK_FP="$("$APKSIGNER" verify --print-certs "$APK" | awk -F': ' '/SHA-256 digest/ {print toupper($2); exit}')"
APK_FP_COLONS="$(echo "$APK_FP" | sed 's/../&:/g;s/:$//')"
echo "APK SHA-256: $APK_FP_COLONS"

echo "Verifying AAB signature with jarsigner"
jarsigner -verify -verbose -certs "$AAB" >/tmp/pinmover-aab-jarsigner.txt
if ! grep -q "jar verified" /tmp/pinmover-aab-jarsigner.txt; then
  echo "AAB jarsigner verification failed" >&2
  cat /tmp/pinmover-aab-jarsigner.txt >&2
  exit 1
fi

# Extract the AAB signing cert fingerprint via keytool on the first RSA/EC block.
AAB_FP="$(keytool -printcert -jarfile "$AAB" | awk -F': ' '/SHA256:/ {print toupper($2); exit}')"
echo "AAB SHA-256: $AAB_FP"

normalize() {
  echo "$1" | tr -d '[:space:]' | tr '[:lower:]' '[:upper:]'
}

if [ "$(normalize "$APK_FP_COLONS")" != "$(normalize "$EXPECTED")" ]; then
  echo "APK fingerprint $APK_FP_COLONS does not match expected $EXPECTED" >&2
  exit 1
fi
if [ "$(normalize "$AAB_FP")" != "$(normalize "$EXPECTED")" ]; then
  echo "AAB fingerprint $AAB_FP does not match expected $EXPECTED" >&2
  exit 1
fi

echo "Certificate fingerprint matches $EXPECTED"
ls -l "$APK" "$AAB"
