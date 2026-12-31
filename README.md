# PinMover

Ad-free Android mock location app for location testing and privacy.

The GitHub repository is `mock-location`. The installed app name is **PinMover**. The Play application id is `io.github.vkrv.pinmover`.

PinMover uses only Android's official mock location mechanisms: Developer options > Select mock location app, `LocationManager` test providers, and fused location mock mode. It does not use root, hide the mock flag, hook other apps, or bypass Play Integrity or anti-cheat.

## Current status

Step 1 of [docs/PLAN.md](docs/PLAN.md) is the foundation: Compose UI, coordinate validation, unit tests, instrumented UI tests, and CI.

## Requirements

- JDK 21
- Android SDK with platform 37.2, build-tools 36.0.0, and platform-tools

On a Linux x86_64 Cloud Agent, SDK setup is in [`.cursor/install-android-sdk.sh`](.cursor/install-android-sdk.sh). That script is Linux x86_64 only; on macOS or Windows install the SDK with Android Studio.

## Build and test

```bash
./gradlew lintDebug testDebugUnitTest assembleDebug
```

Instrumented tests need a connected emulator or device with Google APIs:

```bash
./gradlew connectedDebugAndroidTest
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`.

## Project layout

- `app/` — PinMover Android application
- `docs/PLAN.md` — approved steps, acceptance criteria, and decisions
- `AGENTS.md` — rules and commands for later agents
- `.github/workflows/ci.yml` — lint, unit tests, assemble, emulator tests

## License

All rights reserved unless a license file is added later.
