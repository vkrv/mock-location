#!/usr/bin/env bash
# Decode the Play upload keystore from GitHub Actions secrets.
# Never prints secret values.
set -euo pipefail

if [ -z "${PINMOVER_UPLOAD_KEYSTORE_B64:-}" ] ||
   [ -z "${PINMOVER_UPLOAD_STORE_PASSWORD:-}" ] ||
   [ -z "${PINMOVER_UPLOAD_KEY_PASSWORD:-}" ] ||
   [ -z "${PINMOVER_UPLOAD_KEY_ALIAS:-}" ]; then
  echo "Upload signing secrets are missing. Set PINMOVER_UPLOAD_KEYSTORE_B64, PINMOVER_UPLOAD_STORE_PASSWORD, PINMOVER_UPLOAD_KEY_PASSWORD, and PINMOVER_UPLOAD_KEY_ALIAS." >&2
  exit 1
fi

mkdir -p app/build/signing
python3 - <<'PY'
import base64, os, pathlib
raw = os.environ["PINMOVER_UPLOAD_KEYSTORE_B64"].strip().replace("\n", "").replace("\r", "")
path = pathlib.Path("app/build/signing/upload.p12")
path.write_bytes(base64.b64decode(raw))
print(f"Wrote upload keystore ({path.stat().st_size} bytes)")
PY
