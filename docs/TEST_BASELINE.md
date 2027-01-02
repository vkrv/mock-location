# PinMover 1.0.2 P0 baseline

Recorded Saturday, 2 January 2027, for piece P0 of [TEST_PLAN.md](TEST_PLAN.md). App behavior is unchanged except for a JVM-only MapLibre native fallback so Robolectric can render Map home, and an API 26–27 device-location check that treats `LOCATION_MODE_OFF` as location off. The owner considers the current design poor and outdated, including the map colors. A full redesign is a later piece; this document only records what is broken or ugly today.

Sources:

- Current 1.0.1 UI on `main` (`e44711a` is docs-only; the last full Android CI is run 53238029240 on `0c34caa`).
- Design-QA artifacts `design-qa-api-29`, `design-qa-api-36`, `design-qa-compact-api-36`, and Play listing captures from that run.
- JVM unit tests, including the new Robolectric Compose screen tests.
- Code review of Photon mapping, Routes FAB semantics, joystick target sizes, and Settings overlay row.

P0 adds API 26 instrumented coverage, Robolectric Compose tests, landscape/small/tablet/RTL screenshots, and screenshot manifests. CI runs 53293691641 and 53297819772 findings are included below. Later pieces should re-read the uploaded artifacts after the jobs go green.

## Owner design note

The current UI looks dated: Material You pastels on API 31+, default OpenFreeMap liberty/dark tiles, sparse list screens, and a stock bottom bar. Map colors are part of that complaint. Light liberty tiles are a generic OSM palette. Dark tiles stay near-black even after the step 5 contrast overrides. Do not restyle in P0.

## Functional pass/fail

| Feature | Result | Notes |
| --- | --- | --- |
| Guided setup | Pass | Welcome, Developer options, mock-app step, blocked home, and Not now are covered by instrumented tests and design-QA. |
| Mock start/stop | Pass | Map Start/Stop, notification Stop, tile, and separate-client restore passed on API 29/36/37 in 1.0.1 CI. API 26 is new in this PR. |
| Coordinate entry | Pass with small-screen risk | Parser errors and Start from coordinates are covered. On 360 dp the Confirm button sits under the IME after typing, so capture has to hide the keyboard and scroll the sheet. |
| Map tiles and fallback | Pass | Idle map paints; unreachable style URLs show the coordinate fallback. |
| Place search | Fail (V3) | Search works, but Photon locality mapping repeats street text. |
| Places | Pass | Empty, populated, rename, delete/Undo, and favorite-selects-pin work. Empty screens are visually sparse (V9). |
| Routes and GPX import | Pass | Empty/populated lists, editor, seed route, and invalid GPX error work. GPX export does not exist. |
| Route playback | Pass | Play, pause, 2x, rewind, and fast-forward work from the app, widget, and notification. |
| Joystick and overlays | Pass with UX fail (V2) | Overlay permission, joystick drag, and widget controls work. The joystick covers the pin sheet on Map. |
| Settings | Pass | Theme, units, keep last pin, overlay row, Keep running, licenses, and privacy render. Overlay row is tappable and shows status. |
| Reliability | Pass on API 29/36/37 | Screen-off, Doze, process death, revoke, and soak passed in 1.0.1 CI. API 26 has no `am set-standby-bucket` (that command is API 28+), so those checks still hold the mock and skip the bucket change. |
| Permissions | Pass | Release APK still has coarse location only. No fine or background location. |
| JVM Compose screens | Pass | Map, setup, search, Places, Routes, editor, Settings, Keep running, licenses, and overlay rationale render under Robolectric, including night, small width, tablet, landscape, RTL, font 2.0, API 26, and API 36. |

## Visual findings V1–V12

| ID | Verdict | Evidence |
| --- | --- | --- |
| V1 Dynamic color hides the teal brand | Confirmed | Play screenshots and API 36 design-QA use a lavender/indigo Material You palette. The teal pin is the only brand color on Map. Settings > Dynamic color is on. |
| V2 Joystick covers the pin sheet | Confirmed | Play `07-joystick.png`: the pad sits on "Selected pin", the place name, and the coordinate. Collapse/close sit on the live chip. |
| V3 Search subtitle repeats the street | Confirmed | Play `03-search.png` and design-QA `search-results-light.png`: `5 Avenue Anatole France, Avenue Anatole France, Paris`. `PhotonMapper.localityLine` adds `"$housenumber $street"` and then `street` again. `distinct()` does not collapse those two different strings. Fix in P3. |
| V4 Playback notification has an extra square action | Confirmed | `notification-playback-redesign-light.png` shows rewind, pause, fast-forward, then a filled square. That is Stop, but it has no visible label in the compact row. |
| V5 Routes New route FAB is icon-only | Confirmed visually, dismissed as unlabeled | The FAB has no visible text. Code sets `contentDescription` to `routes_new` ("New route"). Empty Routes also has a labeled New route button. |
| V6 Setup step 2 has a large empty area | Confirmed | Play `02-setup.png` and `setup-mock-app-light.png`: status chip, then empty space, then the bottom buttons. |
| V7 Route editor disabled Start/Save contrast and Save inset | Confirmed | `route-editor-light.png`: disabled Start route and Save are grey on grey. Save sits close to the gesture bar. |
| V8 GPX import error is undesigned | Confirmed | `gpx-import-error-light.png`: title, one line of body, and a Dismiss button on an otherwise empty Routes screen. |
| V9 Places and Routes are sparse | Confirmed | Empty and one-row lists leave most of the screen blank. Rows are plain Material list items. |
| V10 Settings at 200% font uses a cramped rail | Confirmed | `settings-font2.png` switches to the rail; Map/Places/Routes/Settings labels are small. Overlay row: dismissed as missing action. The row is clickable and shows on/off status, but it does not look like a primary Grant button. |
| V11 Joystick collapse/close look small | Partially confirmed | Code uses 48 dp tonal buttons with 24 dp icons. They still read as small pills above the pad. |
| V12 Playback widget and in-app sheet duplicate controls | Confirmed | Play `05-route-playback.png`: floating widget and playback sheet show the same transport controls. Acceptable, but crowded. |

## Other broken or ugly items

- Light map style is stock OpenFreeMap liberty: pale land, saturated blue water, yellow roads. It does not match the sand/teal brand.
- Dark map style is still a near-black canvas. Roads are lighter than stock dark, but the map still looks like a default night OSM style, not a designed PinMover map.
- CI "compact" captures are 1080x2400 at 420 dpi (~411 dp). That is a normal phone, not a small screen.
- Rail navigation on the 720x1280 design-QA emulator hides how the phone bottom bar looks. Compact captures show the bar.
- Start stays disabled grey until a pin is selected. The idle sheet copy is clear; the disabled button is low contrast.
- Search results use tertiary-colored subtitles. Combined with V3, the second line is noisy.
- Setup welcome and Places/Routes empty states use large unused vertical space.
- No landscape, RTL, tablet, or true small-width screenshots existed before this piece.
- First API 26 CI run did not execute instrumented tests: AGP reinstall failed with `INSTALL_FAILED_ALREADY_EXISTS`, Gradle still reported success, and the reports listed 0 tests.
- API 26 design-QA on the default 720x1280 emulator used the navigation rail and a large empty setup welcome area. Landscape API 36 also uses the rail and stretches the pin sheet across the wide map.
- Small-width 360 dp map idle still shows liberty tiles, a low-contrast disabled Start, and a pin sheet that covers most of the map.
- First API 26 light design-QA pass stopped at the offline fallback wait. The capture now force-stops with `am start -S` and dumps the hierarchy if fallback is missing.
- Second API 26 instrumented run executed 15 `:app` tests. Fourteen passed, including coordinate Start, offline fallback, favorites, overlay rationale, and the other setup checks. `deviceLocationOffBlocksStart` failed because MainActivity paused and was destroyed during the location-off dialog wait, so the blocked-home banner was no longer displayed.
- API 26 MapLibre logs `std::bad_alloc` on the default 720x1280 emulator. The passing map tests still reached Start, fallback, and mock GPS.
- Landscape API 36 captures completed in light and dark. The pin sheet stretches across the wide map, Start is a long low-contrast bar, and Settings uses the rail with a large empty content area.
- Small 360 dp setup welcome clips the checklist under Continue. Map idle leaves only a strip of liberty tiles above a tall pin sheet. Coordinate entry shows Confirm before typing; after typing, the IME hid Confirm and the first capture tap closed the sheet.
- Tablet and RTL captures did not start on run 53297819772 because the small-width Confirm step failed.
- Third API 26 run (`c65ba05`) still failed `deviceLocationOffBlocksStart`. `disableLocation` waited the full 5 seconds and the checker still reported location on, because API 26 `isProviderEnabled` stayed true after `location_mode 0`. The banner never appeared. API 26–27 now treat `LOCATION_MODE_OFF` as device location off.
- Fourth API 26 run (`dc57947`) passed all setup checks, including location-off. Other `:app` tests then failed because `enableLocation` wrote `location_providers_allowed +network`, which opened Play services' `NetworkConsentActivity` and left MainActivity paused. Helpers no longer rewrite location providers.
- Same commit, API 29 `:app` and `:setupcheck` passed. `FavoriteStartClientTest` failed with `Missing field pinmover_favorite` after Confirm; logcat shows MainActivity lost its input channel and then ANR'd (`no window has focus`). MapLibre also logged `std::bad_alloc` on that 720x1280 emulator. Main CI on the same skin has passed this test.

## Test gaps closed by P0

- API 26 emulator job for the existing instrumented suite and design-QA.
- Robolectric Compose tests for the main screens and configuration qualifiers.
- Landscape, small (720x1280 @ 320 dpi, 360 dp), tablet (1600x2560 @ 320 dpi, 800 dp), and RTL (`ar-XB` plus `debug.force_rtl`) captures on API 36, in light and dark.
- Screenshot manifests that fail CI when an expected PNG is missing.

## Still open after P0

- Functional gaps listed in TEST_PLAN.md pieces P1–P5: airplane mode, rotation while editing, TalkBack automation, and the rest of the configuration matrix on device.
- Design pieces P6–P8 own the redesign, map restyle, and Play screenshots.
- V3 is a functional mapping bug and stays for P3, because P0 does not change app behavior except the Robolectric MapLibre fallback.
