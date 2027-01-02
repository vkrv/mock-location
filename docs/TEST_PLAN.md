# PinMover 1.0.2 testing and polish plan

> **Owner direction (Jan 2, 2027):** the current design looks poor and outdated, including the map colors. The redesign (Apexmatic-inspired, modern, premium) is the top priority, including a new modern map style (no API key; e.g. OpenFreeMap vector styles based on OSM, with light and dark variants matched to the theme). Every tiny design detail matters. Reference material from Apexmatic (source vkrv/harshy, apps/lab) is in docs/design-ref/apexmatic/.

# PinMover 1.0.2: testing, fixes, and polish plan

Written Saturday, Jan 2, 2027 (UTC+2). This is a plan only: no code was changed and no PR was opened.

Inputs:
- Repo \`vkrv/mock-location\`, main at \`0c34caa\` (1.0.1, versionCode 101).
- Docs: README, AGENTS.md, docs/DESIGN.md, docs/RELIABILITY.md, docs/MANUAL_TEST.md, docs/PLAN.md, docs/PLAY_CONSOLE.md.
- The audit at \`/workspace/pinmover-audit/AUDIT.md\`.
- The Play screenshots in \`/workspace/pinmover-release/phoneScreenshots/\`.
- The CI design-QA artifacts from the latest main CI run (53238029240), saved in \`/workspace/pinmover-plan/ci-shots/\`.
- Apexmatic: source repo \`vkrv/harshy\` (\`apps/lab\`, Expo/React Native), https://apexmatic.rzr2.com, and the Play listing for \`com.rzr2.signumb\`. Assets are saved in \`/workspace/pinmover-plan/apexmatic/\`.

---

## 0. Where things stand (what is already covered)

**CI on every PR** (\`.github/workflows/ci.yml\`):
- \`lintDebug\`, \`lintRelease\`, \`testDebugUnitTest\`, and the debug, release, bundle and qa assemblies.
- A release permission check (\`check-release-permissions.sh\`, which guards against fine location).
- Instrumented tests on Google APIs emulators at **API 29, 36 and 37.0**.
- Minified \`qa\` proofs on API 36.
- Play listing captures on API 36.
- A nightly 30-minute screen-off soak on API 36.

**Unit tests** (JVM plus Robolectric 4.18.1 for the Room repositories and migrations):
- Domain: coordinate parsing, entry and formatting; GPX parsing; route geometry; history policy; joystick motion; Photon mapping; setup evaluation; speed formatting; map endpoints.
- Engine: state machine, location factory, update schedule, notification copy, playback controller, widget mapper, cleanup order, session health, record codec, restore policy, tile action.
- Overlay snap, search controller, OEM keep-running, developer-options guide, start permissions.
- Theme: dark surface floor, stop colors, dark map style.

**Instrumented tests:**
- \`:app\`: first screen, invalid coordinates, coordinate entry then Start updates GPS, offline map fallback, favorites persistence, favorite selects pin, overlay rationale, tile toggle, and setup checks (welcome, developer options off, mock app granted on resume, revoked mock app banner, device location off, notifications allowed, Not now).
- \`:locationclient\` (a separate app that reads the location): mock then Stop restores; start from a favorite; route playback moves, holds, seeks and restores; widget and notification pause, rewind and fast-forward; joystick drag; standby rare, restricted and inactive; process death by crash and by kill; trim memory; mock-app revoke; screen-off soak; minified launch.
- \`:setupcheck\`: location permission revoked mid-session; notification permission denied; revoked location shows recovery; granting again restores Start; revoked notifications is only a warning.

**Design-QA screenshots:** about 40 screens per API, each in light, dark and font scale 2.0, on API 29, 36 and 37. There is also a "compact" set on API 36. That set is 1080x2400 at density 420, which is about 411 dp wide, so it is a normal phone, not a small one. A pixel check asserts that light captures are light and dark captures are dark.

**Gaps found (these drive the pieces below):**
1. **No Compose UI tests on the JVM.** Robolectric is used only for Room. Screen states (empty, error, loading, 200% font, RTL) are checked only by eyeballing screenshots.
2. **No API 26–28 coverage.** minSdk is 26, but the lowest emulator in CI is API 29.
3. **No landscape, rotation, RTL, small-width, tablet or large-font-plus-small-screen captures.**
4. **No airplane-mode or no-network tests** for search or map tiles beyond the fake offline map host.
5. **GPX export does not exist.** The app only imports GPX (\`OpenDocument\`). Export is a possible new feature, not a fix. It needs Vadim's decision (see Open decisions).
6. **No accessibility automation:** no TalkBack checks, no touch-target or contrast assertions.
7. Real-phone behavior (OEM battery killers, reboot) is only in the manual checklist.

**Visual and UX issues seen in the current screenshots (to confirm and fix in the pieces):**
- **V1. Dynamic color is on by default**, so the Play screenshots show a lavender/indigo Material You palette. The teal brand (\`#0F6E6B\`) appears only on the pin marker. The brand identity is lost on API 31+.
- **V2. The joystick overlay covers the pin sheet** in Play screenshot \`07-joystick.png\`. It hides "Selected pin", the place name and part of the coordinate, and sits on top of the sheet's controls.
- **V3. Search result subtitle repeats itself:** "5 Avenue Anatole France, Avenue Anatole France, Paris," (Play \`03-search.png\`). This looks like a Photon mapping duplicate.
- **V4. The playback notification has an unexplained fourth action icon**, a small square after fast-forward (\`notification-playback-redesign-*.png\`). It needs a label and a content description, or it should be removed.
- **V5. The Routes "New route" FAB is icon-only**, with no label. Check its content description.
- **V6. Setup step 2 has a large empty area** between the status chip and the bottom buttons (Play \`02-setup.png\`).
- **V7. Route editor:** the disabled "Start route" and "Save" buttons are very low-contrast grey on grey. Save sits close to the gesture bar; check the bottom inset.
- **V8. GPX import error** is plain text with a Dismiss button, not a designed error state.
- **V9. Places and Routes are sparse**, with large empty regions and plain rows.
- **V10. Settings at 200% font** switches to a rail, and the rail labels are small and cramped. The "Display over other apps" row shows status text; check that it offers a clear action to grant the permission.
- **V11. The joystick collapse and close buttons** are small pills above the pad. Check that they meet the 48 dp target.
- **V12. Two controls are duplicated during route playback:** the floating widget and the in-app playback sheet show the same transport controls (Play \`05-route-playback.png\`). This is acceptable, but the layout is crowded on small screens.

---

## 1. Apexmatic style brief

### 1.1 Sources and confidence
- **Confirmed from code:** \`apps/lab/src/theme.ts\`, \`appearance.ts\`, \`haptics.ts\`, and \`docs/architecture/design-system.md\` in \`vkrv/harshy\`. The site CSS \`apps/www/src/style.css\` repeats the same tokens.
- **Confirmed visually:** the 5 Play screenshots (\`play-screenshot-1..5.png\`), the icon, the feature graphic and the site OG image.
- **Not confirmed:** exact per-style line heights. There is no central type-style table; sizes come from \`type\` in \`theme.ts\`, and weights are set per component.

### 1.2 Character
The design doc calls it "Dark Revolut-inspired". It is a near-black canvas with a subtle asphalt texture that fades to true black in the lower half. It uses oversized bold numerals, dark grey translucent "glass" panels, hairline separators, white primary pills, and a floating rounded tab pill. Accents are vivid: electric lemongrass for Start and positive, lava orange for Stop. Motion is springy, with a press scale. Named haptics are used.

### 1.3 Color (hex, from \`theme.ts\`)
| Token | Value | Use |
| --- | --- | --- |
| bg | \`#000000\` | Canvas, splash, icon background |
| card | \`rgba(28,28,30,0.78)\` | Tappable panels |
| cardDisplay | \`rgba(0,0,0,0.32)\` | Read-only panels |
| cardOpaque | \`#1C1C1E\` | Menus and dialogs |
| cardAlt | \`#2C2C2E\` | Nested wells, unselected actions, stepper buttons |
| line | \`rgba(255,255,255,0.08)\` | Hairline separators |
| text | \`#FFFFFF\` | Primary text |
| muted | \`#8E8E93\` | Labels, kickers, secondary text |
| cta / onCta | \`#FFFFFF\` / \`#000000\` | Primary pills other than Start/Stop |
| accent | \`#0666EB\` | Brand blue (logo ring) |
| lemongrass | \`#D4FF32\`, gradient \`#F6FF78 → #D4FF32 → #7BC800\` at 160° | Start ring and label, positive |
| lava | \`#FF4F12\`, gradient \`#FFB056 → #FF4F12 → #D41000\` | Stop |
| success | \`#32D74B\` | Live, good score |
| warn | \`#FF9F0A\` | Warnings |
| danger | \`#FF453A\` | Destructive |
| info | \`#0A84FF\` | Informational |
| tabBar | \`rgba(28,28,30,0.96)\` | Floating nav pill |
| tabSelected | \`rgba(255,255,255,0.10)\` | Sliding selection bubble |
| tabRim | \`rgba(255,255,255,0.14)\` | 1 px capsule outline |
| tabMuted | \`rgba(255,255,255,0.55)\` | Unselected tab icon and label |
| dialogScrim | \`rgba(196,200,208,0.55)\` | Light grey dialog scrim |
| toggle off track | \`#3A3A3C\` | Custom switch |

Panels carry a quiet sheen: the top is lightened by mixing 3% white, mostly vertically.

### 1.4 Typography
- **Family:** the system font (SF on iOS, Roboto on Android). The site uses the system stack. No custom font is bundled.
- **Sizes (\`type\`):** kicker 13, caption 13, body 15, title 17, section 20, display 34 (large page titles), hero 64 (score numerals, tight tracking, tabular figures).
- **Weights in use:** mostly 600 and 700; 800 and 900 appear on hero numbers.
- **Numerals:** tabular figures are used widely (24 uses of \`tabular-nums\`).
- **Hierarchy:** large bold titles, muted small labels above values, and big confident numbers.

### 1.5 Shape, spacing, components
- **Radii:** sm 12, md 16, lg 22 (cards), pill 999 (buttons, chips, tab bar, segmented pills), well 32.
- **Spacing:** xs 8, sm 12, md 20, lg 24, xl 32.
- **Bottom nav:** a floating capsule inset 16 from the sides, 62 tall (52 when compact). It has a 1 px rim and one sliding selection bubble. The selected item is white and the others are 55% white.
- **Segmented pills** (Events/Speed/Road, Week/Month/Total) use the same sliding bubble.
- **Top chrome:** circular 44 px back and help buttons on glass.
- **Cards:** no heavy borders; groups sit in one card with hairline row dividers.
- **Dialogs:** a custom confirm dialog with a light scrim and side-by-side Cancel and action buttons. The system alert is not used.
- **Toggles:** a custom pill switch, 52×32.
- **Steppers:** round −/+ buttons in \`cardAlt\` wells.
- **Scrollbars:** hidden.

### 1.6 Motion
- **Durations:** instant 80, fast 160, base 240, slow 420 ms. Long morphs run 1400 and 1440 ms.
- **Press:** scales to 0.96 with a spring (damping 18, stiffness 260, mass 0.8).
- **Screen enter:** fade plus a 12 px rise.
- **Sliding indicators:** glide spring (damping 22, stiffness 200, mass 0.9).
- **Dialogs:** start at scale 0.92.
- **Site easing:** enter \`cubic-bezier(0.16,1,0.3,1)\`, morph \`cubic-bezier(0.22,0.82,0.18,1)\`.
- **Reduced motion:** respected.

### 1.7 Haptics (named roles, fired only on user actions)
| Role | Feedback | Used for |
| --- | --- | --- |
| tap | light impact | Default press |
| select | selection | Tab and option changes |
| commit | medium impact | Start, Save |
| success | success notification | Completed outcomes |
| warn | warning notification | Risky confirmations |
| error | error notification | Failures |
| destroy | heavy impact | Confirmed delete |

Haptics fire on a completed press, not on press-in, so scrolling does not buzz.

### 1.8 Dark and light
- **Dark only.** \`app.json\` sets \`userInterfaceStyle: "dark"\` and \`backgroundColor: "#000000"\`. The site sets \`color-scheme: dark\`.
- "Appearance" in Apexmatic means choosing a background texture (Asphalt, Grid, Rubber, Carbon, Drops, Aurora), not light versus dark.
- **There is no Apexmatic light palette to copy.** A PinMover light theme has to be derived (see 1.10).

### 1.9 Iconography and brand
- The mark is a thick blue ring (\`#0666EB\`) with a white keystone at about 1 o'clock, on black. It is flat, with no glow.
- UI icons are simple line glyphs (home, clock, person, gear). Selected action wells use solid fills with white icons.

### 1.10 Tone of copy
Short, plain, confident and privacy-first. Examples: "Your trips stay on your phone." Sentences are factual, with units shown and no jokes or exclamation marks. Section labels are one word ("Appearance", "Thresholds"). This already matches PinMover's plain tone.

### 1.11 What changes in PinMover (inspired by Apexmatic, not a copy)

Keep PinMover's own identity: the teal pin, the sand and ink neutrals, and the map-first layout. Borrow Apexmatic's discipline: a calm dark canvas, bold tabular numerals, pill controls, a floating nav pill, hairlines, press feedback and named haptics.

1. **Brand color stays stable.** Make dynamic color **off by default**, or keep it as an opt-in in Settings. The Play screenshots and the icon should show the same teal brand. This fixes V1. Vadim should confirm (Open decisions).
2. **Dark theme moves toward Apexmatic's calm near-black.** Use a neutral near-black base derived from Apexmatic's \`#000000\`/\`#1C1C1E\`/\`#2C2C2E\` family, instead of the current blue-grey \`#1B2428\`. Do not use pure black behind the map. Proposed values, to be checked for contrast in the theme piece:
   - background \`#0B0B0C\`
   - cards \`#1C1C1E\`
   - raised \`#2C2C2E\`
   - hairline white at 8%
   - muted text \`#8E8E93\` (about 6:1 on \`#0B0B0C\`)
   
   These are proposals, not Apexmatic values for PinMover.
3. **Light theme stays, restyled to match.** Keep the sand \`#F4F1EA\` base or move to a cleaner neutral. Use white or near-white cards, hairline separators at black 8%, and muted \`#6B6B70\`-type secondary text. Light is PinMover's own, because Apexmatic has none.
4. **Accent roles, mapped not copied:**
   - Start = PinMover teal (brand), as a solid pill. Optionally a subtle ring treatment echoing Apexmatic's ring motif.
   - Stop = keep a clearly distinct Stop color. Today it is red via the error roles. Do not adopt lava \`#FF4F12\` unless Vadim wants it.
   - Live/"Mock location on" = a success green chip. Apexmatic uses \`#32D74B\` on dark; pick a darker green for light backgrounds so it passes contrast.
5. **Numerals:** show the coordinate, speed and distance remaining in large, bold, tabular figures, like Apexmatic's hero numbers, scaled down for a sheet (for example titleLarge emphasized, already tabular).
6. **Shapes:** move cards and sheets toward radius 22 (Apexmatic lg) or keep 28. Pills for all buttons, chips and the nav. Pick one radius scale and apply it everywhere.
7. **Navigation:** turn the full-width bottom bar into a **floating pill** inset from the edges, with a sliding selection indicator, in the Apexmatic manner. On the map it floats over the map. Keep the rail on medium and expanded widths.
8. **Controls:** segmented pills with a sliding bubble for Walk/Cycle/Drive, Metric/Imperial, and Favorites/History. Custom pill switches like Apexmatic's 52×32 toggle, if they still meet the 48 dp target.
9. **Motion:** add a press scale (about 0.96) on buttons, cards and rows; a fade plus rise on screen changes; sliding indicators. Use durations around 160/240/420 ms. Respect reduced motion.
10. **Haptics:** adopt named roles (tap, select, commit, success, warn, error, destroy). Map Start to commit, Stop to commit or heavy, tab change to select, delete to destroy, and errors to error.
11. **Overlays** (playback widget, joystick): restyle as dark glass pills with a hairline rim, consistent in light and dark, so they read as one family with the nav pill.
12. **Copy:** keep the plain, factual tone. Tighten labels to Apexmatic-style brevity where they are long, for example "Stop and restore real location" could become "Stop" with a subtitle. Do not lose clarity.

---

## 2. Work split into complete pieces

**Rules for every piece:**
- One cloud agent and one PR per piece. Use \`grok-4.7\`, reasoning effort high, never fast mode.
- The agent stays in the run until CI is green on the PR.
- Each PR is merged only after its tests pass and its screenshots have been reviewed.
- Every UI-changing PR attaches design-QA screenshots (light, dark, font 2.0).
- No piece may add permissions. The release permission check must stay green, with no fine or background location.
- Product rules still apply: official mock APIs only, no detection evasion, no ads or analytics.

**Test layers named below:**
- **Unit:** JVM.
- **Robolectric Compose:** JVM Compose UI tests. These are new; piece P0 adds the setup.
- **CI emulator:** instrumented tests on API 26 (new), 29, 36 and 37.
- **Screenshots:** the design-QA captures, reviewed by eye.

### Piece P0: Test infrastructure and baseline audit (functional foundation)
**Scope**
- Add an **API 26** emulator job, or add 26 to the existing matrix, for instrumented tests.
- Add a Robolectric Compose UI test setup (\`createComposeRule\` under Robolectric, with \`@Config\` qualifiers for width, font scale, locale and night mode).
- Extend \`capture-design-qa.sh\` with new capture variants:
  - landscape
  - small width (for example \`wm size 720x1280\` at density 320, about 360 dp)
  - tablet (for example 1600x2560 at 320, about 800 dp)
  - RTL, using the pseudolocale \`ar-XB\` or \`adb shell settings put system user_locale\` plus layout direction
- Add a screenshot manifest listing every expected file, so missing captures fail CI.
- Record a **baseline findings list**: run the current suite, review all current design-QA captures, and write \`docs/TEST_PLAN_1.0.2.md\` with a pass/fail table per feature. Confirm or dismiss V1–V12.

**Test**
- The new jobs run green on main without app changes.
- One sample Robolectric Compose test renders Map home.

**Done when**
- CI has API 26, the new capture variants and the Compose test setup.
- The baseline findings document is committed.
- No app behavior has changed.

**Risks**
- An API 26 emulator image may be slow or flaky on runners. If so, use API 27 or 28 and record why.
- Pseudolocale RTL needs developer options. CI already enables them.
- CI time grows. Keep the new variants on API 36 only.

### Piece P1: Mock engine start/stop, setup and permissions (functional)
**Scope**
- Guided setup: welcome; developer options, including OEM paths and the work-profile "unavailable" case; selecting the mock location app; location permission, including denied and permanently denied; device location off; notifications; Not now; returning from Settings.
- Recovery banners when the mock app, developer options or permissions change.
- Start and Stop from the app, the notification, and the Quick Settings tile.
- Stop semantics: the real location returns, and providers are removed in the right order.
- Moving the pin while running ("Move mock here?" / "Keep current mock").

**Test**
- **Unit:** SetupEvaluator across all fact combinations; StartPermissions; DeveloperOptionsGuide for each OEM; state-machine transitions, including Start while already running and double Stop; cleanup order.
- **Robolectric Compose:** each setup step renders its title, steps and buttons. Denied and permanently denied states. Banner texts. The Start button is disabled with a reason when setup is incomplete.
- **CI emulator (API 26, 29, 36, 37):**
  - Fresh install through setup to Start.
  - Revoke the mock app mid-session, then re-allow it.
  - Revoke location permission mid-session.
  - Toggle device location off and on.
  - Deny notifications on API 33+.
  - Tile start and stop with and without a last pin.
  - Notification Stop.
  - The client sees the mock, then the real location after each Stop path.
  - Start with no pin selected.
- **Screenshots:** setup steps, blocked home, banners, light, dark and font 2.0.

**Done when**
- Every setup and permission path ends in a correct, explained state.
- No path leaves a stuck mock while the UI shows Idle.
- All listed tests pass on all four APIs.

**Risks**
- Appops and permission changes kill the process. Keep using the separate-UID \`:setupcheck\`.
- OEM-specific Settings intents cannot be fully tested on emulators.

### Piece P2: Foreground and background reliability, process death, reboot (functional)
**Scope**
- The foreground service keeps feeding while the app is backgrounded, the screen is off, in Doze, and in standby buckets.
- Process death by crash, kill or swipe. Restore policy: resume, or clean up and say so.
- Trim memory. Reboot leaves mocking off.
- Overlay and service interaction. Wake-lock policy. Notification stays ongoing.
- Keep running guidance per OEM.

**Test**
- **Unit:** SessionRestorePolicy, SessionHealth, BootIdentity, MockUpdateSchedule (late wake, monotonic timestamps), SessionRecord codec with corrupt or old data.
- **CI emulator (API 26, 29, 36, 37):**
  - Existing reliability client tests.
  - Add: screen off for 60 s during route playback and during joystick use.
  - Add: force-stop from Settings, then relaunch.
  - Add: swipe from Recents (\`am kill\` after backgrounding).
  - Add: reboot is optional in CI; keep it manual.
  - Add: the service is restarted by the system (\`START_STICKY\` behavior) after a kill.
  - Run the nightly 30-minute soak once on the PR.
- **Minified qa** proofs still pass, because R8 can break restore.

**Done when**
- In every kill or restore case, either the session resumes and the client still sees fresh mock fixes, or the real location is back and the UI says the session stopped.
- Fixes never go stale for more than a few seconds while the screen is off.
- The soak passes.

**Risks**
- Timing flakiness on emulators. Use polling with timeouts, not fixed sleeps.
- Real OEM battery killers can only be checked on real phones (MANUAL_TEST.md lines 14–15).

### Piece P3: Pin, map, search, coordinates, Places (functional)
**Scope**
- Map tap to drop a pin, long-press, drag, recenter, and camera behavior.
- Search with Photon: debounce, cancellation, no results, network error, offline, and pasting coordinates into search.
- Coordinate entry: decimal comma locales, whitespace, "lat, lon" paste, out-of-range values, DMS if supported, and the plus/minus signs.
- Reverse geocoding label.
- Favorites and history: save, rename, delete with Undo, search saved places, persistence across restarts, tapping a favorite, and Start from overflow.
- Keep last pin.
- Map tile failure fallback.

**Test**
- **Unit:**
  - CoordinateParser with comma decimals, Unicode minus, extra spaces, and boundary values ±90 and ±180.
  - PhotonMapper: **fix and test the duplicated subtitle (V3)**, missing fields, and non-Latin names.
  - HistoryPolicy limits.
  - Places and Routes repository tests.
- **Robolectric Compose:**
  - Search states: idle, typing, loading, results, empty, offline error.
  - Coordinate sheet validation messages.
  - Places empty favorites, empty history, populated, no search matches, rename dialog, delete snackbar with Undo.
- **CI emulator:**
  - Existing map, places and favorite client tests.
  - Add: airplane mode on, then search shows the offline message and coordinates still start the mock.
  - Add: rotation while the coordinate sheet or search is open keeps the input.
  - Add: process death keeps favorites.
  - Add: a pasted coordinate in the search bar selects the pin.
- **Screenshots:** search results, coordinate entry, places states.

**Done when**
- Every way to set a pin (map, search, coordinates, paste, favorite, history) selects the same pin and starts the same mock.
- Errors are specific and recoverable.
- V3 is fixed.

**Risks**
- Photon is a public service and may rate-limit CI. Mock the HTTP layer in unit and Robolectric tests, and keep emulator network checks tolerant.

### Piece P4: Routes, playback, floating widget, joystick, GPX (functional)
**Scope**
- Route editor: add, drag and undo waypoints; add by coordinates; speed presets and custom speed 0.5–30 m/s; Loop; Reverse; Save; Start.
- Playback: progress, scrubber, pause and resume hold the coordinate, rewind and fast-forward (30 s tap, hold to scan at 4x), rate chip 0.5x/1x/2x/4x, end of route, loop count, and joystick takeover pausing the route.
- Floating playback widget: show rules, drag and edge snap, remembered position, collapse to puck, close and "Show controls" in the notification, long-press Stop confirm, and behavior across rotation and screen sizes.
- Joystick: overlay permission flow, drag direction and speed, Walk/Cycle/Drive, collapse, close, and size and opacity settings.
- Notification playback actions.
- GPX import: tracks versus routes, invalid files, more than 10,000 points, empty files, files with namespaces, and large files. GPX **export** only if Vadim approves it.

**Test**
- **Unit:**
  - RouteGeometry interpolation, seek clamping, loop wrap, reverse.
  - PlaybackController state table: play, pause, seek, rate, hold-scan, end.
  - Widget mapper.
  - Joystick motion.
  - Overlay snap, including RTL edges.
  - GpxParser: valid track, valid route, malformed XML, zero points, 10,001 points, non-numeric coordinates, out-of-range coordinates.
- **Robolectric Compose:**
  - Editor with 0, 1 and many waypoints; disabled Start/Save reasons.
  - Playback sheet states: playing, paused, 2x, loop.
  - Widget expanded and collapsed.
  - Joystick overlay content.
  - GPX error state.
- **CI emulator:**
  - Existing route, overlay and notification client tests.
  - Add: widget across rotation, keeping its snapped edge.
  - Add: close the widget, then restore it from the notification.
  - Add: hold-to-scan.
  - Add: rate changes reflected in client speed.
  - Add: end of route without Loop stops or holds as specified, and restores correctly.
  - Add: Loop wraps.
  - Add: joystick plus playback interaction.
  - Add: overlay permission denied leaves in-app controls working.
  - Add: import GPX through the document picker via UIAutomator, or through a debug seed plus a parser path.
  - Add: process death during playback.
- **Screenshots:** route editor, playback, widget over another app, joystick, GPX error. **Fix V2** (joystick covering the pin sheet), **V4** (unlabeled notification action) and **V5** (FAB description).

**Done when**
- Playback controls behave the same from the app, the widget and the notification.
- The client trace matches the expected positions and speeds.
- Overlays never hide required controls.
- GPX errors are clear and never create partial routes.

**Risks**
- Overlay windows and UIAutomator timing are flaky.
- Gesture injection for hold and drag needs tolerances.
- Changing widget layout can break existing overlay tests. Update them in the same PR.

### Piece P5: Settings and configuration matrix (functional edge cases)
**Scope**
- Settings: setup review, default joystick speed, units (metric/imperial) across all readouts, keep last pin, overlay permission row, playback widget toggle, joystick size and opacity with preview, Keep running per OEM, Appearance (System/Light/Dark, dynamic color), Privacy, Licenses, About.
- Persistence of every setting.
- The configuration matrix:
  - airplane mode and no network (map tiles, search)
  - rotation and landscape
  - dark and light, including switching while running
  - small and large screens, tablets, split screen
  - font 100–200%
  - RTL
  - API 26 through 36 (plus 37)
  - locale with comma decimals
  - 24-hour clock is irrelevant, but check date formats in history

**Test**
- **Unit:** AppearancePreferences and overlay preferences persistence; SpeedFormatter for both unit systems.
- **Robolectric Compose:** Settings renders every group. Toggles flip and persist. Each configuration qualifier renders Map, Places, Routes, Settings and setup without crashing: \`w360dp\`, \`w800dp\`, \`land\`, \`night\`, \`fontscale 2.0\`, \`ldrtl\`, and SDK 26 and 36.
- **CI emulator:**
  - Rotate while running, while paused, and with overlays shown. The session survives and overlays stay on screen.
  - Airplane mode during a running session: the mock keeps feeding.
  - Change theme while running.
  - Split screen if feasible.
  - API 26 run of the full suite.
- **Screenshots:** the new variants from P0 for settings and all main screens.

**Done when**
- Every setting persists and takes effect.
- No crash or stuck mock occurs across the matrix.
- Layout problems found are either fixed here (if functional) or logged for the design pieces.

**Risks**
- A large matrix makes CI slow. Use Robolectric for layout combinations and reserve emulators for behavior.

### Piece P6: Visual system and theme inspired by Apexmatic (design)
**Scope**
- Implement section 1.11, items 1–6 and 8:
  - brand color stability (dynamic color default)
  - dark palette toward near-black neutrals
  - light palette tuning
  - accent roles
  - tabular bold numerals
  - one radius scale
  - segmented pills and switches
  - hairlines
- Add tokens for elevation, hairline and glass overlay surfaces.
- Update the launcher and splash background only if the palette changes. Keep the icon recognizable.
- Update \`docs/DESIGN.md\` with the new tokens and the Apexmatic inspiration notes.

**Test**
- **Unit:** contrast checks for every text/surface and icon/surface pair in light and dark, brand and (if kept) dynamic: at least 4.5:1 for text and 3:1 for UI glyphs. Extend \`StopColorsTest\` and \`DarkSurfaceFloorTest\`.
- **Robolectric Compose:** theme renders Start, Stop, chips and nav in both themes.
- **CI emulator:** existing suite green. Theme switching.
- **Screenshots:** full design-QA set on API 26/29, 36 and 37, compared with 1.0.1 and with the Apexmatic screenshots.

**Done when**
- The tokens are documented.
- Contrast passes.
- Screenshots show a consistent PinMover identity that is visibly related to Apexmatic's calm, bold, pill-based look.
- Vadim has seen the before/after.

**Risks**
- Changing the default dynamic color changes the look for existing users. This is a product decision.
- Dark map style contrast with new surfaces.

### Piece P7: Screen-by-screen polish, states, copy, motion and haptics (design/UX)
**Scope**
- Go through each screen: setup steps, map idle, pin selected, running, search, coordinate sheet, Places, Routes, route editor, playback sheet, joystick, playback widget, overlay rationale, Settings, Keep running, Licenses, About.
- For each, check alignment, spacing rhythm, hierarchy, truncation, insets, and consistency of buttons.
- Floating nav pill and sliding indicator (1.11 item 7).
- Empty, error and loading states: search loading and offline, Places empty, Routes empty, GPX error, map unavailable, setup blocked.
- Copy pass for brevity and consistency.
- Micro-interactions: press scale, screen transitions, pin drop, live chip, Start/Stop morph.
- Named haptics.
- Fix V6–V12 where they are visual.

**Test**
- **Robolectric Compose:** each empty, error and loading state renders its title, body and action. Haptic calls are mapped through one helper; verify the role per action with a fake.
- **CI emulator:** existing UI tests updated for new tags or layouts. Reduced motion (animator scale 0) does not break flows.
- **Screenshots:** full design-QA set plus the P0 variants (landscape, small, tablet, RTL, font 2.0). Review each against a checklist: no clipped text, primary action visible, attribution visible, 48 dp targets.

**Done when**
- Every screen has passed the checklist in every variant.
- Every state is designed.
- Haptics and motion follow the named roles and respect reduced motion.

**Risks**
- Large PR. If it grows too big, split by screen group (map and setup; Places, Routes and editor; overlays; Settings), keeping each split independently mergeable.
- Layout changes can break UIAutomator capture scripts that tap by tag.

### Piece P8: Accessibility, icon and Play screenshots (design/UX)
**Scope**
- TalkBack: order, labels, state announcements once per change, and overlay controls.
- Touch targets of at least 48 dp, with Start at 56 dp.
- Contrast recheck after P6 and P7.
- Color is not the only status signal.
- Keyboard and D-pad focus if relevant.
- RTL mirroring of icons and overlays.
- Review the launcher icon, notification icon and tile at small sizes.
- At the end, regenerate the **Play screenshots** (8 phone shots), and the feature graphic if the palette changed. Prepare tablet shots if wanted.

**Test**
- **Robolectric Compose:** semantics assertions for content descriptions on Start/Stop, map, widget buttons, joystick controls and the Routes FAB. Touch-target size assertions (\`assertTouchHeightIsEqualTo\` / width ≥ 48 dp).
- **CI emulator:** enable accessibility checks if available. Capture TalkBack-relevant dumps.
- **Screenshots:** final listing captures from \`play-listing-api-36\`, reviewed.

**Done when**
- Semantics and target assertions pass.
- Manual TalkBack pass notes are recorded (emulator or phone).
- New Play screenshots are ready in \`fastlane/\` but **not uploaded**. Uploading happens in P10.

**Risks**
- Automated accessibility checks catch only part of the issues. A manual TalkBack pass is still needed.

### Piece P9: Remaining audit items (technical)
**Scope** (open items from AUDIT.md after 1.0.1)
- Baseline and startup profiles, generated on GitHub Actions.
- Replace deprecated \`androidx.media\` 1.7.1 with standard \`NotificationCompat\` actions or platform MediaStyle.
- OkHttp 4.12.0 → 5.5.1, as a separate commit, testing tiles and Photon.
- Lazy MapLibre init (\`MapHttp.install\` idempotent, removed from \`Application.onCreate\`).
- GPX import off the main thread.
- Per-ABI APKs for GitHub releases (arm64-v8a and armeabi-v7a).
- Shared HTTP client for reverse lookups, and rethrowing \`CancellationException\`.
- targetSdk 37: **optional**. AGENTS.md says to keep 36 unless Play requires otherwise, and Play currently requires 36. Recommend deferring unless Vadim wants it.
- Small cleanups: stable keys in search results, debug StrictMode, unused strings.

**Test**
- Full unit suite.
- Instrumented suite on API 26, 29, 36 and 37.
- Minified qa proofs.
- Notification actions still work after the media replacement: Stop, pause, rewind, fast-forward, from the client tests.
- Map tiles and search after the OkHttp bump.
- Startup measurement before and after the baseline profile, if measurable on CI.
- Per-ABI APKs install and run. Check signatures.

**Done when**
- Each item is done or explicitly deferred with a reason.
- Download size is not worse than 1.0.1.
- The permission check is green.

**Risks**
- OkHttp 5 with MapLibre.
- Baseline profile generation needs a managed emulator on CI.
- Notification changes can break playback actions.

### Piece P10: Release 1.0.2 (final)
**Scope**
- Bump to versionName 1.0.2, versionCode 102.
- Write the changelog \`fastlane/.../changelogs/102.txt\`.
- Run the full CI, including the nightly soak.
- Tag \`v1.0.2\`. The release workflow builds the signed AAB, APK and native symbols.
- Verify signatures against the upload certificate SHA-256 \`37:7C:71:AF:06:AD:3B:46:07:25:08:9E:86:8B:4F:AB:54:6B:6E:7D:D7:12:1C:4A:9F:58:C0:61:3C:95:90:B8\`.
- Create a GitHub Release with the artifacts.
- Through the Play API (\`/workspace/pinmover-release/play_api.py\`):
  - upload the AAB to internal testing first
  - upload the mapping and symbols
  - update the listing screenshots from P8
  - promote to production
- Update the MANUAL_TEST checklist results.
- Update the website only if the screenshots or copy changed.

**Test**
- All CI jobs green on the release commit.
- Install the release APK on the CI emulator and run the minified client proofs.
- Real-phone checklist (MANUAL_TEST.md) where a phone is available. Record any lines not run.

**Done when**
- 1.0.2 is on internal testing and verified.
- Production submission is done. Vadim has previously submitted releases himself in Play Console, so confirm whether to submit for review or leave it for him.
- The store page shows 1.0.2 after approval.

**Risks**
- Play review rejection.
- Screenshot mismatch.
- versionCode collision.

---

## 3. Suggested order

1. **P0** Test infrastructure and baseline audit.
2. **P1** Engine, setup and permissions.
3. **P2** Reliability, background and process death.
4. **P3** Pin, search, coordinates and Places.
5. **P4** Routes, playback, overlays and GPX.
6. **P5** Settings and configuration matrix.
7. **P9** Audit items. Placed before the design work so dependency and notification changes land before visual review. Baseline profiles can also be generated after P7 if the UI changes a lot.
8. **P6** Visual system and theme.
9. **P7** Screen polish, states, copy, motion and haptics.
10. **P8** Accessibility, icon and Play screenshots.
11. **P10** Release 1.0.2.

Functional fixes come first so the redesign is not built on broken behavior. Design comes after the technical changes so screenshots are final. P9 can move after P8 if Vadim prefers.

## 4. Decisions for Vadim
1. **Dynamic color:** turn it off by default so the teal brand shows (recommended), or keep it on?
2. **Dark theme:** move toward Apexmatic's near-black neutrals (recommended), or keep the current blue-grey?
3. **GPX export:** add it in 1.0.2 (new feature), or leave it out? It does not exist today.
4. **targetSdk 37:** defer (recommended), or include it in P9?
5. **Floating nav pill** in the Apexmatic style: yes or no?
6. **Release submission:** should the bot submit 1.0.2 for production review through the API, or upload it and leave "Send for review" to Vadim?
