---
trigger: model_decision
description: Canonical Cyberpunk 2077 CyberDeck HUD visual design system, WCAG wallpaper-bleed contrast governance, 3-zone anatomy, microcopy grammar, and 6 widget archetypes. Load when designing, auditing, or reviewing widget UI specs.
---

# 02 — Canonical Cyberpunk 2077 Android Widget Design System

All widgets in **Cyberdeck 2077** (`io.stambeto.cyberdeck2077`) follow one unified **Kiroshi Optical / CyberDeck HUD** visual language anchored in `docs/project/reference-designs/` (`page1.jpg`–`page4.jpg`) and `src/io/stambeto/cyberdeck2077/CyberStyle.java`.

## 1. Visual Color Tokens & Wallpaper-Bleed Contrast Governance
Home-screen widgets sit over unpredictable wallpapers from pure black OLED to pure white `#FFFFFF`. Every widget card background MUST enforce a **minimum 90% opacity floor** (`0xE6` alpha) so all text clears **WCAG 2.1 AA (≥ 4.5:1)** even over pure `#FFFFFF` wallpaper.

### Canonical Studio Tokens (Aligned with `CyberStyle.java` & Charter Audit)
| Semantic Role | `CyberStyle.java` Constant | Hex / ARGB Value | Approved Visual Role |
| :--- | :--- | :--- | :--- |
| Primary Card Surface | `BG_MAIN` (at ≥90% alpha) | `#E6080B12` / `#E60A0E16` | Outer edge-to-edge widget container fill (90% minimum alpha floor) |
| Inner Sub-Panel | `PANEL` (at ≥80% alpha) | `#CC0E1420` / `#CC111927` | Inner sub-cards, toggle tiles, calendar cells, CTA fills |
| Primary Live Cyan | `CYAN` | `#5EF6FF` (or `#38F2FF`) | Live values, active toggle frames, radial gauges, icons, headers, active progress segments (>10:1 AAA) |
| Hero White | `TEXT` | `#EBF4FA` (or `#F0F6FC`) | Hero numerical values (`10:42`, `50%`, `NETRUNNER`) (>13:1 AAA) |
| Crimson / Coral Alert | `RED` | `#EC6458` / `#FF4B63` / `#FF5C72` | Outer rim accents, hazard hatch ticks, alerts (`MASKED`, `GPS PAUSED`, `DISENGAGE`). Must stay ≥4.5:1 over white wallpaper at 90% card alpha (`#FF5C72` if 88% alpha ever required) |
| Warning Amber | `AMBER` | `#F0B429` / `#F6C343` | Solar arc, `STANDBY` / `RISK: MED` status LEDs, medium load states (>8.6:1 AAA) |
| Optimal Green | `GREEN` | `#1DB866` / `#2EE88A` | `SYS.OPTIMAL`, `LOW` exposure, `ONLINE` / `READY` status LEDs (>8.8:1 AAA) |
| Secondary Slate Text | `MUTED` | `#A9B4C8` / `#8EA3B8` | Inactive tile titles, sub-labels, sensor units (≥5.1:1 AA) |
| Footer Metadata | — | `#7E92A8` (min) | Micro-uppercase footer metadata (`MODULE // VERSION // HINT`; ≥4.75:1 at 90% alpha; never darker for text) |
| Structural Borders (Theme-Aware) | `TEAL_FRAME` / `MAROON_FRAME` | `#50949D` (Kiroshi) / `#7C2626` (Journal) | Quiet structural outer/inner borders supporting 1-tap theme switching (`PALETTE_KIROSHI` / `PALETTE_JOURNAL`) |
| Inactive / Non-Text Strokes | `OFF_UI` / `CONTROL` | `#6B7488` / `#233248` / `#2A3646` | Non-text ONLY: inactive borders, unfilled progress cells, crosshairs, dividers |

**Hard Rule:** Never use colors darker than `#7E92A8` for readable text. Support both `PALETTE_KIROSHI` and `PALETTE_JOURNAL` via `CyberStyle` border helpers.

## 2. Invariant 3-Zone Card Anatomy & Geometry
Every widget uses a strict three-zone vertical structure drawn edge-to-edge with **zero outer margin**:
1. **Zone 1 — Header Telemetry Strip (~24dp, aligned to `CyberStyle.HDR_*` metrics):**
   - Left: Uppercase cyan module title (`DOMAIN // MODULE`).
   - Right: 6-bar crimson diagonal hazard hatch (`//////`), 6dp status LED dot, and crisp status token (`SYS.OPTIMAL`, `STANDBY`, `SYNC // UTC+02`, `[OFF]`).
   - Bottom: 1dp horizontal structural rule (`HDR_DIVIDER_Y`).
2. **Zone 2 — Primary Viewport (10dp–12dp inner padding):**
   - Modular sub-cards with 45° chamfered corners, L-bracket corner reticles framing hero modules, 10-segment horizontal LED bars, 270°/360° radial arc gauges, and crisp OFF (dim slate) -> ON (glowing cyan perimeter + illuminated pill) toggle tiles.
   - Adaptive Canvas sizing: resolve live `onAppWidgetOptionsChanged` width/height in dp so circles stay circular across `2×2`, `4×1`, `4×2`, `4×3`, and `4×4` spans.
3. **Zone 3 — Footer Diagnostic Strip (16dp–18dp):**
   - Left: Micro-uppercase module/version tag (`MODULE // v1.19`).
   - Right: Action hint + trailing crimson hatch ticks.

### Typography & Microcopy Grammar
- **Canvas-drawn text:** Use `CyberStyle`'s cached `Rajdhani` typefaces (`cachedBold`, `cachedSemiBold`, `cachedMedium`) with explicit max-width clipping/ellipsizing so text never overflows at 1.0× or 1.3× font scales.
- **Native XML RemoteViews text (e.g., `TextClock`, `Chronometer`, fallback views):** Use `monospace` uppercase with strict `maxLines` and `ellipsize="end"`.
- **Night City HUD Syntax:** ALL-CAPS, space-padded double slashes (`//`) for namespaces, double colons (`::`) for secondary metadata, middle dots (`·`) for inline metrics, zero conversational prose (e.g., `GPS PAUSED · LAST // TSAR IVAN SHISHMAN ST`).

## 3. Six Canonical Widget Archetypes & Feasibility Map
Every `01-design-spec.md` MUST declare its parent archetype (A–F):
- **A. Zero-Wakeup Time & World Sync** (`CHRONO // T-77`, `CHRONO // BURGAS`, `ORBITAL // WORLD SYNC`): Prefer native `TextClock` / `AnalogClock` overlays or event-driven minute boundaries with zero screen-off wakeups. Must handle timezone changes, 12H/24H toggles, and month rollover.
- **B. Privacy & Security Command Decks** (`DATA SHARD // QR`, `BLACKWALL // SECURITY`, `CYBERWARE // QUICK TOGGLES`): Vector/lightweight Canvas primitives, native `Chronometer` countdown (`setChronometerCountDown(true)`) for timed locks/masks, OS `Settings.Panel` fallback where Android blocks silent toggles. Must specify `LOCKED/MASKED` default state and permission-denied fallbacks.
- **C. Hardware & Audio Controllers** (`AUDIO LINK // RAIL`, `SONIC // SHARD`, `HOLO // CHASSIS`): Event-driven broadcasts (`ACTION_BATTERY_CHANGED` sampled on tap/periodic sync, Bluetooth/media state). Must specify `STANDBY / BT OFF`, missing `READ_PHONE_STATE` (`-- dBm`), and tap-to-sync feedback.
- **D. Cached Telemetry & Weather Feeds** (`WX // BURGAS`, `SECTOR // BURGAS`, `CYBERPSYCHOSIS // NEURAL LOAD`): Periodic sync ≥30–60 min (`JobScheduler` / `AlarmManager` non-waking or user tap); `SECTOR` uses a cached `RGB_565` static tile with `GPS PAUSED`—never continuous background GPS. Must specify `OFFLINE / STALE` banner and permission prompts.
- **E. Launcher Grids & Quick Action Bars** (`NEURAL LINK // SELECT AI`, `SEARCH NET`, `NETRUNNER ID`): Static `updatePeriodMillis="0"`, zero polling, deep-link `PendingIntent`s. Must specify uninstalled-app fallback and long callsign truncation.
- **F. Resizable Multi-Bucket Variants:** Any resizable widget (`resizeMode="horizontal|vertical"`). Larger spans add meaningful telemetry rather than empty space; compact spans hide secondary rows while preserving **≥48×48dp** touch targets.

## 4. Mandatory Designer Deliverable: Engineer Behavioral Bullet Points
Every `01-design-spec.md` MUST include Section 3 (**MANDATORY BEHAVIORAL BULLET POINTS FOR ENGINEER**) covering:
1. Initial placement & default state
2. Primary & secondary tap targets (each ≥48×48dp, exact intent/action, optimistic UI change, `SharedPreferences` key)
3. Time / countdown mechanics (confirming zero-wakeup strategy)
4. Data refresh & battery strategy
5. Resize breakpoint behavior (min / default / max)
6. Locked / privacy / active-inactive visual transitions
7. Offline / stale data behavior
8. Permission denied / OS restriction behavior
9. Multi-instance & reboot survival
