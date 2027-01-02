# Agent notes for PinMover

The GitHub repository is `mock-location`. The app name is PinMover. applicationId and namespace are `com.rzr2.pinmover`.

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

# Release shrinking (debug-signed when upload secrets are absent)
./gradlew lintRelease assembleRelease bundleRelease assembleQa

# Instrumented tests (emulator or device required)
adb shell appops set com.rzr2.pinmover android:mock_location allow
adb shell appops set com.rzr2.pinmover SYSTEM_ALERT_WINDOW allow
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:installDebug :setupcheck:installDebug :setupcheck:connectedDebugAndroidTest
./gradlew :app:installDebug :locationclient:installDebug :locationclient:connectedDebugAndroidTest
```

`local.properties` is machine-specific and gitignored. Gradle also honors `ANDROID_HOME`.

## CI

GitHub Actions runs on every pull request and on pushes to `main`:

1. `lintDebug`, `lintRelease`, `testDebugUnitTest`, `assembleDebug`, `assembleRelease`, `bundleRelease`
2. Instrumented tests on Google APIs emulators, API 26, API 29, and API 36, including the separate `:locationclient` mock-location proof and the step 8 reliability checks
3. Instrumented tests on the API 37.0 Google APIs emulator
4. Minified `qa` proofs on API 36 for launch/setup, mock client, route playback, and overlay/notification controls
5. Play listing screenshots and the location foreground-service demo video on API 36
6. API 36 design-QA variants for landscape, small width, tablet, and RTL
7. Nightly 30-minute screen-off soak on API 36 (`.github/workflows/nightly-soak.yml`)
8. Signed release workflow (`.github/workflows/release.yml`) on tags and `workflow_dispatch`

Artifacts: debug APK, location-client APK, unit/lint reports, instrumented reports, emulator screenshots of the running map session, and design-QA captures of setup, map, search, coordinates, Places, Routes, playback, overlays, Settings, Keep running, licenses, and tile-failure fallback in light, dark, and font scale 2.0, plus a compact-width API 36 set and API 36 landscape, small, tablet, and RTL sets.

## Testing notes

- Domain logic lives under `com.rzr2.pinmover.domain` and `com.rzr2.pinmover.engine` and should stay free of Android framework types when practical.
- JVM Compose screen tests live under `app/src/test/java/com/rzr2/pinmover/ui/compose` and run with Robolectric. MapLibre native libraries are unavailable there, so Map home uses the tile-failure fallback.
- First-screen UI tests use Compose test tags in `PinMoverTestTags`. Setup checks live in `SetupChecksTest` and change appops, permissions, and location with UiAutomation shell commands.
- Separate-client mock tests live in `:locationclient` and need PinMover installed plus `adb shell appops set com.rzr2.pinmover android:mock_location allow`.
- Permission-revoke setup checks live in `:setupcheck`, a separate UID, because `pm revoke` kills PinMover's process.
- Fused-location tests need Google APIs emulator images, which CI already uses. Skip fused assertions only with an explicit log if Play services is unavailable.
