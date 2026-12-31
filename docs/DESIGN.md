# PinMover design spec

This is the visual and interaction spec for PinMover (`io.github.vkrv.pinmover`). Engineers should be able to build every screen from this document without inventing layout, copy tone, or component choices. Reliability behavior lives in [RELIABILITY.md](RELIABILITY.md). Step order and acceptance criteria live in [PLAN.md](PLAN.md).

PinMover is a location testing and privacy tool. It uses Android's official mock location path: Developer options, `LocationManager` test providers, and `FusedLocationProviderClient` mock mode. The mock flag stays visible. The product does not hide detection, hook other apps, or position itself as a game cheat.

## 1. Why the current top apps leave room

Research date: 31 December 2026. Listings and public reviews change; treat ratings as a snapshot.

| App | Listing snapshot | What users praise | What users complain about | Design lesson for PinMover |
| --- | --- | --- | --- | --- |
| [Fake GPS location (Lexa)](https://play.google.com/store/apps/details?id=com.lexa.fakegps) | 50M+ downloads, about 4.7 stars, last updated August 2022 | Two-tap teleport, small install, no ads | Last mock can stick after uninstall; map starts far from the last pin; dated UI | Always restore the real location. Remember the last pin. Make Stop obvious. |
| [Fake GPS Location-GPS JoyStick](https://play.google.com/store/apps/details?id=com.theappninjas.fakegpsjoystick) | 5M+ downloads, about 4.0 stars, ads and in-app purchases, updated November 2026 | Joystick, routes, GPX, favorites | Forced ads, map failing to a black screen, joystick disappearing when another app opens, setup friction | No ads. Map must degrade to coordinates. Overlay must survive leaving the app. Guided setup must be first-class. |
| [Fake GPS Location Spoofer (free)](https://play.google.com/store/apps/details?id=com.incorporateapps.fakegps.fre) | 10M+ downloads, ads | Simple play-to-pin | Ads interrupt pinning; search misses partial names; location unsticks | Search must accept partial place names. Pinning must not wait on an ad or a network call. |
| [Fake GPS Go (paid)](https://play.google.com/store/apps/details?id=com.incorporateapps.fakegps) | About 2.2 stars, listing says Android 10+ unsupported | Clean older UI | Stopped working on newer phones; joystick sold as a separate app | One app covers pin, route, and joystick. Keep current Android support. |

Roundups in 2026 still split the market the same way: Lexa for a simple free teleport, GPS JoyStick for movement. PinMover should feel as immediate as Lexa and as complete as JoyStick, with a calmer, more honest interface than either.

Common screenshot pattern in this category: a full-bleed map, a floating play button, and a search field. That pattern is correct. The failures are clutter, ads over the map, weak status, and setup that dumps the user into Developer options with no recovery.

## 2. Product principles

1. **The map is the home.** After setup, the first screen is a map with one selected pin and one primary action.
2. **Start and Stop are unmistakable.** The primary control is a large filled button, at least 56 dp tall, always reachable with the thumb. Running state is visible without reading a paragraph.
3. **Status is honest.** The UI says when the mock is live, when it is blocked, and that other apps can see the mock flag. Copy never promises that a third-party app will accept the location.
4. **Setup is a guided path, not a FAQ.** Developer options, mock-app selection, location permission, and device location each have a check, a reason, and a button that opens the right Settings screen.
5. **Coordinates always work.** Search and map tiles can fail. Manual latitude and longitude, using the step 1 parser, remain available offline.
6. **Stop restores the real location.** Stop is available in the app, the notification, and the Quick Settings tile. The UI confirms restoration.
7. **Local and quiet.** Favorites, history, and routes stay on device. No account, ads, analytics, or tracking.
8. **One hero moment.** The Start control and the live status chip are the only expressive peak. Everything else stays calm so the map stays readable.

Material 3 Expressive research found that expressive hierarchy helps people spot key controls faster, and that too many hero moments become noise. PinMover uses expressive shape, type, and motion on Start/Stop and the live chip only. Source: [Start building with Material 3 Expressive](https://m3.material.io/blog/building-with-m3-expressive).

## 3. Information architecture

Single-activity Compose app. Four top-level destinations. Setup is a gate, not a tab.

```mermaid
flowchart TD
  Launch[Launch] --> SetupGate{Setup complete?}
  SetupGate -->|No| Onboarding[Guided setup]
  SetupGate -->|Yes| Map[Map home]
  Onboarding --> Map
  Map --> Search[Search sheet]
  Map --> Coords[Coordinate sheet]
  Map --> PlaceDetail[Selected pin sheet]
  Places[Places] --> Map
  Routes[Routes] --> RouteEditor[Route editor]
  Routes --> Map
  Settings[Settings] --> SetupGate
  Settings --> Reliability[Keep running]
  Map --> Joystick[Joystick overlay]
```

| Destination | Purpose | Reached from |
| --- | --- | --- |
| Guided setup | Make the device ready to mock | First launch, Settings, any blocked Start |
| Map | Choose a pin, Start, Stop, see status | Default home, notification tap, tile tap |
| Places | Favorites and history | Bottom bar / rail |
| Routes | Saved routes, GPX import, playback | Bottom bar / rail |
| Settings | Permissions, appearance, reliability, licenses, about | Bottom bar / rail |

Compact width uses a bottom `NavigationBar` with four items: Map, Places, Routes, Settings. Medium and expanded width use a `NavigationRail` on the start edge. Do not add a fifth tab.

Deep links inside the app:

- Notification content opens Map with the live session.
- Notification Stop stops the session and opens Map in the restored state.
- Quick Settings tile opens Map. If a last pin exists and setup is ready, the tile may Start; otherwise it only opens Map. See [RELIABILITY.md](RELIABILITY.md) for foreground-service start rules.
- A blocked Start opens the matching setup step, not a dead error.

## 4. Screens and states

Every screen below lists the default state plus the empty, blocked, and error states that QA must screenshot.

### 4.1 Guided setup

Full-screen flow. No bottom bar. A step indicator shows progress. The user can leave and resume; completed checks stay checked.

Steps, in order:

1. **Welcome.** One sentence: PinMover sets a mock location for testing and privacy, using Android's official mock location setting. Primary: Continue. Secondary: Not now (lands on Map in blocked state).
2. **Developer options.** Explain the seven taps on Build number. Paths differ by OEM; show the Pixel path and a "path on this phone" line when the manufacturer is known. Button: Open About phone. If Developer options are already on, this step is checked automatically.
3. **Select PinMover as the mock location app.** Button: Open Developer options. The app cannot flip this setting itself. On return, re-check `AppOpsManager` mock-location mode. If PinMover is missing from the list, explain that the install must declare the mock-location marker and the user should reinstall from Play.
4. **Location permission.** PinMover asks for approximate location so Android will allow the location foreground service and fused mock mode. PinMover does not upload device location. Button: Allow. If denied, show Open app settings.
5. **Device location on.** If the system location toggle is off, a location foreground service cannot start. Button: Open location settings.
6. **Notifications.** Explain that the ongoing notification is how Stop stays available when the screen is off. On API 33+, request `POST_NOTIFICATIONS` here, after the explanation. Denial does not block setup. Show a persistent inline note that Stop still works from the app and the tile.
7. **Ready.** Summary of checks. Primary: Go to map.

Blocked recovery, reachable later from the Map banner:

- Developer options off
- PinMover not selected as mock app
- Location permission denied, including "Don't ask again"
- Device location off
- Notifications denied (warning, not a block)

Work profile or secondary user: Developer options may be unavailable. Show that mock location must be selected by the device admin user, and do not loop the user through a Settings screen they cannot open. See [RELIABILITY.md](RELIABILITY.md).

Wireframe, compact:

```
┌─────────────────────────────────┐
│ ← Setup                    2/6  │
│                                 │
│  Select PinMover                │
│  as the mock location app       │
│                                 │
│  Android only lets the chosen   │
│  app publish a mock location.   │
│                                 │
│  ┌───────────────────────────┐  │
│  │ 1  Open Developer options │  │
│  │ 2  Tap mock location app  │  │
│  │ 3  Choose PinMover        │  │
│  └───────────────────────────┘  │
│                                 │
│  [ Open Developer options ]     │
│                                 │
│  Status: Not selected yet       │
└─────────────────────────────────┘
```

### 4.2 Map home

The home screen. Map fills the window edge to edge. Chrome floats above it.

```
┌─────────────────────────────────┐
│ [ Search places or coordinates] │  ← top search bar, below status bar
│                                 │
│           MAP                   │
│              📍 selected pin    │
│                                 │
│  © OpenStreetMap   (attribution)│
│                                 │
│  ┌───────────────────────────┐  │
│  │ LIVE  48.8584, 2.2945     │  │  ← status chip, only while running
│  │ Eiffel Tower area         │  │
│  └───────────────────────────┘  │
│  ┌───────────────────────────┐  │
│  │ Selected pin              │  │
│  │ 48.858370, 2.294481       │  │
│  │ [ Start mock location ]   │  │  ← 56dp+ primary
│  └───────────────────────────┘  │
│  Map   Places   Routes   Settings│
└─────────────────────────────────┘
```

Layout rules:

- Search bar is a Material 3 search bar docked under the status bar, with 16 dp horizontal margin. It does not cover attribution.
- Attribution stays visible in a map corner, above the pin sheet, never under the Start button. OpenFreeMap's MapLibre integration adds attribution automatically; keep that control enabled. Also keep a Licenses row in Settings.
- The pin sheet is a Material 3 bottom sheet, collapsed height about 168 dp, containing place label if known, formatted coordinates, optional accuracy line, and the primary button.
- While idle, the primary button label is **Start mock location**. While running, it becomes **Stop and restore real location**, using the error/stop color role so it cannot be mistaken for Start.
- A running session shows a live chip above the sheet: "Mock location on" plus the coordinate. The chip uses the primary container. TalkBack reads it as a status, not a button, unless it is also the shortcut to Stop.
- Recenter control: a small filled tonal icon button on the end side, above the sheet. It centers the selected pin. It does not read the device's real location. PinMover does not request fine location and does not show a "my location" blue dot from the real GPS.
- Long-press or tap on the map moves the selected pin. The sheet updates immediately. If a session is running, moving the pin does not teleport until the user confirms **Move mock here**. Accidental map taps must not jump a live session.
- If setup is incomplete, the sheet primary button is **Finish setup**, and a banner under the search bar names the missing check.

Map states:

| State | UI |
| --- | --- |
| First open, no pin | Map centered on a neutral world view (zoom ~2). Sheet says "Tap the map or search". Start disabled. |
| Pin selected, idle | Sheet shows coordinates. Start enabled if setup is ready. |
| Starting | Button shows progress. Sheet says "Starting mock location". |
| Running, fixed pin | Live chip. Stop button. Coordinate fields locked unless the user chooses Move mock here. |
| Running, route | Live chip shows speed and next waypoint. Pause and Stop on the sheet. |
| Running, joystick | Live chip says Joystick. In-app sheet still has Stop. |
| Stopping | Button disabled. Sheet says "Restoring real location". |
| Blocked | Banner plus Finish setup. Start hidden. |
| Tiles failed | Map area shows a calm fallback panel: "Map unavailable. Enter coordinates or search." Coordinate entry still works. |
| Offline, tiles cached | Map may show cached tiles. Search explains that place search needs a network. Coordinates still work. |

### 4.3 Search

Opens from the map search bar as a full-screen search view on compact width, and as a side sheet on expanded width.

- Placeholder: "Search a place or paste coordinates"
- If the query parses as a coordinate pair, the first result is that coordinate. Use `CoordinateParser.parsePair`.
- Otherwise query Photon after 300 ms debounce, minimum 2 characters. See section 11.
- Each result: name, locality line, distance omitted unless a pin is already selected (distance from the selected pin, not from the device).
- Empty query: recent searches stored locally, plus a row "Enter coordinates".
- No results: "No places found. Try a shorter name or enter coordinates."
- Network error: "Search needs a network. You can still enter coordinates."
- Selecting a result drops the pin, closes search, and centers the map. It does not Start.

### 4.4 Coordinate entry

Sheet from the pin sheet overflow, from search, and from the map fallback.

- Two fields, latitude and longitude, decimal degrees, same validation messages as step 1.
- Optional single field that accepts `lat, lon`.
- Paste button reads the clipboard only when tapped.
- Invalid input shows the existing parser errors under the field. Start stays disabled.
- Confirm sets the pin. It does not Start by itself.

### 4.5 Places: favorites and history

Two tabs: Favorites, History.

- History records a place when a mock session starts, newest first, capped at 100. Duplicate consecutive coordinates collapse.
- Favorite is an explicit save from the pin sheet. Name defaults to the search label or the formatted coordinate. Rename and delete are available.
- Row: name, coordinate, relative time for history. Tap opens Map with that pin selected. Overflow: Start, Rename, Delete.
- Empty favorites: "Saved places stay on this phone. Favorite a pin from the map."
- Empty history: "Places you mock will show up here."
- No folders in v1. No cloud backup. `allowBackup` is decided in the reliability step; the UI must not promise backup.

### 4.6 Routes and GPX

Routes list, route editor, and playback.

Editor:

- Map with a numbered polyline.
- Tap to add a waypoint. Drag to move. Undo.
- Speed presets: Walk 1.4 m/s, Cycle 4.5 m/s, Drive 13 m/s, plus a custom slider from 0.5 to 30 m/s.
- Toggles: Loop, Reverse. Pause is a playback control, not an editor toggle.
- Save, Start route, Import GPX.

GPX import uses the system document picker. Accept GPX tracks and routes. Invalid files show the parser error and do not create a route. Imported points become waypoints. Very large files (over 10,000 points) are rejected with a clear limit.

Playback sheet on Map:

- Progress: waypoint index, distance remaining, current speed, and a scrubber along the route.
- Transport controls: Rewind, Pause / Resume, Fast-forward, Stop and restore. Same semantics as the floating playback widget (section 4.7.1).
- Looping shows a loop count.

Empty routes: "Save a route or import a GPX file."

### 4.7 Floating joystick

Optional overlay, requested only when the user turns the joystick on.

- Overlay is a circular pad, default 120 dp, with a center knob. Drag moves the mock pin in that direction at the selected speed.
- A small collapse control shrinks it to a 48 dp puck. A close control hides the overlay and returns to a fixed pin at the current coordinate. Hiding the overlay does not Stop the session.
- Speed chips on the overlay: the same Walk / Cycle / Drive presets.
- Opacity and size live in Settings, with a live preview.
- If overlay permission is missing, the joystick entry point explains why and opens the system overlay settings. Denial leaves fixed-pin and route mocking fully usable.
- The overlay uses PinMover colors, not a game HUD. No ads, no "hide mock" control.

#### 4.7.1 Floating playback widget

Owner requirement (31 Dec 2026): while a route plays, users control playback from a floating widget over any app, without returning to PinMover.

- Shown automatically when route playback starts, if overlay permission is granted and the setting "Show playback controls over other apps" is on (default on). Uses the same overlay permission flow as the joystick; denial leaves the in-app playback sheet and the notification fully usable.
- Expanded layout: a pill, 56 dp tall, with Rewind, Pause/Resume (center, largest), Fast-forward, and a playback speed chip (0.5x, 1x, 2x, 4x). A thin progress bar under the buttons shows route progress; a small label shows the current multiplier when not 1x.
- Rewind / Fast-forward semantics: a tap seeks 30 seconds of route time back or forward along the polyline; press-and-hold plays continuously in that direction at 4x until release, then returns to the previous state (playing or paused). Seeking clamps at the route start and end; with Loop on, fast-forward past the end wraps.
- Pause holds the mock at the current point (the engine keeps emitting the same coordinate at 1 Hz, so the location never snaps back). Resume continues from there. Stop is not on the widget: it lives in the notification, the app, and the tile, so it is never hit by accident. A long press on the drag handle offers "Stop and restore" with an undo-free confirm.
- Drag to move; snaps to the nearest screen edge; position is remembered. Collapse to a 48 dp puck showing a play or pause glyph; tap the puck to expand. Close hides the widget without stopping playback; the notification shows a "Show controls" action to bring it back.
- When the joystick and the playback widget would both show, the joystick takes over (manual control pauses the route) and the widget shows Resume route.
- The notification mirrors the controls: Rewind, Pause/Resume, Fast-forward actions while a route plays (Stop stays as the content action on the session notification).
- Accessibility: every control has a content description and a 48 dp target; TalkBack announces state changes ("Paused at 42 percent"). Respect reduced-motion for snapping animations.
- Engine contract: a `PlaybackController` with play, pause, resume, seekBy(seconds), setRate(multiplier), and holdScan(direction) that the app UI, overlay, and notification all call; the overlay never talks to providers directly.

### 4.8 Quick Settings tile

- Label: PinMover.
- Inactive: "Mock off". Active: "Mock on".
- Tap toggles when a last pin and setup allow a legal foreground-service start; otherwise the tap opens the app. The tile never fails silently.
- Icon: the same pin mark as the launcher, monochrome for the tile.

### 4.9 Notification

Ongoing, low importance, no sound.

- Title: "PinMover mock location on"
- Text: formatted coordinate, or route progress
- Actions: Stop. Optional Pause when a route is playing.
- Content tap opens Map.
- The notification is the screen-off Stop control. It must remain understandable if the user never opens the app again during the session.

If notification permission is denied, setup and Settings explain that Android may hide the notification while the session still runs, and that Stop remains in the app and on the tile. Do not nag on every launch.

### 4.10 Settings

Groups:

1. **Setup.** Each readiness check with Fix buttons.
2. **Mock session.** Default speed, joystick size and opacity, keep last pin.
3. **Keep running.** Battery and OEM guidance from [RELIABILITY.md](RELIABILITY.md). Opens system battery settings. Does not claim PinMover can disable OEM killers by itself.
4. **Appearance.** Theme: System, Light, Dark. Dynamic color switch, default on, hidden below API 31.
5. **Privacy.** "Places and routes stay on this device. PinMover has no ads and no analytics."
6. **Licenses.** Map, search, and open-source notices.
7. **About.** Version, privacy policy link, support contact once one exists.

### 4.11 Error, empty, permission, and mock-app recovery

| Situation | Required UI |
| --- | --- |
| Location permission denied | Inline explanation, Allow again or Open app settings. Map remains browsable. Start stays blocked. |
| Location permission permanently denied | Open app settings only. No repeated system dialog. |
| Device location off | Banner with Open location settings. |
| Not selected as mock app | Banner: "PinMover is not the selected mock location app." Button opens Developer options. After return, re-check and clear the banner if fixed. |
| Mock app revoked mid-session | Session stops. Banner explains the revoke. Real location restore is attempted. See reliability spec. |
| Play services missing | Mocking still starts on GPS and network test providers. Status line says fused mock is unavailable. |
| Map tiles fail | Coordinate and last-pin flows remain. |
| Search fails | Coordinates remain. |
| GPX invalid | Error on the import sheet. No partial silent route. |
| Notification denied | Non-blocking note. |
| Overlay denied | Joystick unavailable. Other features unchanged. |

Empty states use one illustration-free layout: a short title, one sentence, one action. No stock "nothing here" jokes.

## 5. Visual system

Use Material 3 Expressive through `MaterialExpressiveTheme`. Compose Material 3 1.5.0 made the expressive theme, color, shape, and motion APIs stable; the project BOM `2026.12.00` already resolves a Material 3 version that includes them. Source: [Compose Material 3 1.5.0 is stable](https://m3.material.io/blog/compose-material-3-is-stable).

Motion scheme: `MotionScheme.expressive()` for the Start/Stop morph and the live chip. Use standard motion for sheets, lists, and settings.

### 5.1 Color

Dynamic color is on by default on API 31+. The brand palette is the fallback on API 26–30, and the fallback whenever the user turns dynamic color off. The launcher icon, notification icon, and Play icon always use the brand palette so the store identity stays stable.

Brand fallback, light:

| Role | Hex | Use |
| --- | --- | --- |
| primary | `#0F6E6B` | Start, key icons, selected nav |
| onPrimary | `#F4F1EA` | Text on primary |
| primaryContainer | `#D4EBE9` | Live chip, selected pin sheet tint |
| onPrimaryContainer | `#102027` | Text on primary container |
| secondary | `#C46B3A` | Stop emphasis, route polyline accent |
| onSecondary | `#F4F1EA` | Text on secondary |
| tertiary | `#3D5A80` | Links, search result locality |
| background / surface | `#F4F1EA` | App background |
| onSurface | `#102027` | Primary text |
| surfaceContainer | `#E7E2D8` | Sheets, nav bar |
| outline | `#6F7C80` | Field outlines |
| error | `#B3261E` | Validation and destructive actions |

Brand fallback, dark:

| Role | Hex |
| --- | --- |
| primary | `#7DCDC8` |
| onPrimary | `#102027` |
| primaryContainer | `#084C4A` |
| onPrimaryContainer | `#F4F1EA` |
| secondary | `#E0A07A` |
| onSecondary | `#102027` |
| tertiary | `#A8C0E0` |
| background / surface | `#1B2428` |
| onSurface | `#F4F1EA` |
| surfaceContainer | `#243036` |
| outline | `#8A969A` |
| error | `#F2B8B5` |

These extend the step 1 tokens already in `Color.kt` (`Ink`, `Teal`, `Sand`, `Copper`). Step 3 or the first design-bearing UI step should fill the missing roles rather than invent a second palette.

Contrast: body text and icons on their surfaces meet WCAG AA, 4.5:1 for text and 3:1 for large text and UI glyphs. The live chip and Stop button are checked in both dynamic color and brand fallback, light and dark.

Map style follows theme: OpenFreeMap `liberty` in light, `dark` in dark. Do not recolor the map with dynamic color; a wallpaper-tinted basemap fights labels.

### 5.2 Typography

Use the Material 3 type scale with emphasized styles for the pin coordinate and the Start label.

- Screen titles: `headlineSmall` emphasized
- Pin coordinate: `titleLarge` emphasized, tabular figures if the font supports them
- Body: `bodyLarge`
- Supporting: `bodyMedium` on `onSurfaceVariant`
- Buttons: `labelLarge` emphasized

Do not ship a custom display font in v1. The system font keeps font-scale and localization cheaper. Revisit a brand font only if the owner wants one after the first Play screenshots.

### 5.3 Shape, elevation, spacing

- Cards and sheets: 28 dp corner, Material extra-large, so the pin sheet feels like a single object on the map.
- Start/Stop: full pill, 56 dp minimum height, 24 dp horizontal padding. This is the shape break that marks the hero control.
- Search bar: 28 dp.
- Chips: 8 dp.
- Default elevation is tonal, not heavy shadows. The pin sheet uses `surfaceContainer` plus a 1 dp outline in light theme so it separates from the map.
- Spacing scale: 4, 8, 12, 16, 24, 32. Screen margin 16 dp compact, 24 dp medium and up.
- Map controls sit 16 dp from edges, and above the navigation bar inset.

### 5.4 Iconography

Material Symbols, rounded, 24 dp. Filled variants for the selected navigation item only.

| Meaning | Symbol |
| --- | --- |
| Map | `map` |
| Places | `bookmark` |
| Routes | `route` |
| Settings | `settings` |
| Start | `play_arrow` |
| Stop | `stop` |
| Search | `search` |
| Joystick | `joystick` or a custom pad if the symbol is unavailable |
| Recenter pin | `filter_center_focus` |
| Favorite | `bookmark_add` |

Custom icons only for the launcher, notification, and tile.

### 5.5 App icon

Keep the existing direction: a sand pin on a teal field (`#0F6E6B` background, `#F4F1EA` pin). Refine it so the pin reads at 48 dp and the inner hole stays open. No text, no mock-location badge, no ranking marks. Adaptive icon foreground stays inside the safe zone. Play icon is the same mark at 512 px.

Notification small icon: white pin silhouette, no background.

### 5.6 Motion

- Start: button label crossfades to progress, then to Stop. Duration follows the expressive default spatial spring. No bounce on Stop.
- Live chip: fades and slides up 8 dp when a session becomes running.
- Pin drop: the marker settles with a short spatial spring. Reduced motion replaces springs with fades.
- Respect the system animator duration scale and "Remove animations".
- Map camera moves use the map SDK animation, 300 ms, skipped when reduced motion is on.

## 6. Dark mode

Theme follows the system by default, with a Settings override. Dark map style switches with the theme. Sheets use dark `surfaceContainer`, and the Stop button keeps its contrast. Screenshots for the design-QA gate include dark mode. Do not use pure black (`#000000`) as the app background; the brand dark surface is `#1B2428`.

## 7. Edge-to-edge, tablets, foldables, landscape

`MainActivity` already calls `enableEdgeToEdge()`. Keep it. The map draws behind system bars. Search bar and sheets apply window insets. The navigation bar uses the Material 3 inset defaults.

Window size classes, from [Use window size classes](https://developer.android.com/develop/ui/compose/layouts/adaptive/use-window-size-classes):

| Width | Layout |
| --- | --- |
| Compact, &lt; 600 dp | Bottom navigation. Pin sheet overlays the map. Search is full screen. |
| Medium, 600–839 dp | Navigation rail. Pin sheet overlays the map. Search is full screen. |
| Expanded, ≥ 840 dp | Navigation rail. Map and a 360 dp side pane. The pane holds the pin, Places, Routes, or Settings. Search is a side sheet. |

Landscape phone (compact height): keep the bottom bar only if height allows the pin sheet and Start button without covering the map entirely. If height is compact, hide the bottom bar labels or switch to a rail, and collapse the pin sheet so Start remains visible. Do not use a two-pane layout on compact height.

Foldables: treat the window size, not the device type. When the hinge splits the window, keep the map on the larger pane and the pin sheet reachable. Avoid placing Start only on the hinge.

Tablets: the expanded layout is required before Play tablet screenshots. Touch targets stay 48 dp.

## 8. Accessibility

- TalkBack order on Map: search, map (with a content description of the selected coordinate), recenter, pin sheet, Start/Stop, navigation.
- The map itself is not the only way to set a pin. Search and coordinates are equal paths.
- Start/Stop has a content description that includes the action and the coordinate.
- Live session changes announce once: "Mock location on" or "Real location restored". Do not announce every 1 Hz tick.
- Minimum touch target 48 dp. Start is 56 dp. Source: [Compose accessibility API defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults).
- Font scale 200%: pin sheet grows and scrolls; Start remains visible; search results wrap; no clipped button labels. Test with `font_scale` 2.0.
- Color is not the only status signal. Running state uses the chip text "Mock location on" as well as color.
- Focus order works with a keyboard and D-pad on tablets and ChromeOS-sized windows.
- Decorative map imagery has no extra TalkBack noise. Attribution remains reachable.

## 9. Localization readiness

- Every user-visible string lives in `strings.xml`. No concatenated sentences.
- Use plurals for waypoint counts and history counts.
- Format coordinates with a locale-stable decimal point in the parser, and display with `CoordinateFormatter`. Do not accept comma decimals in v1; the parser already rejects them.
- Support RTL: `supportsRtl` is already true. Mirror navigation and sheet actions. Do not mirror the map.
- v1 ships English. Additional languages wait until the owner picks them. Layouts must survive 30% longer strings.
- Search sends the app language to Photon when the API supports `lang`.

## 10. Map provider

Decision: **MapLibre Native for Android, rendered with OpenFreeMap vector styles built from OpenStreetMap data.** No API key. No billing account. Owner confirmed on 31 Dec 2026: OpenStreetMap maps with no key.

| Option | Key or billing | Published-app terms | Why it wins or loses |
| --- | --- | --- | --- |
| MapLibre + OpenFreeMap | No key, no registration | Commercial use allowed; attribution required; public instance has no SLA | Fits a free published app. Vector styles include light and dark. [OpenFreeMap](https://openfreemap.org/), [terms](https://openfreemap.org/tos/) |
| `tile.openstreetmap.org` raster | No key | Heavy or offline use forbidden; identifying User-Agent required; best-effort | Wrong default for a Play app that many people may install. [Tile usage policy](https://operations.osmfoundation.org/policies/tiles/) |
| Google Maps SDK for Android | API key; Cloud billing account required even when the Maps SDK SKU is unlimited and free | Fine legally if billing stays at zero, but the key, package restriction, and billing account are operational risk | Rejected for v1 because the brief asks for a legal map without a paid key if possible. [Maps SDK usage and billing](https://developers.google.com/maps/documentation/android-sdk/usage-and-billing), [pricing](https://developers.google.com/maps/billing-and-pricing/pricing) |
| MapTiler / other commercial OSM hosts | API key, free tier then paid | Workable later if OpenFreeMap is unavailable | Keep the style URL configurable so a provider switch does not need a rewrite. |

Implementation notes:

- Style URLs: `https://tiles.openfreemap.org/styles/liberty` and `https://tiles.openfreemap.org/styles/dark`. [Quick start](https://openfreemap.org/quick_start/)
- Prefer the stable MapLibre Native Android SDK (`org.maplibre.gl:android-sdk`) inside an `AndroidView`. MapLibre Compose is usable but still marked beta; adopt it only if the step 4 spike shows it is stable enough for pan, markers, and attribution. [MapLibre Native](https://github.com/maplibre/maplibre-native/), [MapLibre Compose](https://github.com/maplibre/maplibre-compose)
- Send a User-Agent that names PinMover and the version.
- Cache tiles. Do not add an offline city download in v1. If offline download is added later, stay inside OpenFreeMap limits: 3,000 tiles, 50 MB, 4 parallel requests, identifying User-Agent.
- Attribution: leave MapLibre attribution enabled. Settings > Licenses repeats "OpenFreeMap © OpenMapTiles Data from OpenStreetMap" and links [openstreetmap.org/copyright](https://www.openstreetmap.org/copyright). OSM attribution rules: [Attribution Guidelines](https://osmfoundation.org/wiki/Licence/Attribution_Guidelines).
- `INTERNET` is required for tiles and search. Add it in the map step, not earlier. No other network permission is required for v1.
- OpenFreeMap's terms ask the integrating developer to be 18 or older. That is an owner/account constraint, not an in-app age gate. End users may be any age the Play rating allows.

If OpenFreeMap is unreachable, the map fallback in section 4.2 is mandatory. Mocking must not depend on tiles.

## 11. Geocoding and search

Decision: **Photon** at `https://photon.komoot.io` for typeahead and reverse labels. Coordinate parsing stays local.

| Option | Autocomplete | Key | Policy fit |
| --- | --- | --- | --- |
| Photon public API | Yes, built for search-as-you-type | None | Fair use, no SLA, throttle if heavy. Acceptable for v1 with debounce, cache, and a switchable base URL. [Photon](https://photon.komoot.io/), [OSM wiki](https://wiki.openstreetmap.org/wiki/Photon) |
| Nominatim public API | Autocomplete forbidden | None | Max 1 request/second for the whole app, identifying User-Agent, must be switchable without an update. Do not use for typeahead. [Nominatim usage policy](https://operations.osmfoundation.org/policies/nominatim/) |
| Google Places / Geocoding | Yes | API key and billing | Same billing objection as Google Maps. |

Rules:

- Debounce 300 ms. Cancel in-flight requests when the query changes.
- Identify the app with User-Agent `PinMover/<version> (io.github.vkrv.pinmover)`.
- Cache successful queries in memory for the session. Do not build a permanent geocoding database.
- Bias results toward the current map center with `lat` and `lon`.
- Reverse geocode only when the user selects a pin, not on every camera idle.
- If Photon fails, coordinate entry still works. Do not silently fall back to Nominatim autocomplete.
- Show "Search data © OpenStreetMap contributors" on the search screen.
- Base URL is a constant that can change without redesigning the UI.

## 12. Play Store visual direction

Listing identity stays as recorded in [PLAN.md](PLAN.md): title `PinMover: Fake GPS Location`, testing and privacy positioning, ad-free mentioned in the full description. Metadata rules: title at most 30 characters; no "Free", "No Ads", or "Best" in the title. Sources: [Metadata](https://support.google.com/googleplay/android-developer/answer/9898842), [store listing best practices](https://support.google.com/googleplay/android-developer/answer/13393723).

Feature graphic: 1024×500, JPEG or 24-bit PNG, no alpha. Keep the pin and a cropped map in the center safe area. No device frame clutter, no ranking badges. Source: [Preview assets](https://support.google.com/googleplay/android-developer/answer/9866151).

Phone screenshots, 1080×1920 or larger, at least 4, preferably 6:

1. Map with a pin and Start mock location
2. Guided setup, mock-app step
3. Live session with Stop and restore
4. Search results for a partial place name
5. Route playback with speed and pause
6. Joystick over a neutral background, with the ongoing notification visible if the capture allows

Tablet and foldable screenshots use the expanded layout. Screenshot captions, if added outside the image, describe testing and privacy. Do not show game UI, other companies' apps being deceived, or claims that detection is bypassed.

The in-app UI in screenshots must match the shipping build. Design-QA screenshots from CI are the source for those captures.

## 13. Compose component inventory

Build these as reusable composables. Names are suggestions; keep them stable once added.

| Component | Role |
| --- | --- |
| `PinMoverTheme` | Wraps `MaterialExpressiveTheme`, dynamic color, brand fallback, light/dark |
| `PinMoverAppScaffold` | Rail or bottom bar, insets, snackbar host |
| `SetupStepScaffold` | Step indicator, title, body, primary and secondary actions |
| `ReadinessBanner` | Blocked reason plus Fix |
| `MapHomeScreen` | Map, search, sheet, live chip |
| `PinMap` | MapLibre host, pin, route polyline, attribution, tile-failure fallback |
| `MapSearchBar` | Opens search |
| `PlaceSearchScreen` | Query, results, coordinate shortcut, errors |
| `CoordinateEntrySheet` | Lat/lon fields, parser errors |
| `SelectedPinSheet` | Coordinate, favorite, Start/Stop |
| `SessionStatusChip` | Idle hidden; running, paused, joystick, restoring |
| `StartStopButton` | Hero primary control, 56 dp, loading state |
| `PlacesScreen` | Favorites and history tabs, empty states |
| `PlaceRow` | Name, coordinate, overflow |
| `RoutesScreen` | List, import, empty state |
| `RouteEditorScreen` | Waypoints, speed, loop, reverse |
| `RoutePlaybackBar` | Progress, pause, stop |
| `JoystickOverlay` | Pad, speed, collapse, close. Hosted in a window overlay, not in the activity tree |
| `SettingsScreen` | Grouped settings |
| `LicenseScreen` | Map and search attribution |
| `EmptyState` | Title, body, action |
| `PermissionRationale` | Why, Allow, Open settings |

Test tags stay in `PinMoverTestTags`. New tags use the `pinmover_` prefix. Existing step 1 and step 2 tags remain until a screen replaces them; UI tests move in the same PR as the screen.

## 14. Design-QA gate

Any pull request that changes UI, from step 3 onward, attaches screenshots and does not merge until they have been reviewed against this spec.

Required captures, on **both** CI emulator APIs (API 29 and API 36):

- Light theme
- Dark theme
- Font scale 200% (`adb shell settings put system font_scale 2.0`)

Capture at least: Map idle, Map running, setup blocked, and any new screen in that PR. CI uploads the files. The PR description links them. Review checks hierarchy, Start/Stop visibility, attribution, contrast, clipped text at 200% font, and empty or error states the PR touches.

A screenshot that shows clipped primary actions, hidden attribution, or a missing Stop control fails the gate.

## 15. Decisions that still need the owner

These are recorded so later steps do not silently guess:

1. Extra UI languages after English.
2. Whether a later release should offer Google Maps as an optional paid-key layer. v1 does not.
3. Whether to self-host Photon or OpenFreeMap if public fair-use becomes unreliable.
4. Support email and privacy-policy URL for the Play listing.
5. Play content rating answers, including the target audience. The listing must not target children.

Until those are answered, implement the defaults in this spec.
