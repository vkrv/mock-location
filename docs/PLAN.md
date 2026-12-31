# PinMover plan

PinMover is an ad-free native Android mock location app for location testing and privacy. The GitHub repository stays `mock-location`. Work lands as one pull request per step.

## Product constraints

- Kotlin, Jetpack Compose, Material 3.
- Official mock location mechanisms only: Developer options > Select mock location app, `LocationManager` test providers, and `FusedLocationProviderClient` mock mode.
- No root, no hiding the mock flag, no evading detection, no hooking other apps, no Play Integrity or anti-cheat bypass, no game-cheat positioning.
- No ads, analytics, or tracking.
- `targetSdk` 36 (Google Play minimum since 31 August 2026).
- Minimal permissions.
- Permanent Play identity: applicationId `io.github.vkrv.pinmover`.

## Decisions

| Topic | Decision | Why |
| --- | --- | --- |
| App name | PinMover | Chosen launcher label and in-app name. |
| applicationId / namespace | `io.github.vkrv.pinmover` | Unique under `io.github.vkrv`; permanent on Play. |
| Gradle project name | PinMover | Matches the product name. |
| minSdk | 26 | Adaptive icons, notification channels for the later foreground service, and a still-wide device base. |
| compileSdk / targetSdk | compileSdk 37.2, targetSdk 36 | Play requires targetSdk 36. Current Compose and AndroidX libraries require compiling against API 37.1 or later, so compileSdk is 37.2. |
| JDK | 21 | Current LTS available on GitHub-hosted runners and this environment. Bytecode target remains 17. |
| Toolchain | AGP 9.5.3, Kotlin 2.5.0, Gradle 9.9.4, Compose BOM 2026.12.00 | Current stable releases as of December 2026. AGP 9 built-in Kotlin is used; the Compose compiler plugin pins Kotlin 2.5.0. |
| CI emulators | API 29 and API 36, Google APIs x86_64 | One older and one current-enough Android version. API 36 matches targetSdk and has a stable Google APIs image. API 37.2 emulator boot on GitHub-hosted runners is not proven here, so CI does not use it yet. |
| Step 1 permissions | None | The first screen only validates coordinates. Location permissions wait for the engine step. |
| Maven repositories | Google Maven, Google's Maven Central mirror, then Maven Central | The Google mirror avoids Maven Central 429s seen while bootstrapping this environment. |
| Cloud agent SDK | `.cursor/install-android-sdk.sh` | Linux x86_64 only. Later Linux agents get platform 37.2, build-tools 36.0.0, and platform-tools. macOS and Windows should use Android Studio. Nested virtualization is left unset until emulator work on Cloud Agents is requested. |

## Play listing notes (step 9)

Recorded now so the permanent store identity stays consistent:

- Play Store title: `PinMover: Fake GPS Location` (27 characters).
- Draft short description: `Mock location changer with routes, GPX import and a floating joystick.`
- Keep `Free`, `No Ads`, and `Best` out of the title, per Play metadata policy.
- Mention that the app is ad-free in the full description.
- Position the listing as a location testing and privacy tool.

## Steps

### 1. Foundation and CI

Acceptance criteria:

- Gradle project with wrapper and version catalog.
- Application id `io.github.vkrv.pinmover`, launcher label PinMover.
- Material 3 first screen with theme.
- Coordinate parsing/validation with unit tests.
- Instrumented UI test that launches the app and checks the first screen.
- GitHub Actions on every PR and push to `main`: lint, unit tests, assemble, instrumented tests on API 29 and API 36 Google APIs emulators.
- CI uploads the debug APK, test reports, and an emulator screenshot.
- README, this plan, AGENTS.md, PR template, and Cloud Agent SDK setup.

Verification:

- `./gradlew lintDebug testDebugUnitTest assembleDebug`
- CI green on the pull request, including both emulator jobs.
- Review uploaded debug APK, reports, and screenshot artifacts.

### 2. Location engine

Acceptance criteria:

- Fixed location fed to Android `LocationManager` test providers and fused location mock mode.
- Foreground service while mocking is active.
- Clean restore of previous provider state on stop.
- A separate test app receives the mocked location.
- Minimal permissions and a Play-policy-appropriate foreground service type.

Verification:

- Unit tests for engine state transitions.
- Instrumented or companion-app test that the mock location is observed, then restored after stop.
- Manifest review: only the permissions and FGS type the engine needs.

### 3. Guided setup

Acceptance criteria:

- Checks Developer options mock-location app selection and required permissions.
- Deep links into the relevant system settings screens.
- Clear blocked/ready state before mocking can start.

Verification:

- UI tests or instrumented checks for each setup state.
- Manual pass on an emulator: missing setting, granted setting, revoked later.

### 4. Map and search

Acceptance criteria:

- Pick a point on a map, search for a place, or enter coordinates manually.
- Map and search providers whose terms allow a published app.
- Selected coordinate uses the step 1 parser/validator.

Verification:

- Unit tests for search result mapping and coordinate handoff.
- UI test: manual coordinates still work if map tiles fail.
- License/attribution visible where the provider requires it.

### 5. Saved places

Acceptance criteria:

- Favorites and history stored locally only.
- No account, sync, analytics, or network backup of places.

Verification:

- Unit tests for save, rename, delete, and history order.
- Instrumented test: process restart keeps local places.

### 6. Routes

Acceptance criteria:

- Waypoints, speed, loop, pause/resume.
- GPX import.
- Route playback uses the same official mock providers as fixed location.

Verification:

- Unit tests for interpolation, loop, pause, and GPX parsing (including invalid files).
- Instrumented test: a short route updates the companion test app, then stop restores providers.

### 7. Quick controls

Acceptance criteria:

- Floating joystick overlay.
- Quick Settings tile to start/stop or open the app.
- Overlay permission requested only when the joystick is used.

Verification:

- Instrumented or UI Automator test for the tile.
- Manual overlay check: joystick moves the mock location; dismissing it leaves a consistent engine state.

### 8. Reliability and polish

Acceptance criteria:

- Long screen-off runs stay alive within Play FGS rules.
- Recovery from process death and revoked permissions.
- Finished UI, empty/error states, and accessibility labels.

Verification:

- Instrumented tests for process death restore and permission revocation.
- Manual screen-off run on an emulator or device.
- Lint and accessibility checks.

### 9. Release prep

Acceptance criteria:

- Signed AAB.
- Store listing using the title and short description recorded above.
- Screenshots, privacy policy, and Play declarations (including mock location / sensitive permissions as required).
- Full description states that PinMover is ad-free.

Verification:

- `bundleRelease` produces a signed AAB.
- Listing draft reviewed against Play metadata policy.
- Privacy policy matches actual data handling (local only, no ads/analytics).

### 10. Play Store

Acceptance criteria:

- Internal testing track published.
- Closed testing if Play requires it for the developer account.
- Production release after test feedback.

Verification:

- Play Console tracks show the uploaded AAB.
- Testers can install and complete setup + a fixed mock location.
- Production listing matches the approved title, descriptions, and declarations.
