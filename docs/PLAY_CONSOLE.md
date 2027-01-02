# Play Console checklist for PinMover 1.0.1

This is the fill-in sheet for the owner’s Play Console agent. The listing identity is recorded in [PLAN.md](PLAN.md). Visual direction is [DESIGN.md](DESIGN.md) section 12. Privacy handling is [privacy/index.html](privacy/index.html).

Do not create a production release from this document alone. Step 10 publishes tracks after the owner phone checklist in [MANUAL_TEST.md](MANUAL_TEST.md).

## App identity

| Field | Value |
| --- | --- |
| App name | PinMover: Fake GPS Location |
| Default language | English (United States) |
| Application id | `com.rzr2.pinmover` |
| Category | Tools |
| Tags | mock location, GPS, developer tools |
| Store listing contact email | `vadim.kravchenko@gmail.com` |
| Phone | optional; leave blank unless the owner wants one |
| Website | https://pinmover.rzr2.com |
| Privacy policy | `https://pinmover.rzr2.com/privacy` |
| Ads | No |
| In-app purchases | No |

Enable GitHub Pages for this repository from `/docs` on `main`. The owner’s agent does that after this step lands.

## Store listing

Use the files in `fastlane/metadata/android/en-US/`:

- Title: `title.txt`
- Short description: `short_description.txt` (80 characters)
- Full description: `full_description.txt` (states that PinMover is ad-free)
- Changelog for version code 101: `changelogs/101.txt`
- Hi-res icon: `images/icon.png` (512×512)
- Feature graphic: `images/featureGraphic.png` (1024×500, no alpha)
- Phone screenshots: `images/phoneScreenshots/` (1080×2400)

Keep `Free`, `No Ads`, and `Best` out of the title. The full description may say the app is ad-free.

## Data safety

Answer **No** to “Does your app collect or share any of the required user data types?”

Justification:

- No account, ads, analytics, crash SDK, or tracking SDK.
- Approximate location is requested so Android will start a location foreground service and so Play services fused mock APIs can run. PinMover does not read, store, or upload the device location.
- The coordinate the user picks is published on-device as a mock location. It is not sent to the developer.
- Favorites, history, and routes stay in app-private storage. `allowBackup` is false.
- Network requests go only to OpenFreeMap tiles (`tiles.openfreemap.org`) and Photon search (`photon.komoot.io`). Those requests send tile coordinates or the search text, optional map-center coordinates, language, and a PinMover User-Agent. They do not send a user identifier.

Data is not shared with the developer. Third-party map and search hosts receive the request data above under their own policies.

Encryption in transit: yes, those requests use HTTPS.
Users can request deletion: uninstalling the app deletes local data. There is no developer-held account data.

## Target audience

**Recommend 18 and over. Do not target children.**

Why 18+:

- The app requires Developer options and mock-location selection.
- Mock location can change what other apps believe about the device position.
- OpenFreeMap’s terms ask the integrating developer to be 18 or older. That is an account constraint; the listing still should not appeal to children.
- Play’s Families policy is a poor fit for a Developer-options tool.

13+ is possible if the owner wants a wider store audience, because the content itself is not violent or sexual. 18+ is the safer default for this product. Never select under-13 age groups.

## Content rating questionnaire

Answer as a utility / tools app.

| Question | Answer |
| --- | --- |
| Violence | No |
| Fear / horror | No |
| Sexuality / nudity | No |
| Language | No |
| Controlled substances | No |
| Crude humor | No |
| Gambling | No |
| User-generated content shared with others | No |
| Users can communicate | No |
| Shares user location with other users | No. The mock coordinate stays on the device and is visible to other apps on that device as a mock location. |
| Digital purchases | No |
| Miscellaneous: is this a web browser or search engine? | No |

Expected rating: Everyone / PEGI 3 / USK 0, unless the rating board treats mock location as a higher utility risk. If the questionnaire offers a “location sharing” item, answer that PinMover does not share location with other users.

## Ads and advertising ID

- Contains ads: No
- Advertising ID: not used. Do not declare `AD_ID`.

## Permissions and sensitive declarations

### `ACCESS_COARSE_LOCATION`

Play still treats coarse location as a location permission.

Suggested declaration:

> PinMover is a mock-location app for testing and privacy. It does not collect or upload the device location. Approximate location is the minimum grant that lets Android start the location foreground service and lets Play services fused mock mode run. The user picks a coordinate in the app. PinMover then publishes that coordinate on this device through Developer options mock location. Fine location and background location are not requested.

Core purpose: App functionality. Not used for advertising, analytics, or account management.

### Foreground service type `location`

Suggested declaration:

> PinMover starts a location foreground service only after the user taps Start in the app. The service publishes a user-chosen mock location at 1 Hz so other apps on the device keep seeing that coordinate while PinMover is in the background or the screen is off. If the service is deferred or interrupted, client apps snap back to the real location and the testing or privacy session breaks. The ongoing notification shows that mock location is on and provides Stop. Stop removes the mock providers and restores the real location.

Use case: Other. User-initiated mock location for testing and privacy. Closest documented pattern: ongoing location while a foreground-service task the user started is running.

#### Demo video shot list

Video URL: `https://pinmover.rzr2.com/demo`

Record on an API 36 Google APIs emulator with `adb shell screenrecord` and `show_touches` enabled. The reusable workflow `.github/workflows/fgs-demo.yml` writes `play-assets/pinmover-fgs-demo.mp4`. The hosted copy is `site/assets/fgs-demo.mp4`.

1. Open PinMover on Map with a selected pin. Show the idle sheet (“Idle. Real location is unchanged.”) and Start.
2. Tap **Start mock location**. Show the live chip “Mock location on”.
3. Press Home so PinMover backgrounds, then open PinMover Client. Show the received mocked coordinate while the service keeps running.
4. Pull down the notification shade. Show “PinMover is mocking location” and the Stop action for about 3 seconds.
5. Tap Stop in the notification. Show that the notification disappears.
6. Return to PinMover and show the idle sheet again.

Keep the video between 20 and 40 seconds. No game UI, no claim that detection is bypassed.

### `SYSTEM_ALERT_WINDOW`

Suggested declaration:

> PinMover uses display over other apps only for two user-enabled controls: a floating joystick that moves the mock pin, and a floating route-playback widget with pause, rewind, and fast-forward. The permission is requested only when the user turns those controls on. Denial leaves fixed-pin and route mocking usable. The overlays are not ads and do not collect data.

### Other permissions

| Permission | Play form? | Note |
| --- | --- | --- |
| `ACCESS_MOCK_LOCATION` | No. Signature marker. | Listing must still explain Developer options setup. |
| `POST_NOTIFICATIONS` | Runtime, not a sensitive location form. | Ongoing Stop notification. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_LOCATION` | Covered by the FGS declaration. | |
| `WAKE_LOCK` | Normal permission. | Held only while a session runs. |
| `INTERNET` | Normal permission. | Map tiles and Photon search. |
| `ACCESS_FINE_LOCATION` | Not requested. | |
| `ACCESS_BACKGROUND_LOCATION` | Not requested. | |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Not requested. | |

## News apps, COVID, financial, health, government

All No.

## Closed testing for new personal accounts

If the Play developer account is a personal account created after November 2023, production access requires a closed test with at least **12 testers opted in for 14 continuous days**. Plan that before promising a production date.

1. Upload the signed AAB from the `pinmover-1.0.1-release-aab` artifact to Internal testing first.
2. Promote to Closed testing and recruit 12 testers who stay opted in.
3. Testers install, complete setup, start a mock, and Stop.
4. After 14 days, apply for production if the Console still requires it.
5. Production still waits for [MANUAL_TEST.md](MANUAL_TEST.md) on a real Pixel, plus one aggressive OEM if available.

## Upload artifacts

From the Release workflow:

- `pinmover-1.0.1-release-aab` — Play upload
- `pinmover-1.0.1-release-apk` — sideload for the owner
- `pinmover-1.0.1-native-debug-symbols` — Play native crash symbols for versionCode 101
- `pinmover-1.0.1-play-listing` — listing text, graphics, screenshots, and the FGS demo video

Upload `pinmover-1.0.1-native-debug-symbols.zip` in Play Console under the 1.0.1 / versionCode 101 release as the native debug symbols file. The zip contains AGP `SYMBOL_TABLE` output plus MapLibre Android 13.9.0 OpenGL unstripped `libmaplibre.so` files, because the MapLibre AAR ships stripped prebuilts.

Expected upload-cert SHA-256:

`37:7C:71:AF:06:AD:3B:46:07:25:08:9E:86:8B:4F:AB:54:6B:6E:7D:D7:12:1C:4A:9F:58:C0:61:3C:95:90:B8`

Signing secrets stay in GitHub Actions. Do not commit the keystore.
