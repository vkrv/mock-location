#!/usr/bin/env bash
# Fail CI when a design-QA directory is missing a file listed in the manifest.
set -euo pipefail

DIR="${1:?screenshot directory is required}"
MANIFEST="${2:?manifest path is required}"

if [ ! -d "$DIR" ]; then
  echo "Screenshot directory not found: $DIR" >&2
  exit 1
fi
if [ ! -f "$MANIFEST" ]; then
  echo "Screenshot manifest not found: $MANIFEST" >&2
  exit 1
fi

missing=0
while IFS= read -r name || [ -n "$name" ]; do
  case "$name" in
    ""|\#*) continue ;;
  esac
  if [ ! -f "$DIR/$name" ]; then
    echo "Missing screenshot: $DIR/$name" >&2
    missing=1
  fi
done < "$MANIFEST"

if [ "$missing" -ne 0 ]; then
  echo "Screenshot manifest check failed for $DIR" >&2
  exit 1
fi

echo "Screenshot manifest check passed for $DIR"
