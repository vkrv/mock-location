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
- Permanent Play identity: applicationId `com.rzr2.pinmover`.

## Decisions

| Topic | Decision | Why |
| --- | --- | --- |
| App name | PinMover | Chosen launcher label and in-app name. |
| applicationId / namespace | `com.rzr2.pinmover` | Owner domain `rzr2.com`. The app is not published yet, so the Play identity can still change. Permanent on Play after the first upload. |
| Gradle project name | PinMover | Matches the product name. |
| minSdk | 26 | Adaptive icons, notification channels for the later foreground service, and a still-wide device base. |
| compileSdk / targetSdk | compileSdk 37.2, targetSdk 36 | Play requires targetSdk 36. Current Compose and AndroidX libraries require compiling against API 37.1 or later, so compileSdk is 37.2. |
| JDK | 21 | Current LTS available on GitHub-hosted runners and this environment. Bytecode target remains 17. |
| Toolchain | AGP 9.5.3, Kotlin 2.5.0, Gradle 9.9.4, Compose BOM 2026.12.00 | Current stable releases as of December 2026. AGP 9 built-in Kotlin is used; the Compose compiler plugin pins Kotlin 2.5.0. |
| CI emulators | API 26, API 29, and API 36, Google APIs x86_64, plus API 37.0 Google APIs | minSdk is 26, so 1.0.2 P0 adds an API 26 instrumented job. API 29 remains the older baseline. API 36 matches targetSdk. API 37 ships as minor-version images such as `system-images;android-37.0;google_apis;x86_64`. Step 8 adds an API 37.0 instrumented job because that image is available to `reactivecircus/android-emulator-runner`. The job updates cmdline-tools first so `avdmanager` can parse the dotted API level. If the API 26 image is missing or unusable on runners, fall back to API 27 or 28 and record why. |
| Step 1 permissions | None | The first screen only validates coordinates. Location permissions wait for the engine step. |
| Step 2 mock providers | `LocationManager` test providers `gps` and `network`, plus `fused` on API 31+, and `FusedLocationProviderClient` mock mode when Play services is present | Official mock APIs only. API 29 has no platform `fused` provider, so fused coverage there is Play services mock mode. Each tick builds one sample and pushes it to every installed test provider and, when fused mock mode is active, through `setMockLocation`. |
| Step 2 update rate | 1 Hz fixed coordinate, scheduled on elapsed realtime | Fast enough that client apps do not snap back to the real location, without flooding the provider. A late tick emits immediately and schedules the next tick from the new emit time. Missed ticks are not burst. |
| Step 2 mock fix fields | accuracy 5 m, altitude 15 m, bearing 0, speed 0, strictly increasing wall time and elapsed realtime, plus API 26 accuracy fields | Stationary pin with complete timestamps so fused and GPS clients accept the fix. The mock flag stays visible. If a clock stalls or wall time jumps backward, the next sample still advances both timestamps. |
| Step 2 FGS type | `location` with `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_LOCATION` | Play-policy-appropriate type for a user-started, long-running location session. Started only from the in-app Start action. The 1 Hz loop stays inside this service. |
| Step 2 location permission | `ACCESS_COARSE_LOCATION` only | PinMover does not read the device location. Coarse is the minimum grant that starts a location FGS and satisfies Play services fused APIs. Fine location is omitted to stay inside Play minimum-scope rules. |
| Step 2 mock-app marker | Declare signature permission `ACCESS_MOCK_LOCATION` | Never granted to PinMover. Required for the app to appear in Developer options > Select mock location app. |
| Step 2 notifications | `POST_NOTIFICATIONS` | Needed on API 33+ so the ongoing Stop notification is visible. Setup asks once. Start still proceeds if the user denies it; the service can run without a visible notification. |
| Step 2 omitted permissions | No `ACCESS_FINE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`, `INTERNET`, or `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Background location is unnecessary when the FGS is started from the foreground. The direct battery-exemption request stays out of v1. `INTERNET` waits for the map step. |
| Step 2 wake lock | `WAKE_LOCK`, partial, tagged `pinmover:mock-session`, 10-minute timeout renewed from the tick loop, held only while the mock foreground service is starting or running | The owner required screen-off and Doze proof on this PR, so the reliability wake-lock policy lands with the engine. The lock is released on stop, failure, revoke, or service destroy. |
| Step 2 restore on stop | Stop the tick loop, call `setMockMode(false)` whenever Play services is present, remove test providers, release the wake lock, and clear the session record | Real GPS/network/fused return. Cleanup is idempotent and also runs from `onDestroy` and from the next cold start. |
| Step 2 process death | Superseded in step 8. A live persisted session may resume through a sticky service restart or a visible launch. If resume is not legal, cleanup restores the real location and the UI says the session stopped. | Step 2 used `START_NOT_STICKY` and always cleaned up. Step 8 keeps the no-stuck-mock rule and adds resume when the user-started session is still recorded. |
| Step 2 client proof | Separate `:locationclient` APK, applicationId `com.rzr2.pinmover.locationclient` | Instrumented tests in PinMover share PinMover's UID, so a second package is required to prove another app reads the mock. |
| allowBackup | `false`, with `dataExtractionRules` and `fullBackupContent` excluding every domain | Places, routes, last pin, and the mock session stay on device. Backup is not a v1 feature. Excluding the session record also stops a restored backup from looking like a live mock on another phone. |
| Design system | Material 3 Expressive, brand teal/sand/copper fallback, dynamic color on API 31+ | [DESIGN.md](DESIGN.md). The step 1 palette stays the brand fallback. Step 3 fills the missing color roles, type, shapes, and spacing tokens in `PinMoverTheme`. |
| Step 3 setup gate | Guided setup is shown until blocking checks pass or the user taps Not now. Blocking checks: Developer options, mock-location app, coarse location, device location. Notification denial is a warning. | Matches [DESIGN.md](DESIGN.md) section 4.1. Completed checks stay checked and re-run on resume. |
| Step 3 setup persistence | App-private SharedPreferences record welcome seen, flow finished, and whether location or notification permission was already requested | Lets setup resume, distinguishes a first denial from "Don't ask again", and keeps the step 2 engine reachable after setup. |
| Step 3 design-QA captures | CI uploads `design-qa-api-29` and `design-qa-api-36` with setup and home screens in light, dark, and font scale 2.0 | Required by the design-QA gate from step 3 onward. |
| Step 4 map renderer | MapLibre Native Android 13.9.0 OpenGL ES artifact (`android-sdk-opengl`) | CI emulators use SwiftShader. The default 13.x `android-sdk` artifact renders with Vulkan, which is a poor fit for those images. |
| Step 4 endpoints | OpenFreeMap liberty/dark styles and Photon at `photon.komoot.io`, both switchable constants | Owner confirmed keyless OSM maps. Debug launches can override the URLs so tile-failure fallback is testable. |
| Step 4 INTERNET | Added in this step only | Tiles and Photon. Mocking still works without a network. `ACCESS_NETWORK_STATE` is omitted; tile failure uses the MapLibre callback plus a load timeout. |
| Step 4 live pin move | Confirming **Move mock here** updates the running service coordinate without stopping providers | Avoids a snap-back to the real location between Stop and Start. |
| Step 4 last pin | App-private last selected coordinate and label | The map reopens on the last pin. Favorites and history stay in step 5. |
| Step 4 CI emulator memory | Instrumented jobs start the emulator with `-memory 4096` | MapLibre's OpenGL renderer hit `std::bad_alloc` on the default CI AVD RAM while painting vector tiles. |
| Step 4 coordinate sheet tags | The coordinate `ModalBottomSheet` sets `testTagsAsResourceId` on its own content | The sheet is a separate window, so the activity root flag does not expose latitude, longitude, or confirm to UiAutomator. |
| Step 4 coordinate sheet keys | Tests and design-QA leave the IME up, or clear focus on Confirm. They do not send Back or Escape while the sheet is open | API 29 treats both keys as dismiss, which hides Confirm and the parser error. |
| Step 4 map pin | The selected pin is a Compose overlay projected from the MapLibre camera | MapLibre annotation markers did not paint on the CI OpenGL/SwiftShader TextureView path, so the map home had coordinates without a visible pin. |
| Step 4 pin sheet font scale | The pin sheet content max height grows with font scale | DESIGN.md requires the sheet to grow at 200% so status text is not clipped while Start stays visible. |
| Step 5 places storage | Room database `pinmover_places.db`, local only, schema exported, no destructive fallback | Favorites and history need query, order, cap, and migration-safe persistence. DataStore is a poorer fit for 100 history rows and search. |
| Step 5 history | Record a place when a mock session starts. Newest first, cap 100, collapse consecutive duplicate coordinates | Matches DESIGN.md section 4.5. |
| Step 5 last pin | Keep the step 4 last-pin record, and restore it after activity or process restart | Lexa-style reopen on the last pin. Favorites stay a separate explicit save. |
| Step 5 Room reopen | `PlacesDatabase.get` rebuilds a closed singleton, and `PinMoverApplication` rebinds its repository to that instance | The persistence test closes Room to prove disk storage. Later UI tests must not observe a closed database. |
| Step 5 dark map | Keep OpenFreeMap `dark`, then raise water, road, building, and label contrast in MapLibre paint overrides | The stock dark style paints roads near `#181818` on `#0C0C0C`, so streets disappear. Overrides stay dark and keep the documented style URL. |
| Step 5 live status | Put the running "Mock location on" chip in the pin sheet header | DESIGN.md 4.2 asks for a live chip. A separate strip above the sheet looked detached. |
| Step 5 compact QA | After the API 36 design-QA pass, capture a 1080x2400 @ 420 dpi set and assert the bottom bar | Real phones are compact width. CI must show bottom navigation, not the rail. |
| Step 6 route storage | Separate Room database `pinmover_routes.db`, local only, schema exported | Routes stay on device and do not disturb the step 5 places schema. |
| Step 6 playback | One `PlaybackController` owns play, pause, resume, seekBy(30 s of route time at the current rate), setRate, and holdScan. The foreground service ticks it at 1 Hz. | DESIGN.md 4.7.1. Pause keeps emitting the held coordinate so clients do not snap back. |
| Step 6 seek time | A Rewind or Fast-forward tap seeks 30 seconds of travel at the current base speed times rate | Matches the playback widget semantics before the overlay ships in step 7. |
| Step 6 GPX | System document picker; tracks preferred over routes; invalid files error; more than 10,000 points rejected | DESIGN.md 4.6. No extra storage permission. |
| Step 6 Stop color | Stop uses the error / error-container role with a 4.5:1 fallback | API 36 dynamic secondary can render slate gray and no longer reads as Stop. |
| Step 6 notification | Route playback keeps Stop as the standard action and shows Rewind, Pause/Resume, and Fast-forward on a custom view | Android shows three standard actions. Fast-forward needs a full-width row so 200% font does not clip it, and Stop stays the screen-off control. |
| Step 6 map load timeout | Map home waits 30 s for tiles before the fallback panel | API 29 CI emulators can take longer than 20 s to paint OpenFreeMap after MapLibre starts. |
| Step 6 debug route | Debug builds accept `pinmover_seed_route`, `pinmover_start_route`, `pinmover_gpx_error`, `pinmover_playback_rate`, and `pinmover_playback_paused` | Design-QA and the separate-client route test need a deterministic route without driving the document picker. Release builds ignore the extras. |
| Step 7 overlay permission | `SYSTEM_ALERT_WINDOW` is declared in this step. The rationale screen appears only when the user enables the joystick or the playback widget. Denial leaves pin and route mocking usable. | RELIABILITY.md section 16 and DESIGN.md 4.7 / 4.7.1. Play treats overlay as special access; the listing must describe the joystick and playback widget. |
| Step 7 overlays | Playback widget and joystick are `TYPE_APPLICATION_OVERLAY` windows hosted by the location foreground service. They call `PlaybackController` and the joystick service actions only. | DESIGN.md 4.7.1. Hosting from the service keeps the overlays alive after leaving PinMover and across rotation. |
| Step 7 notification | Route playback uses `androidx.media` `NotificationCompat.MediaStyle` without a MediaSession token. Title is the route name. Compact actions are Rewind, Pause/Resume, and Fast-forward. Stop stays a standard action. | PinMover is not a media app, so a MediaSession would steal lock-screen media controls. MediaStyle still gives the compact icon layout the owner asked for. |
| Step 7 tile start | On API 26–30 the tile may start the location foreground service directly. On API 31+ a tap opens Map with a start extra so the visible activity starts the service. Stop always talks to the running service. | RELIABILITY.md: a tile tap opens the activity if the service start is rejected. Location FGS also needs while-in-use permission, which a background tile start does not hold on API 34+. |
| Step 7 debug hooks | Debug builds accept `pinmover_overlay_rationale`, `pinmover_start_joystick`, and `pinmover_widget_collapsed`. | Design-QA needs deterministic overlay screens. Release builds ignore the extras. |
| Step 7 design-QA overlay dump | The service writes overlay semantics to app-private files and `Android/data/.../files/overlay-ui.xml`. Design-QA merges that dump with `uiautomator dump`. | `uiautomator dump` walks only the focused window, and the widget and joystick are `FLAG_NOT_FOCUSABLE` overlays. |
| Step 8 route editor sheet | The editor sheet starts collapsed so the map and waypoints stay usable. Name, Add coordinates, Start route, and Save stay visible while collapsed. Drag the handle or tap expand to show speed, Loop, Reverse, and GPX import. Attribution stays above the sheet. If the saved route arrives after the editor opens, the name and route options fill in. | Step 7 grew the sheet to 58–80% and hid the map. A 248 dp collapsed cap then clipped Add coordinates. A seeded editor could keep an empty name because the route list had not loaded on the first composition. |
| Step 8 notification-denied Start | Start requests coarse location only. A missing `POST_NOTIFICATIONS` grant never opens a permission dialog on Start. | RELIABILITY.md section 12: if notifications are denied, Start still works, and the app does not repeatedly prompt. |
| Step 8 stop confirmation | The pin-sheet status line sits outside the scrollable pin details. Start and Stop content descriptions repeat that sentence so a hierarchy dump still contains "Idle. Real location is unchanged." The sheet shrinks its details when the screen is short, so Start stays on screen. Stop completion updates the engine status on the main thread, and the visible activity requests a frame so the sheet and the accessibility tree leave the running state. | API 37 `uiautomator` dumps omitted the idle sentence while it lived inside the clipped scroll column. A content description on the status line then left Start missing from the API 37 tree after Stop. After a favorite start, API 37 dumps could keep showing the running sheet because Stop completion landed off the main thread and no new frame was drawn. |
| Step 8 dark surfaces | Dynamic dark color stays on, and backgrounds darker than the brand dark floor are lifted to `#1B2428` and the matching container roles. | DESIGN.md section 6 forbids a pure-black app background. The API 36 emulator dynamic dark scheme measured `#121318`. |
| Step 8 overlay controls | Joystick collapse and close sit above the circular pad as 24 dp icons in 48 dp tonal buttons. The playback widget uses the same control size. | A circular clip had reduced those glyphs to a few pixels. |
| Step 7 route editor map ready | The route editor exposes `pinmover_map_ready` after tiles paint, and design-QA waits for that tag before editor screenshots. A 30 s timeout shows the same map-unavailable fallback as Map home. | API 29 design-QA captured a blank editor map when the shot fired before OpenFreeMap painted. DESIGN.md 14 requires visible attribution. |
| Step 3 dark capture hook | Debug builds accept `pinmover_night_mode=yes/no` on launch | The API 29 Google APIs emulator reports `Night mode: no` after `cmd uimode night yes`, so CI forces the Compose theme for dark screenshots and checks pixel luminance. Release builds ignore the extra. |
| Step 3 location-off dialog | Instrumented tests dismiss Play services `LocationOffWarningActivity` | API 36 shows that dialog when PinMover opens with device location off, which otherwise hides the blocked-home banner. |
| Step 3 Stop contrast | Light brand Stop uses `#9A4E28` with sand text when secondary/onSecondary is below 4.5:1 | DESIGN.md lists copper `#C46B3A` with sand `#F4F1EA`, which measures 3.38:1. Dark brand and dynamic color already meet 4.5:1, so they keep the theme secondary. |
| Step 3 revoke tests | Separate `:setupcheck` APK, applicationId `com.rzr2.pinmover.setupcheck` | Revoking PinMover runtime permissions kills PinMover's process, so those checks cannot run inside the app's own instrumented tests. |
| Navigation | Map home plus Places, Routes, and Settings | Guided setup is a gate, not a tab. |
| Map provider | MapLibre Native with OpenFreeMap styles, no API key | Commercial use allowed, attribution required, no billing account. Google Maps SDK needs a key and a billing account. OSM public raster tiles are a poor default for a published app. |
| Place search | Photon typeahead, plus local coordinate parsing | Nominatim public API forbids autocomplete. Photon needs no key and allows fair use. |
| Reliability model | Location foreground service, 1 Hz feed, persisted session, cleanup on every exit | [RELIABILITY.md](RELIABILITY.md). Step 2 already feeds 1 Hz, holds a scoped wake lock, and cleans up leftovers. Step 8 adds persisted resume, revoke UX, and the remaining reliability tests. |
| Wake lock | Added in step 2; hold a partial lock only while a session runs | Screen-off and Doze ticks need the CPU. Policy matches [RELIABILITY.md](RELIABILITY.md) section 6. |
| Battery exemption | No `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` in v1 | Play restricts the direct request. Settings opens the system battery list instead. |
| Reboot | Do not auto-start mocking | Location foreground services cannot be started casually from the background, and mocking is user-started. |
| Backup | `allowBackup=false` | Favorites, routes, and the session record stay on device. See the allowBackup row above. |
| Step 8 process death | Persist `starting` / `running` / `stopping`. Resume from a visible launch or `START_STICKY` only when the record is live and setup still allows a location foreground service. Otherwise cleanup and show that the session stopped. | RELIABILITY.md sections 3 and 8. Never leave a stuck mock with the UI idle. |
| Step 8 reboot | No `RECEIVE_BOOT_COMPLETED`. Boot count or elapsed realtime going backwards marks the session interrupted. | Mocking is user-started. |
| Step 8 battery exemption | No `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`. Keep running opens `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` and OEM guidance. | Play restricts the direct request. RELIABILITY.md section 7 does not treat mock location as a clearly allowed exemption case. |
| Step 8 soak | Every PR runs a 3-minute screen-off soak on API 29 and API 36. A nightly cron runs a 30-minute screen-off soak on API 36. | RELIABILITY.md 17.1. |
| Maven repositories | Google Maven, Google's Maven Central mirror, then Maven Central | The Google mirror avoids Maven Central 429s seen while bootstrapping this environment. |
| Cloud agent SDK | `.cursor/install-android-sdk.sh` | Linux x86_64 only. Later Linux agents get platform 37.2, build-tools 36.0.0, platform-tools, and NDK 28.2.13676358. macOS and Windows should use Android Studio. Nested virtualization is left unset until emulator work on Cloud Agents is requested. |
| Step 9 version | `versionName` 1.0.0, `versionCode` 100 | First Play upload identity. |
| Step 9 shrinking | Release enables R8 minify and resource shrinking. Keep rules cover MapLibre, Room, Compose, Play services location, and OkHttp. kotlinx serialization is unused. | Play upload size and unused-code removal. CI runs key proofs against a minified `qa` variant signed with the debug key. |
| Step 9 signing | Release reads `PINMOVER_UPLOAD_KEYSTORE_B64`, `PINMOVER_UPLOAD_STORE_PASSWORD`, `PINMOVER_UPLOAD_KEY_PASSWORD`, and `PINMOVER_UPLOAD_KEY_ALIAS`. Missing secrets fall back to the debug keystore so local and PR builds still assemble. | Upload key stays in GitHub Actions secrets. The expected SHA-256 fingerprint is recorded in [PLAY_CONSOLE.md](PLAY_CONSOLE.md). |
| Step 9 debug hooks | Launch extras, map/search URL overrides, and overlay dumps run only when `BuildConfig.ENABLE_DEBUG_HOOKS` is true. Debug and qa enable the flag. Release leaves it false. | Shipping builds ignore test hooks. |
| Step 9 privacy policy | Settings > Privacy opens `https://pinmover.rzr2.com/privacy`. The same policy is published on the PinMover website. | Matches actual handling: no collection, local places and routes, OpenFreeMap and Photon requests only. |
| Step 9 target audience | Recommend 18+ and do not target children. | Developer options tool; mock location can change what other apps see. 13+ remains an owner option. |
| Step 9 CI assemble timeout | The lint/unit/assemble job allows 45 minutes and Gradle `--max-workers=2`. | The job now builds debug, release, and qa plus release lint. One run sat on `mergeExtDexDebugAndroidTest` until the old 30-minute limit. |
| Step 9 setupcheck Start after Stop | After notifications are denied, setupcheck accepts Start from the hierarchy dump if UiAutomator misses the Compose tag. | Main CI after step 8 failed `notificationPermissionDeniedStillStartsAndStopsFromTheApp` on API 36 and API 37 even though the dump still contained `pinmover_start`. |
| Step 9 Stop sheet refresh | The map home collects engine status with `collectAsState`. Separate-client and setupcheck Stop waits accept Start from the dump and relaunch PinMover if the API 37 tree stays on the running sheet. Extra `requestLayout` calls after every status change are omitted. | API 37 Stop restored the real location while the dump still showed `pinmover_stop`. Repeated layout requests then kept API 29 `MapHomeTest` from reaching Compose idle until the job timeout. |
| Step 9 notification action click | Overlay client tests click the shade action node, then retry if the tap opened PinMover. Pause waits until a mock fix reports near-zero speed. | Minified QA on API 36 found Pause, then a coordinate tap launched MainActivity and playback kept feeding 13 m/s. |
| Step 9 applicationId | applicationId, namespace, and Kotlin packages are `com.rzr2.pinmover`. Companion test APKs are `com.rzr2.pinmover.locationclient` and `com.rzr2.pinmover.setupcheck`. | Owner decision before the first Play upload. The owner's domain is `rzr2.com`. |
| FGS demo video | `.github/workflows/fgs-demo.yml` records the Play location-FGS demo on an API 36 Google APIs emulator from the minified `qa` build. The hosted copy is `site/assets/fgs-demo.mp4`, played at `https://pinmover.rzr2.com/demo`. | Play requires a video that shows Start, background operation, the ongoing notification, and Stop. |
| FGS demo client grants | Design-QA grants `:locationclient` location permission after reinstalling it. | `ClientActivity` now requests location so the demo can show the mocked coordinate. A fresh install otherwise opens the permission dialog and hides the overlay widget. |
| API 37 Stop idle wait | Separate-client Stop waits accept a missing “PinMover is mocking location” notification when the API 37 dump still shows the running sheet. | Main CI already failed `separateClientReadsMockThenStopRestoresRealLocation` because Stop cleared fused mock mode while the dump stayed on `pinmover_stop`. |
| 1.0.1 version | `versionName` 1.0.1, `versionCode` 101 | Follow-up Play upload after the 1.0.0 audit. |
| 1.0.1 shrinking | Release keep rules stay limited to MapLibre JNI/HTTP setup, Room generated databases, qa overlay-dump reflection, and library consumer files. Broad Compose, OkHttp, Play services, and MapLibre `-keep class … { *; }` rules are removed. | The 1.0.0 rules kept unused Material icons and most of the DEX. Minified qa proofs still cover mock receipt, route playback, and overlay/notification controls. |
| 1.0.1 location permission | The merged release manifest removes MapLibre's `ACCESS_FINE_LOCATION` and rejects `ACCESS_BACKGROUND_LOCATION`. CI fails if either permission appears on the release APK. | PinMover does not use MapLibre's location component and still requests only coarse location. |
| 1.0.1 startup restore | Process-start leftover cleanup and visible-launch restore run off the main thread. MapLibre initializes when the map first opens. | Fused mock cleanup can wait on Play services for several seconds. Cold start must not ANR. |
| 1.0.1 native symbols | Release sets `ndk.debugSymbolLevel = "SYMBOL_TABLE"` and packages MapLibre 13.9.0 published unstripped OpenGL symbols with the AGP native-debug-symbols zip. | Play crash reports need native symbols. MapLibre's AAR `.so` files are prebuilt and stripped. |
| 1.0.1 debug StrictMode | Debug builds log main-thread disk, network, and custom slow calls, plus leaked closables, SQLite, registrations, and activities. `detectAll` is not used. | `detectAll` flooded logcat on every frame and API 37 UiAutomator dumps kept the running sheet after Stop had already restored location. |
| 1.0.1 visible restore race | After a visible launch decides to resume, SessionRestorer re-reads the session and engine status and skips resume if Stop already cleared the record. Stopping counts as an active engine. | Restore now runs off the main thread, so a Stop tap can land between the first live-session read and `resumePersisted`. |
| 1.0.1 Stop accessibility refresh | After an engine status change, MainActivity still requests a frame. When a live session returns to Idle, it also sends `TYPE_WINDOW_CONTENT_CHANGED`. Extra `requestLayout` stays omitted. If API 37 dumps still show the running sheet, the separate-client Stop waits relaunch PinMover with `am start -S` and still require the idle sentence or Start. | API 37 dumps after a favorite or client Stop kept `Mock location on` even though mock mode was already false. Repeated layout requests previously stalled API 29 Compose idle. A cold relaunch rebuilds the accessibility tree from the idle engine status without dropping the Stop assertion. |
| 1.0.2 P0 Robolectric MapLibre | If MapLibre native libraries fail to load, `PinMap` reports tile failure and Map home keeps the coordinate fallback. | Robolectric cannot load Android `.so` files. JVM Compose tests still need to render Map home. Device builds keep loading MapLibre as before. |
| 1.0.2 P0 screenshot variants | API 36 CI captures landscape, 360 dp small width, 800 dp tablet, and RTL (`ar-XB` plus forced RTL) in light and dark. Manifests list every expected PNG. | TEST_PLAN.md P0. New variants stay on API 36 so the other emulator jobs do not grow. |
| 1.0.2 P0 baseline | Current functional and visual findings live in [TEST_BASELINE.md](TEST_BASELINE.md). | Later 1.0.2 pieces fix the listed bugs and the outdated design, including map colors. P0 does not redesign. |
| 1.0.2 P0 API 26 install | Instrumented CI uninstalls the app and test APKs before `connectedDebugAndroidTest`, then fails if the report lists 0 tests. | AGP's API 26 installer uses `adb install` without replace. A preinstalled APK then fails with `INSTALL_FAILED_ALREADY_EXISTS`, Gradle still reports success, and no tests run. |
| 1.0.2 P0 API 26 location-off | The location-off setup check waits for the blocked-home banner and relaunches MainActivity if a location dialog destroyed it. Dismiss no longer presses Back unless a location-off dialog is actually showing. On API 26–27, device location is off when `Settings.Secure.LOCATION_MODE` is off. Instrumented helpers keep using `location_mode` and do not rewrite `location_providers_allowed`. | On the API 26 emulator, `settings put secure location_mode 0` left GPS/network providers marked enabled, so the old provider-only check kept Start unblocked and the banner never appeared. Writing `location_providers_allowed +network` then opened Play services' network-location consent dialog and paused MainActivity. |
| 1.0.2 P0 small-width Confirm | Screenshot capture hides the IME by tapping the coordinate-sheet title, then scrolls the sheet to Confirm. It does not tap the scrim. | On 720x1280 at 320 dpi, typing opens the IME and Confirm leaves the visible sheet. A mid-screen tap closed the sheet. |

Later steps must keep the step 2 engine choices unless a reliability test forces a documented change.

## Play Console declarations (needed from step 2)

These are recorded now. They are submitted in step 9 with the store listing.

- **Foreground service type `location`**: describe the user-started mock-location session, the impact if the service is deferred or interrupted (client apps would snap back to the real location), and a video that shows the user entering a coordinate and tapping Start. Use case: other / user-initiated mock location for testing and privacy, closest to ongoing location while a foreground service is running.
- **Location permission (`ACCESS_COARSE_LOCATION`)**: PinMover does not collect or upload device location. The permission is required to start the location foreground service and to call Play services fused mock APIs. Data stays on device.
- **Precise location (`ACCESS_FINE_LOCATION`)**: not requested in step 2. Revisit only if a later feature must read the device's precise location.
- **Background location**: not requested. Mocking continues through the user-started location foreground service.
- **Mock location**: `ACCESS_MOCK_LOCATION` is a signature marker, not a Play sensitive-permission form item. The listing must still describe official mock-location use and Developer options setup.
- **Display over other apps (`SYSTEM_ALERT_WINDOW`)**: declared from step 7. Used only for the floating joystick and route playback widget. The Play declaration must say the overlays are user-enabled controls for a mock-location session, not ads, and that denial leaves in-app and notification controls usable.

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
- Application id `com.rzr2.pinmover`, launcher label PinMover.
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
- CI emulator jobs on API 29 and API 36 select PinMover with `appops`, run the separate `:locationclient` tests, and upload a screenshot of the engine running.
- The client test holds the mock after Home for 45s, with the screen off for 60s, and in forced Doze for 60s when the emulator accepts `deviceidle force-idle`. Every fix in those windows must stay on the mocked coordinate, and timestamps must keep advancing. These are the step 2 parts of [RELIABILITY.md](RELIABILITY.md) section 17.1.

Step 8 closes the remaining reliability gaps in [RELIABILITY.md](RELIABILITY.md): persisted resume, revoke UX, standby-bucket and process-death CI, and the 3-minute soak. UI from step 2 is temporary until the map home replaces it.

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
- Instrumented test: starting mocking from a favorite updates the separate location client.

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
- Owner manual checklist in [MANUAL_TEST.md](MANUAL_TEST.md) on a real phone before production. Pixel is required; one aggressive OEM is strongly preferred.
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
- Support email. Privacy policy URL is `https://pinmover.rzr2.com/privacy`.
- Whether a later release may add Google Maps behind a billing key. v1 uses MapLibre and OpenFreeMap.
- Whether to self-host map tiles or Photon if public fair use becomes unreliable.
- Play content rating confirmation after the questionnaire. Target audience recommendation is 18+. Do not target children.
- Direct battery-optimization exemption, only if reliability tests show the core session cannot survive Doze without it.
