# PinMover plan

PinMover is an ad-free native Android mock location app for location testing and privacy. The GitHub repository stays `mock-location`. Work lands as one pull request per step.

Design and reliability specs: [DESIGN.md](DESIGN.md), [RELIABILITY.md](RELIABILITY.md). Those documents are the acceptance reference for UI and for foreground/background mocking. This plan stays the step sequence.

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
| CI emulators | API 29 and API 36, Google APIs x86_64 | One older and one current-enough Android version. API 36 matches targetSdk and has a stable Google APIs image. API 37.2 emulator boot on GitHub-hosted runners is not proven here, so CI does not use it yet. API 37 images exist under minor-version names; add a CI job only after a runner boots one. |
| Step 1 permissions | None | The first screen only validates coordinates. Location permissions wait for the engine step. |
| Design system | Material 3 Expressive, brand teal/sand/copper fallback, dynamic color on API 31+ | [DESIGN.md](DESIGN.md). The step 1 palette stays the brand fallback. |
| Navigation | Map home plus Places, Routes, and Settings | Guided setup is a gate, not a tab. |
| Map provider | MapLibre Native with OpenFreeMap styles, no API key | Commercial use allowed, attribution required, no billing account. Google Maps SDK needs a key and a billing account. OSM public raster tiles are a poor default for a published app. |
| Place search | Photon typeahead, plus local coordinate parsing | Nominatim public API forbids autocomplete. Photon needs no key and allows fair use. |
| Reliability model | Location foreground service, 1 Hz feed, persisted session, cleanup on every exit | [RELIABILITY.md](RELIABILITY.md). Fits the step 2 engine in PR #2. |
| Wake lock | Add `WAKE_LOCK` in step 8; hold a partial lock only while a session runs | Step 2 omitted it. Screen-off ticks need the CPU. |
| Battery exemption | No `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` in v1 | Play restricts the direct request. Settings opens the system battery list instead. |
| Reboot | Do not auto-start mocking | Location foreground services cannot be started casually from the background, and mocking is user-started. |
| Backup | Decide in step 8; default recommendation is `allowBackup=false` once places exist | Favorites and routes are local. Backup would copy them off device unless excluded. |
| Maven repositories | Google Maven, Google's Maven Central mirror, then Maven Central | The Google mirror avoids Maven Central 429s seen while bootstrapping this environment. |
| Cloud agent SDK | `.cursor/install-android-sdk.sh` | Linux x86_64 only. Later Linux agents get platform 37.2, build-tools 36.0.0, and platform-tools. macOS and Windows should use Android Studio. Nested virtualization is left unset until emulator work on Cloud Agents is requested. |

Step 2 engine decisions are recorded by the location-engine pull request when it lands: test providers, 1 Hz fixed coordinate, location foreground service, coarse location only, notification permission, and restore on Stop. Later steps must keep those choices unless a reliability test forces a documented change.

## Play listing notes (step 9)

Recorded now so the permanent store identity stays consistent:

- Play Store title: `PinMover: Fake GPS Location` (27 characters).
- Draft short description: `Mock location changer with routes, GPX, joystick and floating playback controls.`
- Keep `Free`, `No Ads`, and `Best` out of the title, per Play metadata policy.
- Mention that the app is ad-free in the full description.
- Position the listing as a location testing and privacy tool.
- Screenshots and the feature graphic follow [DESIGN.md](DESIGN.md) section 12.

## Design-QA gate

From step 3 onward, a pull request that changes UI does not merge until screenshots have been reviewed against [DESIGN.md](DESIGN.md).

Required on both CI emulator APIs, API 29 and API 36:

- Light theme
- Dark theme
- Font scale 200%

Capture Map idle, Map running when mocking exists, setup or blocked state when that PR touches setup, and every new screen in the PR. CI uploads the images. The PR links them. Clipped Start/Stop, hidden map attribution, or unreadable 200% font fails the gate.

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

Step 2 may land before the design and reliability specs. Step 8 closes the reliability gaps in [RELIABILITY.md](RELIABILITY.md). UI from step 2 is temporary until the map home replaces it.

### 3. Guided setup

Acceptance criteria:

- Checks Developer options, mock-location app selection, coarse location permission, device location, and notification permission.
- Deep links into the matching system settings screens.
- Clear blocked and ready states before mocking can start.
- Recovery when PinMover is not the selected mock app, including after a later revoke.
- Work-profile or secondary-user message when Developer options are unavailable.
- Setup UI follows [DESIGN.md](DESIGN.md) section 4.1, including the brand theme.

Verification:

- UI tests or instrumented checks for each setup state.
- Manual pass on an emulator: missing setting, granted setting, revoked later.
- Design-QA gate screenshots for the setup screens.

### 4. Map and search

Acceptance criteria:

- Map home from [DESIGN.md](DESIGN.md): pick a point, search a place, or enter coordinates.
- MapLibre with OpenFreeMap, visible attribution, and a coordinate fallback if tiles fail.
- Photon search with debounce, User-Agent, and coordinate-parser handoff.
- `INTERNET` added in this step only.
- Selected coordinate uses the step 1 parser/validator.
- Big Start/Stop and session status on the map sheet, wired to the step 2 engine.

Verification:

- Unit tests for search result mapping and coordinate handoff.
- UI test: manual coordinates still work if map tiles fail.
- License/attribution visible on the map and in Settings.
- Design-QA gate screenshots, including tile-failure fallback if the test can force it.

### 5. Saved places

Acceptance criteria:

- Favorites and history stored locally only.
- No account, sync, analytics, or network backup of places.
- Empty states and row actions from [DESIGN.md](DESIGN.md) section 4.5.
- Choosing a saved place selects the pin on Map. It does not start mocking until the user taps Start.

Verification:

- Unit tests for save, rename, delete, and history order.
- Instrumented test: process restart keeps local places.
- Design-QA gate screenshots for empty and populated lists.

### 6. Routes

Acceptance criteria:

- Waypoints, speed, loop, pause/resume.
- GPX import, including invalid-file errors.
- Route playback uses the same official mock providers as fixed location, with speed and bearing on each fix.
- Playback UI from [DESIGN.md](DESIGN.md) section 4.6.
- Stop still restores the real location.

Verification:

- Playback engine supports pause, resume, seek forward/back, rate multiplier (0.5x to 4x), and hold-to-scan, behind one `PlaybackController` (see [DESIGN.md](DESIGN.md) section 4.7.1); in-app playback sheet exposes these controls.
- Unit tests for interpolation, loop, pause, and GPX parsing (including invalid files). Also unit tests for seek clamping, loop wrap, rate changes, and pause holding the coordinate.
- Instrumented test: a short route updates the companion test app, then stop restores providers.
- Design-QA gate screenshots for the editor and playback sheet.

### 7. Quick controls (joystick, playback widget, tile)

Acceptance criteria:

- Floating joystick overlay from [DESIGN.md](DESIGN.md) section 4.7.
- Floating playback widget from [DESIGN.md](DESIGN.md) section 4.7.1: pause, resume, rewind, fast-forward, and speed over other apps, mirrored as notification actions.
- Quick Settings tile to start/stop or open the app, obeying foreground-service start rules in [RELIABILITY.md](RELIABILITY.md).
- Overlay permission requested only when the joystick is used.
- Notification Stop still works with the screen off.
- Dismissing the overlay leaves a consistent engine state.

Verification:

- Instrumented or UI Automator test for the tile.
- Manual overlay check: joystick moves the mock location; dismissing it leaves a consistent engine state.
- Instrumented test: with a route playing and PinMover in the background, triggering the widget's or notification's pause, rewind, and fast-forward changes what the companion client receives accordingly (paused coordinate holds, seek jumps along the polyline).
- Screenshots of the playback widget expanded and collapsed, light and dark.
- Design-QA gate screenshots for the tile is not required; screenshot the in-app joystick entry and the permission rationale.

### 8. Reliability and polish

Acceptance criteria:

- Implements [RELIABILITY.md](RELIABILITY.md): wake lock while running, persisted session, process-death resume or cleanup, revoke handling, reboot does not auto-start, notification-denied path, OEM Keep running guidance.
- Long screen-off runs stay alive within Play FGS rules.
- Recovery from process death and revoked permissions.
- Cleanup guarantee: Stop, crash recovery, and failed resume restore the real location.
- Finished UI, empty/error states, accessibility labels, dark mode, and 200% font scale from [DESIGN.md](DESIGN.md).
- `allowBackup` decided and recorded in this plan.
- No `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` unless the owner later approves a Play declaration.

Verification:

- CI reliability tests from [RELIABILITY.md](RELIABILITY.md) section 17.1 on API 29 and API 36, including screen off, Doze force-idle, standby bucket, process death, and permission revoke.
- 3-minute CI soak with the screen off.
- Design-QA gate on the finished main screens.
- Owner manual checklist in [RELIABILITY.md](RELIABILITY.md) section 17.2 on a real phone before production. Pixel is required; one aggressive OEM is strongly preferred.
- Lint and accessibility checks.

### 9. Release prep

Acceptance criteria:

- Signed AAB.
- Store listing using the title and short description recorded above.
- Screenshots, feature graphic, privacy policy, and Play declarations, including location foreground service, coarse location, and overlay if the joystick shipped.
- Full description states that PinMover is ad-free.
- Screenshots follow [DESIGN.md](DESIGN.md) section 12 and show the real UI.
- Privacy policy matches actual data handling: local places, map and search network requests, no ads or analytics.

Verification:

- `bundleRelease` produces a signed AAB.
- Listing draft reviewed against Play metadata policy.
- Privacy policy matches actual data handling.

### 10. Play Store

Acceptance criteria:

- Internal testing track published.
- Closed testing if Play requires it for the developer account.
- Production release after test feedback.
- Internal testers complete the owner reliability checklist on a real phone.

Verification:

- Play Console tracks show the uploaded AAB.
- Testers can install and complete setup + a fixed mock location.
- Production listing matches the approved title, descriptions, and declarations.

## Owner decisions still open

- Extra UI languages after English.
- Support email and privacy-policy URL.
- Whether a later release may add Google Maps behind a billing key. v1 uses MapLibre and OpenFreeMap.
- Whether to self-host map tiles or Photon if public fair use becomes unreliable.
- Play target audience and content rating. Do not target children.
- Direct battery-optimization exemption, only if reliability tests show the core session cannot survive Doze without it.
