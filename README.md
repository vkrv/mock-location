# PinMover

Ad-free Android mock location app for location testing and privacy.

The GitHub repository is `mock-location`. The installed app name is **PinMover**. The Play application id is `io.github.vkrv.pinmover`.

PinMover uses only Android's official mock location mechanisms: Developer options > Select mock location app, `LocationManager` test providers, and fused location mock mode. It does not use root, hide the mock flag, hook other apps, or bypass Play Integrity or anti-cheat.

## Current status

Step 3 of [docs/PLAN.md](docs/PLAN.md) adds guided setup and the PinMover visual system. The app checks Developer options, mock-location app selection, coarse location, device location, and notifications, then opens the matching Settings screen. The step 2 engine still starts a fixed mock after setup is ready.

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
adb shell appops set io.github.vkrv.pinmover android:mock_location allow
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:installDebug :locationclient:installDebug :locationclient:connectedDebugAndroidTest
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`. The separate client APK is `locationclient/build/outputs/apk/debug/locationclient-debug.apk`.

CI uploads design-QA screenshots as `design-qa-api-29` and `design-qa-api-36`.

## Project layout

- `app/` — PinMover Android application
- `locationclient/` — separate test client that reads GPS and fused location
- `docs/PLAN.md` — approved steps, acceptance criteria, and decisions
- `docs/DESIGN.md` — UI and design-QA spec
- `docs/RELIABILITY.md` — foreground, background, and restore spec
- `AGENTS.md` — rules and commands for later agents
- `.github/workflows/ci.yml` — lint, unit tests, assemble, emulator tests

## License

All rights reserved unless a license file is added later.
