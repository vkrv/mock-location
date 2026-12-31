# Agent notes for PinMover

The GitHub repository is `mock-location`. The app name is PinMover. applicationId and namespace are `io.github.vkrv.pinmover`.

## Product rules

- Implement only the step requested for the current pull request. The approved sequence is in `docs/PLAN.md`.
- Kotlin, Jetpack Compose, Material 3.
- Use only official mock location mechanisms: Developer options mock location app, `LocationManager` test providers, and `FusedLocationProviderClient` mock mode.
- Do not add root, mock-flag hiding, detection evasion, hooks into other apps, Play Integrity or anti-cheat bypass, or game-cheat positioning.
- Position the product as a location testing and privacy tool.
- No ads, analytics, or tracking.
- Keep `targetSdk` 36 unless Play requirements change. `compileSdk` is 37.2 because current AndroidX libraries require it.
- Keep permissions minimal. Do not add a permission before the step that needs it.
- Record new product or tooling decisions in `docs/PLAN.md`.

## Commands

```bash
# SDK (Linux x86_64 Cloud Agent or a fresh Linux x86_64 machine)
bash .cursor/install-android-sdk.sh

# Lint, JVM unit tests, debug APK
./gradlew lintDebug testDebugUnitTest assembleDebug

# Instrumented tests (emulator or device required)
./gradlew connectedDebugAndroidTest
```

`local.properties` is machine-specific and gitignored. Gradle also honors `ANDROID_HOME`.

## CI

GitHub Actions runs on every pull request and on pushes to `main`:

1. `lintDebug`, `testDebugUnitTest`, `assembleDebug`
2. Instrumented tests on Google APIs emulators, API 29 and API 36

Artifacts: debug APK, unit/lint reports, instrumented reports, emulator screenshots.

## Testing notes

- Domain logic lives under `io.github.vkrv.pinmover.domain` and should stay free of Android framework types when practical.
- First-screen UI tests use Compose test tags in `PinMoverTestTags`.
- Later fused-location tests need Google APIs emulator images, which CI already uses.
