# PinMover reliability spec

This is the engineering spec for keeping a user-started mock location alive in the foreground, in the background, with the screen off, and across process death, while always restoring the real location when the session ends. UI recovery copy lives in [DESIGN.md](DESIGN.md). Step acceptance lives in [PLAN.md](PLAN.md).

Official mechanisms only: Developer options mock location app, `LocationManager` test providers, and `FusedLocationProviderClient` mock mode. The mock flag stays visible. No root, no hidden flags, no hooks into other apps.

## 1. Baseline from step 2

The step 2 engine is the engine this spec extends. Later steps must fit that engine rather than replace it.

What step 2 already does:

- Feeds a fixed coordinate at 1 Hz to `gps` and `network` test providers, plus `fused` on API 31+, and to fused mock mode when Play services is present. Each tick builds one sample and pushes it to every installed path.
- Builds each fix with strictly increasing wall time and `elapsedRealtimeNanos`, accuracy 5 m, and the mock flag left visible.
- Runs a `location` foreground service started only from the in-app Start action. The 1 Hz loop stays inside that service.
- Uses `ACCESS_COARSE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, and `WAKE_LOCK`. No fine location, no background location, no `INTERNET`.
- Holds one partial wake lock tagged `pinmover:mock-session` while a session is starting or running, with a 10-minute timeout renewed from the tick loop.
- On Stop, disables fused mock mode whenever Play services is present, removes test providers, releases the wake lock, and clears the session record.
- Returns `START_NOT_STICKY`. The next cold start clears leftover test providers and fused mock mode if a session was marked active. Mocking does not auto-restart.
- Keeps live engine status in memory (`MockEngineStore`). A killed process forgets the in-memory running state, which is why launch cleanup exists.
- Treats notification denial as non-blocking.
- CI companion-client tests prove the mock in the foreground, after Home, with the screen off, and in forced Doze when the emulator accepts it.

Gaps this spec closes in later steps, mostly step 8:

- There is no full persisted session record with `starting` / `running` / `stopping`, so a killed process cannot resume the user-started session.
- Mid-session revoke UX, reboot messaging, work profile, and OEM battery killers are unhandled.
- CI does not yet prove standby bucket, process-death resume-or-restore, permission revoke, or the 3-minute screen-off soak.

## 2. Reliability goals

A session is reliable when all of the following hold:

1. After Start, a separate app reading `LocationManager` or fused location receives the mock coordinate and keeps receiving fresh timestamps.
2. The feed continues with the activity in the background and with the screen off.
3. The feed continues across a forced Doze idle on an emulator, within the limits in the test matrix.
4. Stop, notification Stop, tile Stop, revoke, and fatal engine errors all attempt to remove test providers and disable fused mock mode.
5. After any of those endings, the companion client observes a non-mock location or no location from PinMover's providers. The real provider path is usable again.
6. If the process dies, the next launch either resumes the user-started session or restores the real location. It never leaves a silent stuck mock.
7. Reboot does not auto-start mocking. The user starts again.

Snap-back means a client briefly or permanently sees the real location while PinMover still claims to be mocking. The engine prevents snap-back by pushing both the platform test providers and fused mock mode on the same tick, with monotonic timestamps.

## 3. Foreground service type and lifecycle

Keep the PR #2 type: `android:foregroundServiceType="location"`, with `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_LOCATION`.

Why location: the session is a user-started, long-running mock location feed. Play's location foreground-service examples are navigation and location sharing. PinMover's declaration must describe the actual use: a mock location session the user starts in the app, which client apps observe until the user stops it. Sources: [Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types), [Play FGS declaration](https://support.google.com/googleplay/android-developer/answer/13392821).

Lifecycle rules:

| API | Rule |
| --- | --- |
| 26–28 | Start with `startForegroundService`, call `startForeground` within the system timeout, show the ongoing notification. Channel already exists because minSdk is 26. |
| 29–33 | Pass `FOREGROUND_SERVICE_TYPE_LOCATION` into `startForeground`. Device location must be on. Coarse or fine location must be granted. |
| 31+ | Do not start the location foreground service from the background. Start it from a visible activity, or from a documented user action such as a notification action. A Quick Settings tile tap should open the activity if the service start is rejected. Sources: [Background FGS start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start). |
| 34+ | Declaring the type is mandatory. Creating a location foreground service from the background throws unless an exemption applies. While-in-use location does not allow a background start without `ACCESS_BACKGROUND_LOCATION`. PinMover does not request background location. Source: [FGS types required](https://developer.android.com/about/versions/14/changes/fgs-types-required). |
| 35+ | `dataSync` and `mediaProcessing` have a 6-hour timeout. `location` does not. Do not move the mock loop into a `dataSync` service. Still implement `onTimeout` defensively: if it is ever called, stop the session and restore providers. Source: [FGS timeouts](https://developer.android.com/develop/background-work/services/fgs/timeout). |
| 36 | Jobs started from a foreground service obey job quotas. Keep the 1 Hz loop inside the location service. Do not schedule the mock tick with `JobScheduler` or WorkManager. Source: [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-all), [FGS changes](https://developer.android.com/develop/background-work/services/fgs/changes). |
| 37 | `targetSdk` stays 36 unless Play requires otherwise. If the app later targets 37, re-read location-permission policy before adding fine location. Android 17 also adds memory limits; a leaking map or engine can be killed. Source: [Android 17 behavior changes](https://developer.android.com/about/versions/17/behavior-changes-all). |

Start sequence:

1. User taps Start while the activity is visible.
2. Persist the session record as `starting` before calling `startForegroundService`.
3. Service calls `startForeground` immediately, before provider setup.
4. Engine installs providers and pushes the first fix.
5. Persist `running`.
6. Acquire the wake lock described below.

Stop sequence:

1. Persist `stopping`.
2. Stop the tick loop.
3. Disable fused mock mode, then remove test providers. Order matters: fused mock mode is device-global for FLP clients. Google documents that mock mode affects all fused clients and must be set back to false. Source: [FusedLocationProviderClient](https://developers.google.com/android/reference/com/google/android/gms/location/FusedLocationProviderClient).
4. Release the wake lock.
5. Persist `idle` and clear the active session.
6. Remove the notification and `stopSelf`.

`onDestroy` repeats provider cleanup if the session is still marked active. Cleanup must be idempotent.

Do not use `START_STICKY` alone. A sticky restart with a null intent is allowed only when the persisted session says the user started a session and did not stop it. On that restart, call `startForeground` immediately, then resume. If resume fails, run cleanup and stop. If the persisted session is idle, cleanup leftovers and stop. This is the process-death contract in section 8.

## 4. Update cadence and timestamps

Keep 1 Hz as the default for a fixed pin, matching PR #2. Route playback may tick at 1 Hz and interpolate position from elapsed realtime so speed stays correct even if a tick is late.

Every fix must set:

- `time` = `System.currentTimeMillis()`, strictly increasing across ticks
- `elapsedRealtimeNanos` = `SystemClock.elapsedRealtimeNanos()`, strictly increasing across ticks
- latitude, longitude, accuracy, and the other fields PR #2 already sets

`LocationManager.setTestProviderLocation` rejects an incomplete location. Fused mock mode expects monotonic timestamps. Sources: [LocationManager](https://developer.android.com/reference/android/location/LocationManager), [FusedLocationProviderClient.setMockLocation](https://developers.google.com/android/reference/com/google/android/gms/location/FusedLocationProviderClient).

Schedule on elapsed realtime, as PR #2's `MockUpdateSchedule` already does. If a tick runs late, emit immediately and schedule the next tick from the new emit time. Do not burst a backlog of missed ticks.

If a client still snaps back at 1 Hz on a real device, the reliability step may raise the fixed-pin rate to 2 Hz. Do not exceed 5 Hz. Record the chosen rate in `PLAN.md` if it changes.

Wall-clock jumps must not stall the feed. Elapsed realtime is the scheduling clock. If the user changes wall time, the next sample still advances `time` from `currentTimeMillis` and advances elapsed realtime from the monotonic clock.

## 5. Feeding test providers and fused mock mode together

Each tick:

1. Build one sample.
2. Push that sample to every installed test provider.
3. If fused mock mode is active, push the same sample through `setMockLocation`.

If fused push fails, log it, retry fused mock mode on the next tick, and keep the platform providers running. Surface a degraded status in the app: platform mock is live, fused mock failed. Do not stop the whole session on a single fused failure.

If a test provider push throws `SecurityException`, the mock-app grant is gone. Stop and restore. See section 9.

API 29 has no platform `fused` provider. Fused coverage there is Play services mock mode only, which is what PR #2 already does.

Clients that read only GPS, only network, only platform fused, or only `FusedLocationProviderClient` must all see the mock while the session is healthy. The companion `:locationclient` tests should keep asserting more than one of those paths.

## 6. Wake lock policy

A location foreground service keeps the process important, and it does not by itself keep the CPU running for a one-second mock loop after the screen turns off. Doze can ignore wake locks for apps that are not exempt, and it suspends network. Sources: [Doze and App Standby](https://developer.android.com/training/monitoring-device-state/doze-standby).

Policy:

- `WAKE_LOCK` is a normal permission, not a runtime prompt. Step 2 adds it because the owner required screen-off and Doze proof on the engine PR.
- While a session is `running` or `starting`, hold one partial wake lock tagged `pinmover:mock-session`.
- Release it in every stop, failure, revoke, and `onDestroy` path.
- Use a timeout as a safety net, for example 10 minutes, and renew it from the tick loop while the session remains running. A leaked lock must not last forever if the service dies uncleanly.
- Do not hold the wake lock while idle.
- Do not use a screen wake lock. The screen may stay off.

The Doze test in section 14 decides whether the wake lock plus foreground service is enough on the emulator. If forced idle still stops the feed, record the result and use the battery-settings guidance in section 7. Do not silently add a Play-restricted exemption request.

## 7. Battery optimization exemption UX and Play limits

Google Play prohibits apps from requesting direct exemption from Doze and App Standby unless the core function is adversely affected and the documented acceptable cases apply. The direct request is `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, which needs the `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permission. Most apps should instead send the user to the system battery-optimization list with `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`. Source: [Doze and App Standby](https://developer.android.com/training/monitoring-device-state/doze-standby).

PinMover policy:

- Do **not** declare `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` in v1.
- Settings > Keep running explains that some phones stop background sessions, and offers **Open battery settings**.
- The button launches `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` when available, otherwise the app battery settings page.
- Copy tells the user to allow unrestricted battery use for PinMover if the mock stops when the screen is off.
- OEM-specific steps are listed in section 13 and in the owner checklist. The app may show the steps for the current manufacturer. It must not claim it can change those OEM settings itself.
- If emulator and device tests later prove that Doze breaks the core mock session even with a location foreground service and wake lock, the owner may approve a Play declaration for the direct exemption request. That is an owner decision, not a default.

## 8. Process death and restore

Persist a small session record in app-private storage, not in memory only:

- state: `idle`, `starting`, `running`, `stopping`
- mode: fixed, route, joystick
- coordinate or route progress
- fused mock expected flag
- started-at elapsed realtime

On process start, before the first frame:

1. Read the record.
2. If state is `idle`, still run best-effort cleanup in case providers survived. Cleanup failure is ignored when the mock app op is gone.
3. If state is `running` or `starting`, and this launch was not a user Stop, resume the foreground service from the visible launch path when the activity is opening. If the system restarted the service, resume there.
4. If resume cannot start because the activity is not visible and no allowed restart path exists, cleanup providers, mark the session interrupted, and show "Mock location stopped because PinMover was closed. Real location was restored."
5. If cleanup cannot run because PinMover is no longer the mock app, show the mock-app recovery banner. The leftover mock ends when the user selects PinMover again and taps Restore, or when the user selects no mock app and the system drops the test providers. Document both paths in the UI.

`START_STICKY` is appropriate only with this persisted record. A sticky restart must not invent a new session.

Notification Stop uses a `PendingIntent` that the running service can handle. After process death, the notification may be gone; the next launch cleanup is the backstop.

## 9. Revoked mock-app selection or permissions mid-session

Check on each tick, and also when the activity resumes:

| Change | Engine | UI |
| --- | --- | --- |
| Mock location app op no longer allowed | Stop ticks. Best-effort fused `setMockMode(false)`. Provider removal may throw; ignore that throw after the fused cleanup attempt. Persist idle. | Blocked banner, Open Developer options. |
| Coarse location revoked | Location foreground service can no longer legally run. Stop and restore if the mock app op still allows it. | Permission recovery. |
| Device location turned off | Stop and restore. A location foreground service requires location to be enabled. | Banner, Open location settings. |
| Notification permission revoked | Session continues. | Settings note only. |

PR #2 already maps `SecurityException` during start or tick to a blocked mock-app state. Keep that, and add the persisted-session cleanup so a revoke cannot leave the UI saying Idle while providers remain.

## 10. Reboot

Do not auto-start mocking after reboot. Reasons:

- A location foreground service started from the background needs an exemption. `BOOT_COMPLETED` is a background-start exemption for some service types, and location still has while-in-use limits. PinMover does not hold background location.
- Mocking is a user-started session. Restarting it without a tap would surprise the user and weaken the Play foreground-service story.

On boot, test providers do not survive as an active PinMover session. The persisted record must be treated as interrupted. The next app launch shows that the previous session ended and that the real location is in use. No `RECEIVE_BOOT_COMPLETED` permission is required for v1.

If a future Android version leaves mock state across reboot, launch cleanup still runs.

## 11. Android 14, 15, and 16 restrictions and timeouts

Already covered in section 3. Additional product rules:

- The Play Console foreground-service declaration and demo video are release work. The video shows the user entering or picking a coordinate and tapping Start, then the ongoing notification.
- Location permission declaration covers coarse location only, unless a later step proves fine location is required. PinMover does not read or upload device location. Play still treats `ACCESS_COARSE_LOCATION` as a location permission. Sources: [Sensitive permissions](https://support.google.com/googleplay/android-developer/answer/16558241), [minimum scope](https://support.google.com/googleplay/android-developer/answer/17033915).
- Android 15's six-hour timeout does not apply to `location`. A mock session may last longer than six hours. The soak test must exceed a short demo and still be practical; see section 14.
- Android 16 job quotas are a reason to keep ticks inside the service.
- `POST_NOTIFICATIONS` denial does not block `startForeground`. The service still posts its notification; on API 33+ the user may not see it in the drawer. The system Task Manager can still show the foreground service. Source: [Notification runtime permission](https://developer.android.com/develop/ui/views/notifications/notification-permission).

## 12. Notification permission denied

- Request the permission during setup, after the rationale, on API 33+.
- If denied, Start still works.
- The Map screen shows a one-time note: Stop is in the app; the notification may be hidden.
- The Quick Settings tile remains a Stop path once step 7 ships.
- Do not repeatedly prompt. If the user later enables notifications in system settings, the next session shows the notification normally.

## 13. OEM battery management

Stock Android behavior is not enough. Vendor killers are documented by the community at [Don't kill my app](https://dontkillmyapp.com/). Settings paths move between OS versions; the in-app guide should name the goal, not a single frozen menu path.

| OEM | What usually stops a mock session | What the user can try |
| --- | --- | --- |
| Samsung / One UI | Sleeping apps, deep sleeping apps, "put unused apps to sleep", battery restrictions. Samsung has also restricted wake locks for some foreground services; One UI 6 notes say properly built foreground services targeting Android 14 should run, and device tests still matter. [Samsung](https://dontkillmyapp.com/samsung) | App battery: Unrestricted. Remove PinMover from Sleeping and Deep sleeping. Turn off Put unused apps to sleep if sessions die after a few days. |
| Xiaomi / HyperOS and MIUI | Autostart off, battery saver, recents swipe kills. [Xiaomi](https://dontkillmyapp.com/xiaomi) | Enable Autostart. Battery saver: No restrictions. Lock PinMover in Recents. |
| Huawei | App launch managed automatically, background activity blocked. [Don't kill my app](https://dontkillmyapp.com/) | Manage app launch manually: auto-launch, secondary launch, run in background. |
| OnePlus / Oppo / Realme | Battery optimization, auto-launch off, background freeze. | Allow auto-launch and background activity. Don't optimize battery. Disable sleep standby optimization if sessions die overnight. |
| Vivo | Autostart off, background power limits. | Enable Autostart and allow high background power consumption. Lock in Recents. |
| Pixel | Closest to AOSP. Doze and App Standby still apply. | Usually no extra OEM step. If the screen-off soak fails, check unrestricted battery use. |

The app detects `Build.MANUFACTURER` and shows the matching short guide. Unknown manufacturers see the stock battery-settings button only.

## 14. Multiple users and work profiles

Developer options and mock-location selection belong to the admin user on stock Android. A work profile often has debugging features disallowed, including by default on newer managed profiles. Mock location selected by the owner user can apply at the device location level, which is platform behavior PinMover does not control.

Product rules:

- If the current user cannot open Developer options, setup says so and stops offering a dead intent.
- PinMover does not try to mock only inside a work profile or hide the mock from the personal profile.
- Instrumented tests run as the primary user on CI emulators.
- Manual checklist includes one work-profile or secondary-user observation if the owner has such a device. If not, record it as untested.

## 15. Cleanup guarantee

The real location comes back when PinMover:

1. Stops the tick loop.
2. Calls fused `setMockMode(false)` whenever Play services is present, even if this process did not think fused mode was active. PR #2 already does a best-effort disable on stop.
3. Disables and removes each test provider it installed.
4. Releases the wake lock.
5. Clears the persisted session.

Call this cleanup from: user Stop, notification Stop, tile Stop, revoke, permission loss, engine failure, `onDestroy`, failed resume, and cold start when the persisted state is not a live session.

Uninstall is outside the app's control. Setup and About tell the user to Stop before uninstalling. That matches the stuck-location warning on Lexa's listing.

A debug-only Restore action may exist for tests. The shipping Stop path is the user-facing guarantee.

## 16. Permissions added after step 2

Add a permission only in the step that needs it.

| Permission | Step | Why |
| --- | --- | --- |
| `INTERNET` | 4, map and search | Tiles and Photon. Mocking still works without a network. |
| `ACCESS_NETWORK_STATE` | 4, only if the map fallback needs it | Optional. Prefer a tile-failure callback over a new permission. |
| `SYSTEM_ALERT_WINDOW` | 7, joystick | Overlay. Requested only when the user enables the joystick. Play treats overlay as special access; the listing must describe the joystick. Sources: [Special permissions](https://developer.android.com/training/permissions/requesting-special), [sensitive permissions](https://support.google.com/googleplay/android-developer/answer/16558241). |
| `WAKE_LOCK` | 2, location engine | Partial wake lock during a running session. Added with the engine so screen-off and Doze ticks keep running. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Not in v1 | Play-restricted. See section 7. |
| `ACCESS_FINE_LOCATION` | Not planned | Coarse remains the minimum unless a later feature must read precise device location. |
| `ACCESS_BACKGROUND_LOCATION` | Not planned | The session starts from the foreground and continues in the location foreground service. |
| `RECEIVE_BOOT_COMPLETED` | Not planned | No auto-start after reboot. |

## 17. Test matrix

### 17.1 Automated in CI

CI today runs Google APIs emulators on API 29 and API 36. Keep those jobs. API 37 images exist in the SDK under minor-version package names such as `system-images;android-37.0;google_apis;x86_64` or a 16 KB page-size variant. `PLAN.md` currently leaves API 37 out because boot on GitHub-hosted runners is unproven. The reliability step adds an API 37 instrumented job only after a runner actually boots that image. Until then, API 37 stays a manual or follow-up check.

Every PR still runs lint, unit tests, and assemble. Reliability instrumented tests join CI when the reliability step lands. They must be deterministic and finish inside the existing emulator job timeout, or the workflow timeout must be raised in that same PR.

| Test | APIs | How | Pass rule |
| --- | --- | --- | --- |
| Companion client sees mock, then restore after Stop | 29, 36, and 37 if the job exists | Existing `:locationclient` flow. `adb shell appops set io.github.vkrv.pinmover android:mock_location allow` | Mock observed, then a non-mock fix or provider restore after Stop. |
| Screen off | same | Start mock. `adb shell input keyevent KEYCODE_SLEEP`. Wait 60 s. Client samples again. `adb shell input keyevent KEYCODE_WAKEUP`. | Fresh mock timestamps continue while the screen is off. |
| Doze | same | `adb shell dumpsys battery unplug`. `adb shell dumpsys deviceidle force-idle`. Wait 60 s. Sample. `adb shell dumpsys deviceidle unforce`. `adb shell dumpsys battery reset`. Source: [Doze testing](https://developer.android.com/training/monitoring-device-state/doze-standby). | Mock timestamps still advance during force-idle, or the test fails and the wake-lock / exemption decision is revisited. |
| App Standby bucket | 29+ where the command exists | `adb shell am set-standby-bucket io.github.vkrv.pinmover rare` and also `restricted`. Sample. Then `adb shell am set-standby-bucket io.github.vkrv.pinmover active`. | A running foreground session keeps feeding. |
| Inactive standby | same | `adb shell dumpsys battery unplug`. `adb shell am set-inactive io.github.vkrv.pinmover true`. Sample. Then set inactive false. | Running session keeps feeding. |
| Process death | same | Start mock. `adb shell am crash io.github.vkrv.pinmover` or `adb shell run-as` is unnecessary if crash works. Relaunch the app. | Either the session resumes and the client still sees the mock, or cleanup restored the real location and the UI says the session stopped. A stuck mock with UI Idle fails. |
| Low memory | same | `adb shell am send-trim-memory io.github.vkrv.pinmover RUNNING_CRITICAL`. On API 37, also note memory-limiter kills if they appear. | Session survives trim, or restores cleanly. |
| Mock app revoked | same | Start mock. `adb shell appops set io.github.vkrv.pinmover android:mock_location deny`. | Session stops. UI shows recovery. Re-allow the app op and confirm Start works again. |
| Location permission revoked | same | `adb shell pm revoke io.github.vkrv.pinmover android.permission.ACCESS_COARSE_LOCATION` while running. | Service stops. No crash loop. |
| Notification permission denied | 33+ | `adb shell pm revoke io.github.vkrv.pinmover android.permission.POST_NOTIFICATIONS`. Start from the UI. | Session runs. Stop from the app restores location. |
| Reboot | optional in CI, required manually | `adb reboot` after a session, wait for boot. | Mocking is off. App launch does not auto-start. |

CI soak: after Start, screen off, hold for **3 minutes**, sampling the companion client at least every 15 seconds. A longer soak does not belong on every pull request.

Nightly or pre-release soak, not required on every PR: **30 minutes** screen-off on API 36, then Stop and restore.

Unit tests cover session-record restore decisions, cleanup ordering, timestamp monotonicity, and tick scheduling after a late wake.

### 17.2 Manual phone checklist for the owner

Run this on at least one real phone before Play production. Pixel is the baseline. If possible, also run it on one aggressive OEM phone: Samsung, Xiaomi, or Oppo/OnePlus/Realme/Vivo.

Setup:

- [ ] Install the release candidate.
- [ ] Complete guided setup, including selecting PinMover as the mock location app.
- [ ] Confirm a maps or GPS test app shows the mock coordinate. The mock flag may be visible to that app; that is expected.

Foreground and background:

- [ ] Start a fixed pin. Leave PinMover. Open another app that reads location. The mock stays put for 5 minutes.
- [ ] Turn the screen off for 10 minutes. Unlock. The other app still shows the mock, and PinMover still shows the session running.
- [ ] Tap Stop in the notification. The other app returns to the real location within a few seconds.
- [ ] Start again. Stop from the Quick Settings tile, once the tile exists. Real location returns.
- [ ] Deny notification permission on Android 13+. Start still works. Stop from inside PinMover restores the real location.

Failure and restore:

- [ ] Start a session. Swipe PinMover from Recents if the OEM allows the service to die. Reopen PinMover. Either the session is still running, or the app says it stopped and the real location is back. The phone is not stuck on the mock with PinMover showing Idle.
- [ ] Start a session. Change Developer options to another mock app or to none. PinMover shows the recovery banner. After selecting PinMover again, Start works.
- [ ] Revoke location permission while running. The session stops without a crash.
- [ ] Reboot during a session. After unlock, mocking is off until you tap Start again.
- [ ] Stop, then uninstall. If the phone stays on the last mock, note the device and Android version. The listing and About text already tell users to Stop first.

OEM:

- [ ] On Samsung, Xiaomi, Huawei, OnePlus, Oppo, Realme, or Vivo: run the 10-minute screen-off check with default battery settings. If it fails, apply that OEM's Keep running steps and repeat. Record both results.
- [ ] Confirm the in-app Keep running page matches the phone you tested.

Routes and joystick, once those steps exist:

- [ ] Play a short route with the screen off. Pause and resume from the notification. Stop restores the real location.
- [ ] Enable the joystick, leave PinMover, move the overlay. Dismiss the overlay. The session stays consistent. Stop restores the real location.

Sign-off: date, phone model, Android version, OEM skin, and any failed line. A failed restore line blocks release.

## 18. Sources

- [Configure on-device developer options](https://developer.android.com/studio/debug/dev-options) — Select mock location app.
- [LocationManager](https://developer.android.com/reference/android/location/LocationManager) — test providers, `SecurityException` when the mock app op is not allowed, incomplete locations rejected.
- [FusedLocationProviderClient](https://developers.google.com/android/reference/com/google/android/gms/location/FusedLocationProviderClient) — `setMockMode`, `setMockLocation`, monotonic timestamps, mock flag visible, mock mode is global to fused clients.
- [Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [Background foreground-service start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)
- [Android 14 foreground service types](https://developer.android.com/about/versions/14/changes/fgs-types-required)
- [Foreground service timeouts](https://developer.android.com/develop/background-work/services/fgs/timeout)
- [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-all)
- [Android 17 behavior changes](https://developer.android.com/about/versions/17/behavior-changes-all)
- [Doze and App Standby](https://developer.android.com/training/monitoring-device-state/doze-standby)
- [Notification runtime permission](https://developer.android.com/develop/ui/views/notifications/notification-permission)
- [Play foreground service declaration](https://support.google.com/googleplay/android-developer/answer/13392821)
- [Play sensitive permissions](https://support.google.com/googleplay/android-developer/answer/16558241)
- [Don't kill my app](https://dontkillmyapp.com/)
