#!/usr/bin/env bash
set -euo pipefail
./gradlew --no-daemon :app:assembleQa
adb install -r -t app/build/outputs/apk/qa/app-qa.apk
bash .github/scripts/capture-play-listing.sh
