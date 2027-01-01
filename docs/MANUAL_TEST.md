# PinMover owner phone checklist

Run this on at least one real phone before Play production. Pixel is required. One aggressive OEM phone (Samsung, Xiaomi, or Oppo/OnePlus/Realme/Vivo) is strongly preferred.

Source: [RELIABILITY.md](RELIABILITY.md) section 17.2.

Record: date, phone model, Android version, OEM skin, and any failed line. A failed restore line blocks release.

## Setup

1. Install the release candidate.
2. Complete guided setup, including selecting PinMover as the mock location app.
3. Open a maps or GPS test app. Confirm it shows the mock coordinate. The mock flag may be visible; that is expected.

## Foreground and background

4. Start a fixed pin. Leave PinMover. Open another app that reads location. Confirm the mock stays put for 5 minutes.
5. Turn the screen off for 10 minutes. Unlock. Confirm the other app still shows the mock and PinMover still shows the session running.
6. Tap Stop in the notification. Confirm the other app returns to the real location within a few seconds.
7. Start again. Stop from the Quick Settings tile. Confirm the real location returns.
8. On Android 13+, deny notification permission. Start still works. Stop from inside PinMover restores the real location.

## Failure and restore

9. Start a session. Swipe PinMover from Recents if the OEM allows the service to die. Reopen PinMover. Either the session is still running, or the app says it stopped and the real location is back. The phone must not stay on the mock with PinMover showing Idle.
10. Start a session. Change Developer options to another mock app or to none. PinMover shows the recovery banner. After selecting PinMover again, Start works.
11. Revoke location permission while running. The session stops without a crash.
12. Reboot during a session. After unlock, mocking is off until you tap Start again.
13. Stop, then uninstall. If the phone stays on the last mock, note the device and Android version. About and the listing already tell users to Stop first.

## OEM

14. On Samsung, Xiaomi, Huawei, OnePlus, Oppo, Realme, or Vivo: run the 10-minute screen-off check with default battery settings. If it fails, apply that OEM's Keep running steps and repeat. Record both results.
15. Confirm Settings > Keep running matches the phone you tested.

## Routes and joystick

16. Play a short route with the screen off. Pause and resume from the notification. Stop restores the real location.
17. Enable the joystick, leave PinMover, move the overlay. Dismiss the overlay. The session stays consistent. Stop restores the real location.

## Work profile

18. If the phone has a work profile or secondary user, confirm setup says Developer options are unavailable there. If you do not have such a device, record this line as untested.
