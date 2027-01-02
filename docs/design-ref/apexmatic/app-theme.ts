export const colors = {
  bg: "#000000",
  /** Black wash over the generated asphalt canvas so type stays readable. */
  bgAsphaltVeil: "rgba(0, 0, 0, 0.28)",
  /** Tappable canvas panels — asphalt shows through a little. */
  card: "rgba(28, 28, 30, 0.78)",
  /** Read-only canvas panels — black wash, more see-through than tappable `card`. */
  cardDisplay: "rgba(0, 0, 0, 0.32)",
  /** Menus and dialogs over a scrim — stay solid so page copy does not read through. */
  cardOpaque: "#1C1C1E",
  cardAlt: "#2C2C2E",
  line: "rgba(255, 255, 255, 0.08)",
  text: "#FFFFFF",
  muted: "#8E8E93",
  cta: "#FFFFFF",
  onCta: "#000000",
  accent: "#0666EB",
  accentDim: "rgba(6, 102, 235, 0.18)",
  /** Electric lemongrass mid-stop — solid fallback. */
  lemongrass: "#D4FF32",
  /** Lava orange mid-stop — solid fallback. */
  lava: "#FF4F12",
  success: "#32D74B",
  warn: "#FF9F0A",
  warnDim: "rgba(255, 159, 10, 0.18)",
  /** Harsh band: light. Yellow, distinct from the amber `warn` used elsewhere. */
  severityLight: "#FFD60A",
  /** Harsh band: medium. Orange. */
  severityMedium: "#FF9F0A",
  /** Harsh band: heavy. Red. */
  severityHeavy: "#FF3B30",
  danger: "#FF453A",
  dangerDim: "rgba(255, 69, 58, 0.18)",
  info: "#0A84FF",
  infoDim: "rgba(10, 132, 255, 0.18)",
  /** Speeding on the route just above the 2 km/h forgive band. */
  speedingCyanLight: "#7EF8FF",
  /** Speeding on the route at 30 km/h over the limit and above. */
  speedingCyan: "#00E5FF",
  purple: "#BF5AF2",
  tabBar: "rgba(28, 28, 30, 0.96)",
  tabSelected: "rgba(255, 255, 255, 0.1)",
  tabRim: "rgba(255, 255, 255, 0.14)",
  tabMuted: "rgba(255, 255, 255, 0.55)",
  onFill: "#FFFFFF",
  /** Black veil over chrome frost — dense glass, not a solid slab. */
  bgFrost: "rgba(0, 0, 0, 0.64)",
  /** Dialog veil. Light gray, not black — a dark wash disappears into the asphalt. */
  dialogScrim: "rgba(196, 200, 208, 0.55)",
};

/** Asphalt is fully visible through the top half of the screen, then eases to true black. */
export const canvasFade = {
  colors: ["rgba(0, 0, 0, 0)", "rgba(0, 0, 0, 0)", "#000000"] as const,
  locations: [0, 0.5, 1] as const,
};

/** Extra canvas above the fold so a rubber-band pull-down never shows a hard edge. */
export const canvas = {
  overscrollMin: 360,
  overscrollRatio: 0.5,
  /**
   * On-screen scroll fraction for the canvas texture (rows move at 1).
   * Driven by a native-driver translate inside `CanvasBackdrop`.
   */
  parallax: 0.38,
} as const;

export function canvasOverscrollPad(viewportHeight: number): number {
  return Math.max(canvas.overscrollMin, Math.round(viewportHeight * canvas.overscrollRatio));
}

/** Diagonal wash used by Start / Stop rings and labels. */
export const accentTilt = { start: { x: 0.15, y: 0 }, end: { x: 0.85, y: 1 } } as const;

/** Three-stop washes for the Home accents. Mid-stop matches `colors.lemongrass` / `colors.lava`. */
export const gradients = {
  lemongrass: ["#F6FF78", "#D4FF32", "#7BC800"],
  lava: ["#FFB056", "#FF4F12", "#D41000"],
} as const;

export type AccentName = keyof typeof gradients;

export function cssLinearGradient(stops: readonly string[], deg = 160): string {
  return `linear-gradient(${deg}deg, ${stops.join(", ")})`;
}

function clamp01(t: number): number {
  return Math.min(1, Math.max(0, t));
}

function parseHexRgb(hex: string): { r: number; g: number; b: number } {
  const n = hex.replace("#", "");
  return {
    r: Number.parseInt(n.slice(0, 2), 16),
    g: Number.parseInt(n.slice(2, 4), 16),
    b: Number.parseInt(n.slice(4, 6), 16),
  };
}

function hexByte(n: number): string {
  return Math.round(n).toString(16).padStart(2, "0").toUpperCase();
}

type Rgba = { r: number; g: number; b: number; a: number };

function parseCssColor(color: string): Rgba {
  if (color.startsWith("#")) {
    return { ...parseHexRgb(color), a: 1 };
  }
  const match = /^rgba?\(\s*([\d.]+)\s*,\s*([\d.]+)\s*,\s*([\d.]+)(?:\s*,\s*([\d.]+))?\s*\)$/.exec(color);
  if (!match) {
    throw new Error(`Unsupported color: ${color}`);
  }
  return {
    r: Number(match[1]),
    g: Number(match[2]),
    b: Number(match[3]),
    a: match[4] == null ? 1 : Number(match[4]),
  };
}

function formatCssColor(color: Rgba): string {
  if (color.a >= 0.999) {
    return `#${hexByte(color.r)}${hexByte(color.g)}${hexByte(color.b)}`;
  }
  const alpha = Math.round(color.a * 1000) / 1000;
  return `rgba(${Math.round(color.r)}, ${Math.round(color.g)}, ${Math.round(color.b)}, ${alpha})`;
}

/** Mix two `#RRGGBB` or `rgba()` colors. `t` is clamped to 0–1. */
export function mixColor(from: string, to: string, t: number): string {
  const u = clamp01(t);
  const a = parseCssColor(from);
  const b = parseCssColor(to);
  return formatCssColor({
    r: a.r + (b.r - a.r) * u,
    g: a.g + (b.g - a.g) * u,
    b: a.b + (b.b - a.b) * u,
    a: a.a + (b.a - a.a) * u,
  });
}

/** Mix two `#RRGGBB` colors. `t` is clamped to 0–1. */
export function mixHex(from: string, to: string, t: number): string {
  return mixColor(from, to, t);
}

/** Quiet sheen on panels and the tab pill. Mostly top to bottom, with a slight lean. */
export const panelSheen = {
  lift: 0.03,
  start: { x: 0.4, y: 0 },
  end: { x: 0.6, y: 1 },
} as const;

export function panelGradient(base: string): [string, string] {
  return [mixColor(base, "#FFFFFF", panelSheen.lift), base];
}

/** Tab focus color: 0 muted, 1 lemongrass, 2 white. */
export function tabIconFocusColor(phase: number): string {
  const p = Math.min(2, Math.max(0, phase));
  if (p <= 1) {
    return mixColor(colors.tabMuted, colors.lemongrass, p);
  }
  return mixColor(colors.lemongrass, colors.text, p - 1);
}

/** Mix matching gradient stops. Used to morph lemongrass → lava on one ring. */
export function mixStops(from: readonly string[], to: readonly string[], t: number): string[] {
  const len = Math.min(from.length, to.length);
  const next: string[] = [];
  for (let i = 0; i < len; i += 1) {
    const a = from[i];
    const b = to[i];
    if (a == null || b == null) {
      continue;
    }
    next.push(mixHex(a, b, t));
  }
  return next;
}

export const space = {
  xs: 8,
  sm: 12,
  md: 20,
  lg: 24,
  xl: 32,
};

/** In-scroll page titles (`ScreenPage` / default `ScreenHeader`). */
export const screen = {
  titleGap: space.md,
};

export const radius = {
  sm: 12,
  md: 16,
  lg: 22,
  pill: 999,
  well: 32,
};

export const type = {
  kicker: 13,
  title: 17,
  display: 34,
  hero: 64,
  section: 20,
  body: 15,
  caption: 13,
};

export const motion = {
  duration: {
    instant: 80,
    fast: 160,
    base: 240,
    slow: 420,
    /** Start ↔ Auto-detect status slide. */
    watchSlide: 900,
    morph: 1400,
    /** Lemongrass → white after a newly focused tab icon and label. */
    tabSettle: 1440,
  },
  pressScale: 0.96,
  enterY: 12,
  /** Centered dialog card scale before it settles at 1. */
  dialogScale: 0.92,
  spring: {
    damping: 18,
    stiffness: 260,
    mass: 0.8,
  },
  glide: {
    damping: 22,
    stiffness: 200,
    mass: 0.9,
  },
  /** Hold / sweep lengths (ms) for one Start/Stop rim revolution — uneven on purpose. */
  rimPlay: [1960, 340, 1540, 480, 2280, 260, 1720] as const,
};

/** Named haptic roles. Play with `haptic(kind)` — never call `expo-haptics` ad hoc. */
export const haptics = {
  tap: { channel: "impact", style: "light" },
  select: { channel: "selection" },
  commit: { channel: "impact", style: "medium" },
  success: { channel: "notification", style: "success" },
  warn: { channel: "notification", style: "warning" },
  error: { channel: "notification", style: "error" },
  destroy: { channel: "impact", style: "heavy" },
} as const;

export type HapticKind = keyof typeof haptics;

/** Cumulative 0→1 stops for `motion.rimPlay` so color lingers then jumps. */
export function rimPlayStops(durations: readonly number[] = motion.rimPlay): number[] {
  const total = durations.reduce((sum, ms) => sum + ms, 0);
  if (total <= 0) {
    return durations.map(() => 1);
  }
  let acc = 0;
  return durations.map((ms) => {
    acc += ms;
    return acc / total;
  });
}

export const tabBar = {
  height: 62,
  compactHeight: 52,
  floatInset: 16,
  selectedInset: 2,
  overlayClearance: 128,
  /** Extra height above the home-indicator pad so the frost eases in (not a hard seam). */
  fadeHeight: 44,
};

export const topBar = {
  button: 44,
  pad: 8,
  overlayClearance: 60,
  fadeHeight: 12,
  fadeReveal: 24,
};

/** Home waiting / live trip chrome. */
export const home = {
  startSize: 168,
  /** Morphing Start/Stop FAB size (bottom-right above the tab pill). */
  stopSize: 88,
  /** Start/Stop pill button dimensions. */
  tripPillWidth: 200,
  tripPillHeight: 58,
  ring: 2,
  idleLift: 36,
  /** Label size inside StartDial / StopDial chrome circles. */
  labelStart: 22,
  labelStop: 22,
  labelStartLine: 26,
  labelStopLine: 26,
  /** Distance last-trip / live chrome travels while fading. */
  shift: 32,
  /** Kept as a layout reference; live Time/Score/Distance sit in one row under the map. */
  heroLift: 156,
  /** Simulator / Phone row. */
  pickerHeight: topBar.button,
  /** Trailing inset so that row does not sit under the overlay ?. */
  helpClearance: topBar.button + space.xs,
  /** Auto detect panel layout height when idle. */
  autoPanel: 62,
  /** Heading compass face size (Sensors / reserved). */
  dial: 90,
  /** Layout footprint kept as a token; live dials top-align at their own sizes. */
  dialSlot: 72,
  /** Live Home `SpeedCircle` (map HUD keeps the 66 baseline). */
  speedCircle: 80,
  /** Live F1-style radial G-force dial (spans the Long/Lat row). */
  gForceDial: 148,
  /** Live trip map header (full-bleed, including the status-bar band). */
  liveMap: 256,
  /** Bottom of the live map dissolves into the canvas (semi-transparent). */
  liveMapFade: 112,
};

/** Home Auto detect switch — custom pill, not RN `Switch`. */
export const toggle = {
  width: 52,
  height: 32,
  pad: 2,
  offTrack: "#3A3A3C",
} as const;

/**
 * Live dial face — flat modern grey, convex. Lit stop faces the key light
 * (`DialLightProvider`), shade stop the far edge. Same greys as `cardAlt` /
 * `cardOpaque` / `toggle.offTrack` so the dials sit in the card family.
 */
export const dialFace = {
  /** Bright dome apex closer to center slightly to top-left. */
  lit: "#525256",
  mid: "#363639",
  shade: "#242427",
  /** Distance in vb units from center (50, 50) toward the key light (slightly top-left). */
  apexOffset: 6.5,
  /** Soft dome sheen at the apex (white, 0–1 opacity) and its radius (vb). */
  sheen: 0.14,
  sheenR: 46,
  /**
   * Light bevel border around the face (vb units / white opacity). Brightest
   * toward the key light, fading around the far side — reads as a convex lip.
   */
  bevel: 1.4,
  bevelLit: 0.32,
  bevelMid: 0.22,
  bevelFar: 0.14,
  /** Dark hairline just inside the bevel on the far side (black opacity). */
  edgeShade: 0.12,
  /** Contact shadow under the disc on the canvas (opacity). */
  drop: 0.35,
} as const;

/** First-paint overlay before Home. Same asphalt; mark exits over `motion.duration.morph`. */
export const boot = {
  /** Thick brand ring — larger than the live dials. */
  mark: 236,
  /** Hairline loading orbit outside the mark. */
  orbit: 268,
  orbitStroke: 6,
  /** Lit fraction of the orbit. */
  orbitSpan: 0.4,
  orbitMs: 3600,
  wordmark: 32,
  wordmarkTracking: 5.2,
  /** Shifts the lockup into the textured upper half. */
  lift: 72,
  holdMs: 1600,
  enterScale: 0.96,
  exitScale: 0.92,
  zIndex: 40,
} as const;
