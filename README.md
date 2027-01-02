# PinMover

Ad-free Android mock location app for location testing and privacy.

The GitHub repository is `mock-location`. The installed app name is **PinMover**. The Play application id is `com.rzr2.pinmover`.

PinMover uses only Android's official mock location mechanisms: Developer options > Select mock location app, `LocationManager` test providers, and fused location mock mode. It does not use root, hide the mock flag, hook other apps, or bypass Play Integrity or anti-cheat.

## Current status

PinMover 1.0.1 (`versionCode` 101) tightens R8 shrinking, removes MapLibre's merged fine-location permission, and moves session restore off the main thread. The owner phone checklist is [docs/MANUAL_TEST.md](docs/MANUAL_TEST.md). Play Console fill-in notes are [docs/PLAY_CONSOLE.md](docs/PLAY_CONSOLE.md).

## Requirements

- JDK 21
- Android SDK with platform 37.2, build-tools 36.0.0, and platform-tools

On a Linux x86_64 Cloud Agent, SDK setup is in [`.cursor/install-android-sdk.sh`](.cursor/install-android-sdk.sh). That script is Linux x86_64 only; on macOS or Windows install the SDK with Android Studio.

## Build and test

```bash
./gradlew lintDebug testDebugUnitTest assembleDebug
```

Instrumented tests need a connected emulator or device with Google APIs. Install PinMover, select it as the mock location app, then run the UI tests and the separate client tests:

```bash
adb shell appops set com.rzr2.pinmover android:mock_location allow
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:installDebug :locationclient:installDebug :locationclient:connectedDebugAndroidTest
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`. The separate client APK is `locationclient/build/outputs/apk/debug/locationclient-debug.apk`.

Release builds use R8. Without upload-key environment variables, `assembleRelease` and `bundleRelease` fall back to the debug keystore so local and pull-request builds still produce artifacts:

```bash
./gradlew lintRelease assembleRelease bundleRelease
```

The signed Play AAB and universal APK come from `.github/workflows/release.yml`.

CI uploads design-QA screenshots as `design-qa-api-26`, `design-qa-api-29`, `design-qa-api-36`, and `design-qa-api-37`, plus a compact-width set `design-qa-compact-api-36` and API 36 landscape, small, tablet, and RTL sets. A nightly workflow runs the 30-minute screen-off soak on API 36. The 1.0.2 testing plan is [docs/TEST_PLAN.md](docs/TEST_PLAN.md). The P0 baseline is [docs/TEST_BASELINE.md](docs/TEST_BASELINE.md).

## Project layout

- `app/` — PinMover Android application
- `locationclient/` — separate test client that reads GPS and fused location
- `docs/PLAN.md` — approved steps, acceptance criteria, and decisions
- `docs/TEST_PLAN.md` — 1.0.2 testing and polish plan
- `docs/TEST_BASELINE.md` — P0 baseline findings
- `docs/DESIGN.md` — UI and design-QA spec
- `docs/RELIABILITY.md` — foreground, background, and restore spec
- `docs/MANUAL_TEST.md` — owner real-phone checklist
- `docs/PLAY_CONSOLE.md` — Play Console declarations and listing notes
- `docs/privacy/index.html` — privacy policy
- `site/` — website at https://pinmover.rzr2.com; see [docs/SITE.md](docs/SITE.md)
- `AGENTS.md` — rules and commands for later agents
- `.github/workflows/ci.yml` — lint, unit tests, assemble, emulator tests
- `.github/workflows/release.yml` — signed AAB and universal APK

## License

All rights reserved unless a license file is added later.
