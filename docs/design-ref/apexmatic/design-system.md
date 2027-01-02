# Lab design system

**Status:** in-progress

Dark Revolut-inspired tokens and motion for `apps/lab`. Visual language follows [Revolut on Dribbble](https://dribbble.com/revolut) (Home Appearance, Revolut 8.0): near-black asphalt canvas that eases to true black in the lower half, oversized numerals, solid colored action wells, white primary CTAs, a floating rounded tab pill, hairline separators, and springy press/enter motion.

## Related

- Client: `apps/lab/src/theme.ts`, `apps/lab/src/motion.tsx`, `apps/lab/src/haptics.ts`, `apps/lab/src/ui.tsx`, `apps/lab/src/ConfirmDialog.tsx`, `apps/lab/src/DownloadRouteSheet.tsx`, `apps/lab/src/chrome.ts`, `apps/lab/src/topFade.ts`, `apps/lab/src/CanvasBackdrop.tsx`, `apps/lab/src/BootScreen.tsx`, `apps/lab/src/boot.ts`, `apps/lab/src/BottomNav.tsx`, `apps/lab/src/BottomFrost.tsx`, `apps/lab/src/BottomFade.tsx`, `apps/lab/src/TopChrome.tsx`, `apps/lab/src/NavChrome.tsx`
- Related: [lab-app.md](../features/lab-app.md), [marketing-site.md](../features/marketing-site.md)
- Memory: [design](../ai-harness/memory/design.md). Map crashes and the arrow offset are in [bugs](../ai-harness/memory/bugs.md).

## Color

| Token | Hex | Use |
|-------|-----|-----|
| `bg` | `#000000` | Fallback canvas (overscroll, letterbox, image miss) |
| `bgAsphaltVeil` | black 28% | Wash over the generated asphalt so type stays readable |
| `bgFrost` | black 64% | Veil over the **top** backdrop blur — dense glass, titles still readable. Bottom fade uses a lighter edge wash so it stays see-through at the screen border. |
| `card` | `rgba(28, 28, 30, 0.78)` | Tappable canvas panels — asphalt shows through a little. All panel fills, including the tab pill, carry a quiet sheen (`panelGradient`, lighter at the top, mostly vertical) |
| `cardDisplay` | `rgba(0, 0, 0, 0.32)` | Read-only canvas panels (`Metric`, Watch status, Sensors, How it works, Profile progression, event lists) — black wash, more see-through than tappable `card` (78%) so canvas texture reads through |
| `cardOpaque` | `#1C1C1E` | Overlay menus and ConfirmDialog / DownloadRouteSheet — page copy must not read through |
| `cardAlt` | `#2C2C2E` | Nested wells, unselected actions |
| `tabBar` | `rgba(28, 28, 30, 0.96)` | Floating nav pill fill — barely translucent (web: backdrop blur) |
| `tabSelected` | `rgba(255, 255, 255, 0.1)` | Sliding selection bubble (fill only) |
| `tabRim` | white 14% | Even capsule outline (`box-shadow` on web, `borderWidth` native) |
| `tabMuted` | white 55% | Unselected tab icon and label |
| `text` | `#FFFFFF` | Primary copy, selected tabs |
| `lemongrass` … `danger` | (see theme) | **Score** uses `scoreColor` (≤25 danger · →success by 70 · lemongrass at 100). **Points** use `pointsColor` (0 near-white · ±50 full green/red) |
| `muted` | `#8E8E93` | Labels, kickers |
| `cta` / `onCta` | `#FFFFFF` / `#000000` | Other primary pills (not Start/Stop) |
| `lemongrass` | `#D4FF32` | Electric lemongrass mid-stop (solid fallback) |
| `lava` | `#FF4F12` | Lava orange mid-stop (solid fallback) |
| `gradients.lemongrass` | `#F6FF78 → #D4FF32 → #7BC800` | Start trip ring and label (160°) |
| `gradients.lava` | `#FFB056 → #FF4F12 → #D41000` | Legacy accent washes; Stop label uses `colors.lava` |
| `accent` | `#0666EB` | Phone well, brand blue |
| `speedingCyan` | `#00E5FF` | Speeding event well and the route at 30 km/h over the limit |
| `success` | `#32D74B` | Live / trip-in-progress |
| `warn` | `#FF9F0A` | Simulator well, accel |
| `severityLight` | `#FFD60A` | Harsh band light — yellow |
| `severityMedium` | `#FF9F0A` | Harsh band medium — orange |
| `severityHeavy` | `#FF3B30` | Harsh band heavy — red |
| `danger` | `#FF453A` | Harsh brake, destructive actions |
| `info` | `#0A84FF` | Corner and swerve events |
| `purple` | `#BF5AF2` | Jerk events |

A harsh event band (`harshToneColor`) is yellow, orange, or red. The event row and the map sheet put **1, 2, or 3** small upward chevrons in one column before Light, Medium, and Heavy. Smooth, impact, and phone-in-hand lines stay words only.

Action wells use **solid fills with white icons** when selected, not tinted outlines. **Start** and live **Stop** sit on the **tab-bar chrome** (`colors.tabBar` + `chromeGlass`, like BottomNav and the overlay **?**). Lemongrass ring and label on Start; lava ring and label on Stop. Do not flatten gradients to the mid-stop except as a fallback.

The Apexmatic mark is a **thick** closed score ring (`#0666EB`) with a solid white keystone at 1 o’clock on true black — one shape, no glow, no needle. App icons, the Android monochrome mask, and the Play feature graphic are **drawn** from that geometry via `pnpm generate-assets --only=mark` (no Gemini). Asphalt (`canvas-asphalt.jpg`) and rubber tyre marks (`canvas-rubber.jpg`) still use Gemini (`GEMINI_API_KEY`). Achievement icons are Gemini too (`pnpm generate-assets --only=achievements`); a full `pnpm generate-assets` does not rewrite them. Grid (`canvas-grid.jpg`) and Carbon (`canvas-carbon.jpg`) are drawn geometric patterns. Drops (`canvas-drops.jpg`) is a supplied raindrop photo and is not regenerated. Aurora Borealis (`canvas-aurora.jpg`) is a drawn dark sky with northern lights and stars. Asphalt only: `pnpm generate-assets --only=asphalt`. Grid only: `--only=grid`. Rubber only: `--only=rubber`. Carbon only: `--only=carbon`. Aurora only: `--only=aurora`. Do not prefix that key `EXPO_PUBLIC_`.

Every lab screen sits on that canvas: `CanvasBackdrop` is painted inside `BlurTargetView` (so native frost samples it), `resizeMode="cover"`, then `canvasFade` (texture through the top half, easing to `colors.bg` at the bottom) and `colors.bgAsphaltVeil`. The bottom frost gradient is consistent across waiting Home, active trip, Settings, Profile, and History. During a live trip, one full-screen `CanvasBackdrop` sits under the map and transparent sheet with `parallax={false}`, keeping the standard `canvasFade` at the bottom. Tab-dock softening is always shared `BottomFrost` (via `BottomFade`) — do not paint a second canvas dock gradient. Tab roots keep a soft BottomFade floor so the capsule is not hard-edged. The JPEG paints **once** (one fold plus the pull-down pad); the backdrop host is plain `colors.bg` below so a long History list never tiles the photo. Default theme is **Asphalt**. Settings → Appearance opens a secondary screen with the canvases in a two-column grid (**Asphalt**, **Grid**, **Rubber**, **Carbon**, **Drops**) — same color tokens, different JPEG. The selected card carries a small lemongrass check on its preview. **Units** sits with Theme under Appearance (`OverlaySelect` row). **Permissions** is a separate Settings section (location, background, motion, notifications). Theme and units persist together in `appearance.json` (`{ theme, units, recordingMode }`) in the lab documents archive. Missing `recordingMode` is Manual. **Trip recording** is its own Settings section (**Auto detect** On/Off `ToggleListRow`, same pill as Home — not a Mode menu). It is the first layer **inside** each page `Animated.ScrollView` (`resizeMode="cover"`). `useNavScroll` binds a native-driver `scrollY`; `CanvasBackdrop` applies a clamped lag (`canvas.parallax` ≈ 0.38) so the texture moves slower than the rows. Reduce-motion disables the lag. Spread `splitNavScroll(...).scrollProps` onto the ScrollView — do not pass `scrollY` as a native prop. Do not paint `colors.bg` on screen roots or the body — keep cards and chrome opaque (`CanvasBackdrop` owns the plain fill under the photo). At rest the status-bar band still reads as the canvas, not a solid slab.

First paint after the native splash is **only** the boot overlay (`BootScreen`) — Home, the tab bar, and Android `BlurView` snapshots stay unmounted until recordings + appearance hydrate (`bootShellReady`). That keeps the first JS frame off the full canvas + dimezis blur + Start ring. The Apexmatic mark (thick blue ring, white keystone, asphalt showing through the hole) is `boot.mark` — larger than the live dials — and sits in the textured upper half (`boot.lift`) with a large, widely tracked wordmark underneath. A hairline orbit (`boot.orbit`, quiet track, short white arc) makes the loading read at a glance; the mark itself still turns with `useRimSpin` / `motion.rimPlay`. Reduce-motion holds the orbit and the mark still. Hydration (`loadRecordings` + saved thresholds + `recover()`) plus a `boot.holdMs` beat (skipped when reduce-motion is on) then mounts Home underneath and **reveals** it: overlay opacity 1→0 and mark scale 1→`boot.exitScale` over `motion.duration.morph` (`easing.morph`; `duration.fast` when reduce-motion). Unmount the overlay when the exit finishes, then enable top/bottom frost. Do not add a spinner library.

## Type and space

System SF / Roboto (Revolut Sans is proprietary). Hero score is 64pt with tight tracking and tabular nums. Kickers are muted 13pt, screen titles 34pt (`type.display`). Every screen with a page title uses `ScreenPage`: that size, then `screen.titleGap` (`space.md`) before the first content. History, Driving profile, Settings, How it works, Appearance, Sensors, and recording detail share it. Settings section labels (Appearance, Trip recording, Sensors, Permissions, Thresholds) stay compact (`type.section`). Home has no page title. Home is two modes on one canvas: **waiting** (circular Start on tab-bar chrome with label inside, last-trip shortcut card) and **live** (Time · Score · Distance in one row under the map, Stop as a lava FAB bottom-right above the tab pill (tab-bar chrome: `colors.tabBar` + `chromeGlass`), then dials, events). Tight gaps inside the control cluster (`space.md`); live Home stacks map / stats / dials with `space.md` under the map and `space.xl` before the dials. `space.xl` before the last-trip card while waiting.

Radius: 12 / 16 / 22 / pill. Cluster spacing `xl` 32. No heavy card borders. **No scrollbars** — `useNavScroll` sets `showsVerticalScrollIndicator={false}` (and horizontal). Web also injects CSS so Chrome/Safari do not paint a bar.

Sensors live readout is **one panel per group** (GPS, axes, attitude, derived): title + unit on the header, then a typography grid. Stream GPS/IMU while the Sensors screen is open (foreground, not a trip) and while a trip runs. Open it from Settings → Sensors. It is a secondary screen (glass back, tab bar down). Panels use `colors.cardDisplay` (read-only). Do not nest `cardAlt` wells inside the panel. Side inset on those panels is tight (`12`). Long numbers stay on **one line** and shrink (`sensorValueSize` / `adjustsFontSizeToFit`) instead of wrapping.

Settings thresholds open with a **Profile** overlay dropdown (Relaxed / Standard / Sensitive; Sensitive starts selected; Custom appears after any manual edit). The menu drops under the Profile row when it fits (scrim + shadow; layout does not shift). If it would clip the screen, it opens above the row; if it is still too tall, it caps to the safe area and scrolls. Profile is the main mechanism. Individual steppers (Harsh accel, brake, and corner step by 0.1 m/s²; Impact, Phone in hand, Detector, Scoring keep their own steps) and **Reset to Sensitive** sit under a collapsed **Advanced** line (`Disclosure` in `ui.tsx`): hairline with clustered label + chevron in the middle — not a card or pill. Chevron points down when closed and up when open; default closed. Do not show those groups until Advanced is expanded. Rows are hairline steppers inside one `colors.card` — do not give each stepper its own panel. Title (+ optional unit) sits on the header; group help is a muted footer in the same card. `−` / `+` are geometrically centered stroke glyphs in `cardAlt` wells (not text — type metrics sit above the well center). Reset lives inside Advanced. **Reset to Standard** opens shared `ConfirmDialog` (frost scrim, `colors.card` panel, side-by-side **Cancel** / danger **Reset**). Do not use `Alert.alert`. Delete recording uses the same dialog; its row shows a trash glyph in `colors.danger` beside the label. Stop trip uses it with **Save** / **Don't Save** and a top-right **×** (× keeps recording; Don't Save discards). **Save** with a positive points total then shows the save toast. **Settings** is the page title (`ScreenPage`) with the **?** on that row. **Appearance** is a compact one-word section header (no kicker, no help blurb). Theme and Units share one list. Theme opens a secondary picker (Asphalt / Grid / Rubber). Units is an overlay dropdown on that same card. Convert speeding cap, min speed, impact speed drop, GPS accuracy, and reference distance in the steppers; leave accel/brake/corner/swerve/impact peak/pulse/cooldown/compound in SI.

## Home

Waiting and live share one canvas. One bottom-right **`TripMorphFab`** (tab-bar chrome: `colors.tabBar` + `chromeGlass` + `PanelFill`) crossfades lemongrass **START** ↔ lava **STOP** on its own short timing (`LABEL_MORPH_MS`, native driver). The word stays readable; reversing continues from the current frame. The page layout still follows `mode`. Manual START stays available while Auto is watching. Not the Auto detect readiness track. Surrounding chrome slides (`home.shift`) and fades; do not clip it with `maxHeight`. Collapse live metrics while idle.

### Waiting

An **Auto detect** panel (`AutoDetectPanel`, `colors.card` + `radius.lg` + `PanelFill`) sits at the top of the waiting screen on and off: AUTO kicker, short status (`Off` / activity / `Unavailable`), 5 Formula 1 style progress lights indicating drive readiness until auto start (speed, GPS accuracy, hold, and distance each contribute equally; lights illuminate in lemongrass with glow when active), and the pill toggle on the right. Tap anywhere on the panel to turn Auto on or off. Do not use RN `Switch`. One bottom-right **`TripMorphFab`** (`home.stopSize`) on tab-bar chrome stays available while waiting (`canStartManualTrip` — morphs to STOP during a live trip). When a trip starts, Auto detect fades and collapses — live Home does not show it. The last-trip shortcut (`colors.card`: score, time, distance, source, events) sits below the Auto detect panel and opens History detail. Back from that trip returns to Home. Copy stacks on the left; score and chevron sit together on the right. When a trip starts, Auto detect collapses; the last-trip card (when present) slides down and fades; live metrics slide up and fade in. Hide the card when there are no recordings. Simulator / Phone wells stay at the top on iOS Simulator / Android emulator only.

### Live

Time, score, and distance sit in **one row** right under the map (Time · Score · Distance — Sensors-style cells, muted uppercase labels, tabular values, **no** `colors.card`; equal columns, centered; Time and Distance use `colors.text`; Score uses `scoreColor`; the Score cell’s points ledger sits under the 0–100 numeral at near-peer weight (~22 vs score ~32 on Home, ~22 vs ~24 on the active-trip HUD) — not a 11–12pt caption). Do not also show a separate timer pill / `PulseDot` — one elapsed clock only. A **padded rounded map card with elevation** sits at the top of live Home (`home.liveMap`, `LiveTripMap`, `pad.backPadTop` top safe-area padding, `space.md` horizontal gutters, `radius.lg` rounded corners with `colors.tabRim` border, soft drop shadow with `elevation: 14`, and `colors.card` background; `GoogleRouteMap` is inert with `interactive={false}`, `pointerEvents="none"`, and `poiClickEnabled={false}` on `MapView` so native map gestures never intercept taps or display gray street selection rings/halos; `PressScale` wraps the whole `cardShadow` container so borders, shadow, and map scale cohesively without border detachment). Tapping the live map opens a **dedicated map-centric active trip screen** (`ActiveTripMapScreen`, secondary screen: glass back, tab bar down): the map fills the whole screen (`GoogleRouteMap`), framed with two standalone top HUD panels with zero nested capsules: horizontally centered score|points panel (enlarged non-glowing 24pt score numeral and bold 16pt points text separated by a hairline divider without kicker labels as values are self-evident) and right time/distance panel (elapsed duration and distance), omitting the LIVE badge for an open, unnested cockpit layout, a horizontal recent events ribbon rendered only when events have occurred (empty placeholder omitted, stacking newest events on the left and moving older events to the right via `activeTripRecentEvents` with auto-scroll to x:0 on new fixes), floating locate/recenter button when panned away, and standalone bottom cockpit controls: left shared `SpeedCircle` (66pt baseline; same component as Home live), center standalone G-force dial (size 148, home.gForceDial) tracking live IMU gravity vector, and right standalone STOP button with ConfirmDialog and SmoothPointsToast. In `ActiveTripMapScreen`, by default and when centered, the camera follows current user positions framed within the safe area (between the top HUD capsule / ribbon and the bottom controls) and includes the trailing 2 km of the trip (`activeTripTrailingRegion`). The route on that map uses geometry-preserving budgeted Ramer-Douglas-Peucker (`routeSimplify.ts`) plus padded viewport LOD, capped at `MAX_MAP_POLYLINE_POINTS` (200) total native vertices across visible runs. Speeding cyan is sliced from those exact vertices so a bend is never a second line that cuts the corner and event pins sit directly on the stroke. When the user moves the camera manually (pan, drag, pinch), automatic recentering stops until the user taps the floating "Locate me" button (`recenter`), which smoothly animates the camera back to the current position and trailing 2 km framing. The map and live content share the same `ScrollView` on `CanvasBackdrop`, scrolling naturally together so the background texture moves with parallax lag rather than staying frozen. The stats row sits below the map at rest. Then the live dials in **one row** (**G-force** left at `home.gForceDial`, smaller shared `SpeedCircle` at `home.speedCircle` (80) on the right — no compass on Home), and the events list. START/STOP is `TripMorphFab` (`home.stopSize`) centered below the dials. The live camera is `liveRouteRegion` (tight pad, ~45 m floor). Zoom-out eases with time constant `LIVE_FOLLOW_MS` (~1.6 s, stepped — iOS ignores `animateToRegion` duration). The white path (`colors.text`, same as History Events) is a rounded curve through the GPS samples (corners cut so bends are not straight chords; the first and last fixes stay put). The map SDK draws that curve. The full trail uploads at most once a second (`polylineCommitDue` / `LIVE_POLYLINE_COMMIT_MS`), and a two-point tip keeps the arrow on the line, so a heading tick never re-walks every vertex on the UI thread — do not `fitToCoordinates` with `liveMapFade` as bottom padding (iOS zooms out to neighborhoods). The live fix is a soft rounded accent **nav arrow** (`NavArrow`) pointing in the vehicle direction (`recentMovementHeadingDeg`, using vehicle `headingDeg` from the detector/GPS filter and holding heading when stopped, falling back to recent path bearing before a heading fix exists); rotate inside the SVG so the marker view stays a fixed square (View transforms drift on Apple Maps); keep the glyph centroid on the GPS fix (centered `NAV_ARROW` path) — do not apply a positive Apple Maps `centerOffset` (that shifts the arrow off the route); white arrow stroke by default, soft violet (`#C9B8F0`) when accuracy is ≤5 m and the ring is hidden; on Android keep the accuracy `Circle` mounted at radius 0 when hidden (unmount leaves a ghost) and remount the live Marker when precision flips so the stroke snapshot updates; when system horizontal accuracy is above 5 m (`HIGH_PRECISION_ACCURACY_M`), draw an accent accuracy circle around the live fix (`accuracyCircleRadiusM` / `Circle`), and hide it at ≤5 m; polyline overlays keep stable keys on Android to prevent OOM overlay churn, while iOS uses coordinate-tracking keys so MapKit tile caches redraw flush with the moving fix; Speed and Road are one native polyline colored with `strokeColors` (Google Maps StyleSpan / MapKit). Every stroke stays capped at `MAX_MAP_POLYLINE_POINTS` (200), live controls at `LIVE_MAP_CONTROL_POINTS` (48), and the coordinate array passed to `Polyline` stays the same object until the trail commits. Android keeps a stable polyline key so Google Maps `setPoints` updates in place. Harsh events with coordinates render as the same type-colored dots as History (`mapEventPins` / `eventLook`) on that committed trail; `smooth_km` clean kilometre interval credits do not represent a single point and are omitted from map rendering while continuing to display in the events list / ribbon; the live header is display-only (not a tappable viewer). While acquiring initial GPS fixes and preparing the map, the active trip map shows a simple pulsing card skeleton (`MapSkeleton`) with soft breathing opacity; as soon as map tiles are ready (`onMapReady`), the skeleton dissolves into the live map via a smooth cross-fade animation. G-force and `SpeedCircle` each show a locating sweep (`LocateSweep`) until moving fixes arrive. Reduce-motion holds the arc still and shortens transition cross-fades. Do not use a spinner library. History viewer camera stays `routeRegion` + `fitToCoordinates`. An auto-started trip that can still auto-stop after you park shows a blue `auto` glyph (letter A in a circle, `colors.accent`, same 44pt slot as Back, no glass circle, not `onBack`). Live Home dials are **G-force left** (`home.gForceDial`) and a smaller shared `SpeedCircle` (`home.speedCircle` 80) on the right — no compass on this row (heading lives on Sensors). `SpeedCircle` matches the active-trip map HUD: glass circle with digital speed + unit, road-sign limit badge on the lower-left, and a fetch dot beside the badge (red failed / yellow fetching / green ready). Under 3 km/h over the stamped limit the circle stays normal; 3–9 km/h over uses warn orange (border, numerals, soft wash + glow); 10+ uses danger red the same way. Sensors live readout opens from Settings → Sensors only. G-force and any remaining compass chrome use flat-modern grey convex `DialChrome`: no metal bezel; face fills `DIAL_RIM_R`; `dialFace` tokens in `theme.ts` (lit `#525256` → mid `#363639` → shade `#242427`, same family as `cardAlt`) as a user-space radial gradient with the bright apex closer to the center, slightly to the top-left toward the key light from `DialLightProvider`, a soft dome catch-light, a thin light bevel border (`dialFace.bevel`, soft on the lit side, faint on the far side) with a dark inner hairline opposite the light, and a soft contact shadow under the disc on the canvas. Reduce-motion keeps the resting top-left light. Not labeled metric cards. Sensors stays numeric for speed and shows heading there. G-force (`home.gForceDial`) uses the same grey convex dial chrome: concentric rings, colored arcs at the **inertial load** (accel at the back, brake at the front, left/right flipped vs vehicle accel — F1), center magnitude in true g, two decimals, with no leading zero under 1 (`.26`, digits on the dial center). Arc colors climb cyan → white → warn → lava → danger. Do not put separate Long. g / Lat. g cards on Home. Event peaks use harsh-band color: within norm is body text, light is `warn`, medium is `lava`, heavy is `danger`. Possible impact rows use `lava` and Front / Rear / Rollover / Direction unknown instead of a harsh band. Live Home and a History recording share `EventCard` (type well, name with points, band with peak (a speeding row shows how far that peak was over the limit, `+18 km/h`), muted clock) in one read-only `ListGroup`. The Events title row shares a compact **A | N | P** `SegmentedPill` (All / Negative / Positive). A starts selected. Positive is events that add points. Negative is events that take points off. Impact and phone rows stay on All.

### Layout tokens (`home` in `theme.ts`)

| Token | Value | Use |
|-------|-------|-----|
| `startSize` | 168 | Waiting Auto detect dial |
| `stopSize` | 88 | TripMorphFab START/STOP legacy FAB token |
| `tripPillWidth` / `tripPillHeight` | 200 / 58 | Centered TripMorphFab START/STOP pill button |
| `labelStart` / `labelStop` | 22 / 22 | START / STOP copy inside TripActionDial (line 26 / 26) |
| `ring` | 2 | Accent ring width on tab-bar chrome |
| `idleLift` | 36 | Extra bottom padding so Start sits above center |
| `shift` | 32 | How far last-trip / live chrome slides while fading |
| `heroLift` | 156 | Former top gap for live score (stats now sit in one row under the map) |
| `pickerHeight` | 44 | Simulator / Phone row |
| `helpClearance` | 52 | Trailing inset so the picker clears the overlay **?** |
| `dial` | 90 | Live speed + heading instruments (visual size; 25% over former 72) |
| `dialSlot` | 72 | Layout footprint for those slots so G-force / Events stay put |
| `gForceDial` | 148 | Live radial G-force dial (center of the live dial row) |
| `liveMap` | 256 | Full-bleed live map, flush with the top of the screen |
| `liveMapFade` | 112 | Bottom dissolve of that map into the canvas (semi-transparent) |

### Toggle tokens (`toggle` in `theme.ts`)

| Token | Value | Use |
|-------|-------|-----|
| `width` / `height` | 52 / 32 | Auto detect pill |
| `pad` | 2 | Thumb inset |
| `offTrack` | `#3A3A3C` | Off fill (must read on `colors.card`) |

## History path

Recording detail opens with a pulsing skeleton (black path well, metric tiles, event rows) until `sessionJson` is prepared, then swaps in the real content. The GPS plot stays on its own black rounded panel. A compact **Events / Speed / Road** pill sits **below that black panel** on the canvas — not in a black footer, and not over the path. Events keeps the white polyline — a rounded curve through the GPS samples, so bends are not straight chords — and orange event dots. Speeding stays on that white curve: up to 2 km/h over the limit is left white, then the stretch fades toward deep cyan (`colors.speedingCyan`) and is solid cyan at 30 km/h over. Speed and Road use the same curve, one color per segment. The first and last fixes stay on the line. Speed paints segments from GPS speed vs trip peak like a traffic map (`danger` → lava → yellow → `success` → `info`). Road paints segments from vertical IMU RMS vs trip peak (`success` → `warn` → `danger`). Tighten slot `minWidth` so the three **equal** labels fit. Do not hug-width each label — the selected well must keep the same gap to the capsule rim as the tab bar (`tabBar.selectedInset`). The 0 → peak km/h or mph (Speed, from Settings Units) or smooth → peak m/s² (Road) legend docks at the **bottom of the black plot**. Do not inset the polyline for the legend, and do not move the Events / Speed / Road pill when it appears. Tap the black plot to open a **full-bleed route map** route viewer (secondary screen, glass back, tab bar down). The same Events / Speed / Road pill floats over the map. While **Road** is selected, the whole-trip pavement label (Smooth → Rough) sits top-right over the map inside the safe area (aligned with the glass back control). A compact **A | N | P** pill (All / Negative / Positive) always sits left of Events / Speed / Road in the same row — same chrome height, vertically aligned, letter slots; A|N|P filters pins in Events and Speed. Road shows pavement coloring only — no event dots and no speeding stretch. Event pins are tappable, and so is a speeding stretch — a `colors.card` sheet above the pill shows type, score points, band, clock, peak, and speed — points and peak sit on the right of those rows, the same pair as `EventCard` via shared `pointsForListedEvent` (pins carry `level` and `peak`); map tap / × / hardware back closes it. Do not put a ScreenHeader on the map. Plot and map points come from `pathFromRecording` → `compensateDrivePath` (legacy cleanup; new trips are already gated in `pushLocation`).

## Driving profile

Tab root (tab bar up, no help control). `ScreenPage` is the title only — no kicker, no help. Compact **Week / Month / Total** `SegmentedPill` (same 2px inset, equal slots, and glide as the tab bar and Events / Speed / Road). A muted uppercase kicker **Average score** sits above the hero numeral (`type.hero`, tabular, or **—**), distance-weighted across trips in the period. `MetricGrid` is four read-only tiles: trips, distance, time, then **Points** (`formatTripPoints`, `pointsColor`: `+4 pts`, `−16 pts`, or `0 pts`). Empty period is **—**. Progression rows show label + trip count on the left and a score · points stack on the right (score ~22, points ~16 — near-peer to score, not a caption). Derived only from `lab.recordings`.

An **Achievements** row sits under the title, including when History is empty (`3 of 15`, forward chevron). The screen is secondary: glass back, tab bar down, **Earned** / **Locked** `SegmentedPill`. Each badge is the same matte-white symbol on a transparent ground (`apps/lab/assets/achievements`, `pnpm generate-assets --only=achievements`). Earned icons are full strength with the date. Locked icons are the same file at 38% opacity, with stored progress (`7 of 10`). The screen reads the saved ledger. It does not scan History.

## Bottom nav

Floating **capsule over the canvas**, not a full-width strip. `BottomNav` is `position: absolute` inside `NavChromeProvider`. One fill, one even outline, one selection bubble.

### Layout tokens (`tabBar` in `theme.ts`)

| Token | Value | Use |
|-------|-------|-----|
| `height` | 62 | Expanded bar (icons + labels) |
| `compactHeight` | 52 | Icons-only after scroll down |
| `floatInset` | 16 | Horizontal inset from the screen edge |
| `selectedInset` | 2 | Pill padding **and** gap between equal slots |
| `overlayClearance` | 128 | `ScrollView` `paddingBottom` so content can pass behind the bar |
| `fadeHeight` | 44 | Soft ease-in above the home indicator (total bottom fade = dock pad + fadeHeight) |

Bottom padding is `max(safe-area, 8) + 8` (web uses `env(safe-area-inset-bottom)`).

### Capsule

- Fill: `colors.tabBar` (96% — History copy must not read through). Radius: `radius.pill`.
- Web: `backdrop-filter: blur(40px) saturate(1.8)` and `box-shadow: 0 0 0 1px` rim + drop shadow.
- Native: `borderWidth: 1` with `colors.tabRim`. iOS draws a zero-offset black shadow around the pill. Android turns elevation off and paints that halo as soft black layers (`AndroidTabHalo`) — elevation only drops downward and disappears on the dark canvas.
- **No** top specular line, inner well border, or second nested panel.
- Waiting **START** / live **STOP** are one `TripMorphFab` in the same material as this capsule and `ChromeCircleButton`: `colors.tabBar` + `chromeGlass` + `PanelFill`, pill (`radius.pill`), lemongrass START and lava STOP crossfade in place — the standard `colors.tabRim` outline and bold centered copy. Waiting **Auto detect** adds the readiness track on the top card.

### Selection bubble

One `Animated.View` behind the slots, not a per-tab highlight that pops in and out. Compact pills (`SegmentedPill`: Events / Speed / Road, Week / Month / Total) use the same inset, gap, equal slots, and `motion.glide` via `useSlidingBubble`. Settings **Units** and **Profile** use `OverlaySelect` (scrim + shadowed menu under the trigger, flipping above and scrolling when the list would clip), not a pill.

- Fill only (`colors.tabSelected`), stadium radius, `pointerEvents: none`.
- Height follows the inner track (`top`/`bottom` 0 inside the 2px padded pill).
- Width equals one flex slot; `translateX` springs with `motion.glide`.
- Slot math: `tabBubbleFrame(trackWidth, index, count, selectedInset)` in `navScroll.ts`.
- First layout `setValue`s; later tab changes spring. JS driver (`useNativeDriver: false`) so web transform actually moves.

### Slots and labels

Four **equal `flex: 1` slots** (Home, History, Profile, Settings). Labels sit in an overlay at the bottom of the **full slot** (`numberOfLines={1}`), not inside a hug-width well — long labels like “History” must stay on one line. Profile is a person bust (`profile`); Settings is a gear (`settings`). Do not reuse the speeding gauge for Profile. Icons only `translateY` when compacting so they do not shift horizontally.

Selected rest color: `colors.text`. Unselected: `colors.tabMuted`. Newly focused **icon and label**: current color → `colors.lemongrass` over `motion.duration.fast`, then lemongrass → `colors.text` over `motion.duration.tabSettle` (`tabIconFocusColor` / `mixColor`). First mount stays white with no flash. The outgoing slot fades to muted without passing lemongrass. Reduce-motion jumps to the rest color.

### Compact / expand

`NavChromeProvider` + `useNavScroll()` (`scrollEventThrottle: 16`). `compactFromScroll`: expand at `y ≤ 16`; compact when `dy > 10`; expand when `dy < -10`. Height interpolates 62 ↔ 52 with `motion.spring`. Labels fade out by 45% progress; icons shift up 5px when expanded.

`useNavScroll` resets compact **on mount** (and when an optional `resetKey` changes) and must depend only on the stable `reset` callback — depending on the whole context re-resets every compact toggle. It also hides scroll indicators.

Keep `BottomNav` and `TopChrome` inside the provider (`useNavChrome` throws otherwise). `BottomFrost` is the reusable full-width frost under the capsule (home-indicator band), `pointerEvents: none`, z-index under the tab bar. App mounts `BottomFade`, which wires scroll progress + `navHide` into `BottomFrost`. Screens that need the same material outside NavChrome pass `height` / `opacity` / `translateY` to `BottomFrost` directly.

### Tab roots vs secondary

The capsule is visible only while a **tab root** is showing: Home canvas, History list, Driving profile, Settings. A screen is secondary when it registers `useTopChrome(onBack)` (`isSecondaryChrome`). Those screens **must** show the glass back. Current secondaries: How it works, History recording detail, Appearance, Sensors live readout, Speed limits map, Maps route viewer.

On secondary, `navHide` 0→1 over `motion.duration.base` (ease-in cubic down, `easing.enter` back up). The dock `translateY`s by `tabBar.overlayClearance` and fades out; `BottomFade` slides with it. `pointerEvents: none` while hidden. Scroll `paddingBottom` uses `stackPadBottom` instead of `overlayClearance`. Settings with the in-scroll **?** stays a tab root. Driving profile and History recording detail have no help control.

### Bottom fade

Hidden when little or no real content remains under the capsule (`contentUnderBottomChrome` — `remainingScroll` minus `tabBar.overlayClearance`, so the empty clearance pad alone does not keep the frost on). Opacity follows `fadeProgressFromScroll` on that distance so rows behind the tab bar and home indicator are **blurred but visible**. The frost stays **translucent through the screen edge** (no opaque home-indicator band). Ease the mask in over `tabBar.fadeHeight` with multi-stop alpha (`bottomFrostMask` / `bottomFrostWash` in `chrome.ts`) — do not paint a hard seam or a gray slab up through the page.

- Material: `BottomFrost` (web + native). Mask / wash / blur intensity tokens live in `chrome.ts`.
- Wiring: `BottomFade` multiplies scroll progress by secondary `navHide` and slides with the capsule.
- Web: two `backdrop-filter` layers with alpha masks plus a black wash (`bottomFadeWash`). Do not `overflow: hidden` on the fade.
- Native: same `expo-blur` + `MaskedView` stack as the top fade, but the mask never goes fully opaque at the bottom edge. Android uses the same `BlurTargetView`.
- `useNavScroll` also passes `onLayout` / `onContentSizeChange` so the frost can appear before the first scroll on a long page.

## Top chrome

Optional circular back plus a **gradient blur that appears only when content scrolls under the status bar**. Same family as the tab bar (`chrome.ts`). `TopChrome` is `position: absolute` at the top of `NavChromeProvider`. At rest the asphalt canvas is unfrosted; once the list moves under the clock, content is **blurred but visible**. Do **not** overlay a screen-name pill on scroll — large titles stay in the scroll.

### Layout tokens (`topBar` in `theme.ts`)

| Token | Value | Use |
|-------|-------|-----|
| `button` | 44 | Back / help circle |
| `pad` | 8 | Gap below the status-bar inset for the back control |
| `overlayClearance` | 60 | Extra `paddingTop` on screens that always show back (`pad + button + 8`) |
| `fadeHeight` | 12 | Hairline blend below the status bar (total fade = `insets.top + fadeHeight`) |
| `fadeReveal` | 24 | Scroll distance (px) to fully fade the frost in |

Horizontal inset matches the tab bar (`tabBar.floatInset`). The app root does **not** apply `paddingTop: insets.top` — scroll views do, via `useChromePad()`.

### Top fade

Hidden at scroll `y ≤ 0`. Opacity follows `fadeProgressFromScroll` (0 → 1 over `fadeReveal` px) so the panel only shows when content is actually beneath the notification bar. Translucent frost through the status bar — blur plus `colors.bgFrost` so titles remain **visible**. Do not paint a solid black band over the clock. The asphalt canvas **beneath** the status bar stays visible — do not extend a tinted/blurred panel into the titles.

- Web: two `backdrop-filter` layers with alpha masks plus a light black wash, no gray material. Do not `overflow: hidden` on the fade — it clips backdrop blur. Fade height is independent of the back-button dock so frost does not grow into a top panel.
- Native: one `expo-blur` `BlurView` inside a `MaskedView` whose mask is `expo-linear-gradient` (not fully opaque). `fadeMaskStop` keeps the status-bar band frosted then eases off. Android blurs the screen via `BlurTargetView` on the body. Do not stack a solid wash on top of the blur. Do not use stacked opacity slices — they band.
- `pointerEvents: none` on the fade so scrolling and taps pass through. Back sits above it and stays visible even when the frost is hidden.
- `useNavScroll` reset also zeros fade progress (tab changes / History list ↔ recording / Settings ↔ How it works).

### Chrome buttons

- No back and no help: frost only (when content is under the status bar).
- Back: 44px glass circle and chevron glyph, **left**, always visible (not tied to compact). Overlay — `useTopChrome(onBack)`. Marks the screen secondary; the tab bar slides down.
- Help: the same 44px glass circle and **?** glyph, **right**. On Home it is overlay chrome (`useTopChrome(undefined, onHelp)`) so it stays visible while waiting, hides during a live trip, and does **not** hide the tab bar. Leave a `home.helpClearance` trailing inset on the Simulator / Phone picker so that row does not sit under the overlay. Settings keeps the **?** in scroll content (`ScreenPage` trailing, vertically centered with the Settings title) so it moves with the page. Driving profile and History recording detail have no help control. A recording uses the same glass circle with a share glyph (`onShare`) top-right. Android draws the three-node share mark; iOS keeps the arrow leaving a box. The full-screen map does not. Opens How it works; hide the **?** while that screen is open. From Home or Settings, back from the guide returns to that screen.
- `useTopChrome(onBack?, onHelp?)` registers from the screen that owns the stack (Home overlay **?**, History recording detail, Settings / How it works). Handlers are ref-stabilized so inline functions are safe.
- `useNavScroll(resetKey?)` resets compact on mount and when `resetKey` changes (History list ↔ recording, Settings ↔ How it works). Reset still depends only on the stable `reset` callback plus that key — not the whole chrome context.
- Detail / How it works scroll content uses `useChromePad().detailPadTop` so copy starts below the status bar and chrome circles.

## How it works

Interactive catalog, not a static FAQ. `HOW_IT_WORKS` in `howItWorks.ts` is the source of sections (id, glyph, lead, body, points, `demo` kind). `HowItWorksDemos` renders each demo: `TripMorphFab` START ↔ STOP preview, score chips at the ⅓ factor, event + band wells, speeding cap, overlap tags, History Events/Speed/Road path, road quality, possible impact, background Always, on-device wells. Do not include the lab Simulator / Phone control. When a user-facing feature ships, append a section and add a demo renderer if the interaction is new. Do not list unreleased Phase 2+ items. Demos are local previews — they do not start a trip or change Settings.

## Motion

Implemented with React Native `Animated` (no extra native module).

| Primitive | Behavior |
|-----------|----------|
| `PressScale` | Spring to 0.96 on press |
| `ScreenEnter` | Fade + 12px rise on tab change |
| `FadeIn` | Staggered list enter |
| `AnimatedNumber` | Score (0–100) interpolates on change |
| `LiveTripPoints` | Live ledger: tween + scale pulse + green/red flash + floating `+N`/`−N` chip on delta; settles to `pointsColor`; reduce-motion tints only. Used on Home live stats, active-trip HUD, How it works score demo — not History/Profile static totals |
| `PulseDot` | Live sensor heartbeat |
| Tab bubble | `motion.glide` under the selected slot |
| Nav hide | Secondary screens: capsule slides down over `duration.base` |
| Tab focus | Newly focused icon and label: lemongrass (`duration.fast`) then white (`duration.tabSettle`) |
| Home Auto detect | On trip start, Auto detect scales to nothing over `motion.duration.slow` (`easing.standard`, native driver) without dimming or springing back. The Auto ring box stays `home.startSize`. Scales back when the trip ends. START/STOP is one bottom-right `TripMorphFab` whose label crossfades on its own; the rest of Home still follows `mode`. |
| Boot overlay | Same asphalt + Apexmatic mark; mark `useRimSpin`; fade/scale-out over `duration.morph` once `ready` |
| `ConfirmDialog` | Light-gray scrim (`dialogScrim`) + opaque card; optional top-right × (`showClose` / `onClose`); two equal pills (left cancel / Don't Save, right confirm) by default. `showCancel={false}` is a single CTA (permission purpose). `dismissible={false}` disables scrim / Escape / Android back. The modal mounts on the press — do not wait on an accessibility lookup first. Scrim fades. Card fades, scales from `motion.dialogScale` to 1, and rises `enterY` (`easing.enter`, `duration.base`), starting in modal `onShow`. Dismiss reverses over `duration.fast` (`easing.exit`), then unmounts. Reduce motion fades only. Live Home pauses the map camera and stroke while this dialog is open |
| `DownloadRouteSheet` | Same scrim, card, and appear/dismiss motion as `ConfirmDialog`; Full route / Events / Road quality rows with size; corner × like `ConfirmDialog` |
| Save toast | After **Save**, when rounded trip points are non-zero: universally mounted at root shell level (`App.tsx` / `SmoothPointsToast`, `zIndex: 100`, top anchored under status bar via `pad.backPadTop`) so it floats on top of all screens and survives screen transitions (such as closing full-screen active map to Home). Positive: lemongrass **+N**, “Nice drive. You scored N smooth points.”, `haptic("success")`. Negative: danger **−N**, “Rough drive. You scored −N points.”, `haptic("warn")`. Same card spring, ~2.8s hold, fade, and burst (ring + sparks in the accent). Reduce motion fades the card only (no burst) and still plays that haptic. Don't Save and a zero total stay quiet. |
| `haptic(kind)` | Named tactile feedback via `expo-haptics`; `PressScale` `feel` (default `tap`) |

Durations: 80 / 160 / 240 / 420 / **1400** (Home morph) / **1440** (tab focus settle) ms. Press/enter/compact springs: damping 18, stiffness 260, mass 0.8. Sliding indicators use **glide**: damping 22, stiffness 200, mass 0.9. Home layout morph uses `easing.morph` (ease-out settle bezier) — not the press spring. The START/STOP word uses `tripMorph` (`LABEL_MORPH_MS`, `easing.standard`) and is not tied to that 1400 ms layout. Centered dialogs use `easing.enter` on the way in and `easing.exit` on the way out (`dialogTransition`).

## Haptics

User-initiated only. Play through `haptic(kind)` or `PressScale feel` — do not call `expo-haptics` from screens. No-op on web. Skip already-selected wells (`feel={false}`) and re-taps of the current tab. Do not haptic incoming live events. `PressScale` plays `feel` on a **completed press**, not press-in, so scrolling a list (History) does not buzz.

| Kind | Native | Use |
|------|--------|-----|
| `tap` | Light impact | Default press (`PressScale`), rows, back, share, steppers |
| `select` | Selection | Tab change, Simulator / Phone well, Settings permission rows |
| `commit` | Medium impact | Start trip; Save on stop confirm |
| `success` | Success notification | Completed outcomes (when distinct from the press) |
| `warn` | Warning notification | Confirm reset thresholds |
| `error` | Error notification | Failed actions |
| `destroy` | Heavy impact | Confirm delete recording |

`expo-haptics` 57. Native clients need a rebuild after adding the module.

## Marketing site (`apps/www`)

The public site reuses these **tokens**, not the Apexmatic screen layout. The Apexmatic mark is the same thick ring + white keystone (`Mark.tsx`, `favicon.svg`, `og.svg`). Canvas is a CSS asphalt (grain + veil + fade to `#000`), not the lab JPEGs. It is a **background** behind copy (`z-index: 0` under `.main`). Glass cards, white CTA pills, lemongrass/lava morph ring, score colour bands, press scale 0.96, and `prefers-reduced-motion` match this document. Nav is a floating glass pill with a sliding bubble — adapted for desktop/marketing, not a four-tab bar.

## Open questions

- Whether to add Reanimated later for gesture-driven screens
