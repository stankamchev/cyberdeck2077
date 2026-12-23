# Stage 0 Studio Onboarding Receipt — `cyber-designer`

- **Agent Role:** `cyber-designer` (CyberDeck Widgets Studio — HUD Designer)
- **Handoff ID:** `STUDIO-S0-R1-PM2DESIGNER`
- **Stage:** `STAGE_0_ONBOARDING`
- **Verified Date (UTC):** `2026-12-23T09:59:36Z`
- **Authoritative Files Directly Inspected (12/12):**
  - `AGENTS.md`
  - `.agents/rules/01-handoff-protocol.md`
  - `.agents/rules/02-cyberpunk-design-system.md`
  - `.agents/agents/designer/agent.md`
  - `docs/project/ARCHITECTURE.md`
  - `AndroidManifest.xml`
  - `build.sh`
  - `src/io/stambeto/cyberdeck2077/CyberStyle.java`
  - `docs/project/reference-designs/page1.jpg` (native multimodal vision)
  - `docs/project/reference-designs/page2.jpg` (native multimodal vision)
  - `docs/project/reference-designs/page3.jpg` (native multimodal vision)
  - `docs/project/reference-designs/page4.jpg` (native multimodal vision)

---

## Check 1: App Package ID & SDK Targets (`AndroidManifest.xml`)
- **`package`:** `io.stambeto.cyberdeck2077`
- **`android:versionCode`:** `21`
- **`android:versionName`:** `1.19.0`
- **`android:minSdkVersion`:** `31` (Android 12)
- **`android:targetSdkVersion`:** `35` (Android 15)
- **Forward-Compatibility Target (`AGENTS.md` / `ARCHITECTURE.md`):** Android 17 (API 37) `RemoteViews` bitmap memory safety cap (`6 * W * H` / ≤ 2.31 MiB budget) and Google Play Vitals battery enforcement.

---

## Check 2: Real Build System & Dependencies (`build.sh` & `docs/project/ARCHITECTURE.md`)
- **Build System:** Zero Gradle; pure bash pipeline (`./build.sh`, `set -euo pipefail`).
- **Language Level:** Pure Java 8 (`javac -source 8 -target 8`).
- **Dependencies:** Zero third-party libraries (links solely against Android platform `android.jar`).
- **Toolchain (`ANDROID_TOOLCHAIN`, default `/home/stambeto/.gemini/antigravity/scratch/android-toolchain`):**
  - Platform JAR: `$SDK_TOOLCHAIN/sdk/platforms/android-35/android.jar`
  - Build Tools: `$SDK_TOOLCHAIN/sdk/build-tools/35.0.0` (`aapt2`, `d8`, `apksigner`)
  - JDK: `$SDK_TOOLCHAIN/jdk` (`javac`, `keytool`)
- **Exact Pipeline Steps:**
  1. `aapt2 compile --dir res -o build/resources.zip`
  2. `aapt2 link -I android.jar --manifest AndroidManifest.xml --java build/gen -A assets -o build/unsigned.apk build/resources.zip`
  3. `javac -source 8 -target 8 -classpath android.jar -d build/classes @build/sources.txt`
  4. `d8 --lib android.jar --output build/dex <classes>`
  5. `zip -q -j unsigned.apk dex/classes.dex`
  6. Auto-generate RSA 2048 keystore via `keytool` if missing (`${CYBERDECK_KEYSTORE:-$ROOT/.signing/cyberdeck.keystore}`), sign with `apksigner sign`, and verify with `apksigner verify --verbose`.
- **Output APK:** Signed & verified `Cyberdeck-2077.apk` at repository root.

---

## Check 3: Role Authority & Top 3 Hard Prohibitions (`.agents/agents/designer/agent.md`)
- **Role Authority:**
  - Sole owner of widget HUD design specifications (`workspace/widgets/<id>/01-design-spec.md`), including parent archetype (`A`–`F`), 3-zone HUD anatomy, exact `CyberStyle`/hex/opacity tokens supporting both `PALETTE_KIROSHI` and `PALETTE_JOURNAL`, min/default/max grid breakpoints, Night City microcopy grammar, asset/bitmap budget strategy (≤ 2.31 MiB), all degraded/edge-case visual states, and mandatory **Section 3: Engineer Behavioral Bullet Points** (≥48×48dp tap targets, interaction outcomes, `SharedPreferences` keys, zero-wakeup timer/refresh rules, and error/offline/permission-denied/multi-instance/reboot behaviors).
  - Sole writer of the `design` section in `STATE.json`.
  - Delivers specs and handoff prompts (`prompts/01-designer-to-pm.md`) **to `cyber-pm` ONLY** for Founder approval before any engineering begins.
- **Top 3 Hard Prohibitions:**
  1. **NEVER edit Java, XML, or `build.sh` production code.**
  2. **NEVER design effects impossible or battery-hostile in Android `RemoteViews`** (continuous frame animations, live per-second polling, blur shaders, uncached background GPS).
  3. **NEVER drop card surface opacity below 90% (`0xE6`) over light wallpapers, and never use text colors darker than `#7E92A8`.**
  *(Also enforced: NEVER add outer margins outside widget cell bounds — fill edge-to-edge; NEVER send designs directly to `cyber-engineer` — ALWAYS route through `cyber-pm` for Founder approval.)*

---

## Check 4: Reference Design Grammar Verified

### 4.1 Invariant 3-Zone HUD Anatomy (Edge-to-Edge, Zero Outer Margin)
1. **Zone 1 — Header Telemetry Strip (~24dp; `CyberStyle` `HDR_PAD_X = 36f`, `HDR_BASELINE_Y = 52f`, `HDR_DIVIDER_Y = 66f`, `HDR_TEXT_SIZE = 25f`):**
   - Left: Uppercase cyan module title (`DOMAIN // MODULE`).
   - Right: Diagonal hazard hatch (`//////`), glowing ~6dp status LED dot, and uppercase monospace status token (`SYS.ONLINE`, `SYNC // UTC+02`, `[OFF]`, `RISK: LOW`, `SYS.OPTIMAL`).
   - Bottom: 1dp horizontal structural rule (`HDR_DIVIDER_Y`).
2. **Zone 2 — Primary Viewport (10dp–12dp inner padding):**
   - Asymmetric 45° chamfered sub-cards, L-bracket targeting reticles framing gauges/QR/modules, segmented horizontal LED bars, 270°/360° radial arc gauges, and crisp OFF (dim slate) → ON (illuminated cyan perimeter + active pill) toggle tiles; adaptive Canvas sizing via `CyberStyle.resolveWidgetDp(...)`.
3. **Zone 3 — Footer Diagnostic Strip (16dp–18dp):**
   - Left: Micro-uppercase module/version tag (`MODULE // v...`).
   - Right: Action hint + trailing diagonal hatch ticks.

### 4.2 90% Opacity Floor & WCAG 2.1 Wallpaper-Bleed Contrast Governance
- Primary outer card surface MUST enforce a **≥90% opacity floor (`0xE6` alpha minimum)** (`CyberStyle.drawHudPanelMk2` renders `0xF2`→`0xF7`, ~95%–97% alpha) so all text clears **WCAG 2.1 AA (≥4.5:1)** even over pure `#FFFFFF` wallpaper.
- Inner sub-panels enforce **≥80% opacity (`0xCC` alpha minimum)**.
- **Readable text floor:** Never darker than `#7E92A8` (footer metadata ≥4.75:1 at 90% card alpha). Darker tones (`OFF_UI = #6B7488`, `CONTROL = #233248`) are restricted strictly to non-text structural strokes, unfilled cells, crosshairs, and dividers.
- Night City HUD microcopy: ALL-CAPS, space-padded `//` namespaces, `::` secondary metadata, `·` inline metrics, zero conversational prose.

### 4.3 `CyberStyle.java` Exact Hex Tokens & Dual Palettes
- **Core Constants (`CyberStyle.java`):**
  - Surfaces & Controls: `BG_MAIN = 0xFF080B12`, `BG_DEEP = 0xFF05070C`, `PANEL = 0xFF0E1420`, `CONTROL = 0xFF233248`
  - Text & Neutral UI: `TEXT = 0xFFEBF4FA`, `MUTED = 0xFFA9B4C8`, `OFF_UI = 0xFF6B7488`
  - Accents & Semantics: `CYAN = 0xFF5EF6FF`, `YELLOW = 0xFFFCEE0A`, `MAGENTA = 0xFFE05AA0`, `RED = 0xFFEC6458`, `GREEN = 0xFF1DB866`, `AMBER = 0xFFF0B429`
  - Structural Frame Tokens: `TEAL_FRAME = 0xFF50949D`, `MAROON_FRAME = 0xFF7C2626`
- **Dual Palettes (`SharedPreferences` `"cyberdeck_prefs"`, key `"widget_palette"`):**
  - `PALETTE_KIROSHI (0)` (default): `frameBorderColor() = 0xA650949D`, `frameCornerAccentColor() = 0xCC5EF6FF`, `quietStripeColor() = 0x6B50949D`, `activeHighlightColor() = CYAN (0xFF5EF6FF)`, panel gradient `0xF2080C14`→`0xF7060910`.
  - `PALETTE_JOURNAL (1)`: `frameBorderColor() = 0xCC913337`, `frameCornerAccentColor() = 0xDDCD5850`, `quietStripeColor() = 0x809E3A3C`, `activeHighlightColor() = YELLOW (0xFFFCEE0A)`, panel gradient `0xF20C0A10`→`0xF707060B`.
- **Cached Typefaces:** `fonts/Rajdhani-Bold.ttf`, `fonts/Rajdhani-SemiBold.ttf`, `fonts/Rajdhani-Medium.ttf`, `fonts/CyberMono-Medium.ttf`.

### 4.4 Concrete Visual Motifs Directly Observed in `page1.jpg`–`page4.jpg`
1. **Binary Active-Glow vs. Dim-Slate Toggle Cards (`page1.jpg` `CYBERWARE // QUICK TOGGLES` & `page3.jpg` `BLACKWALL // SECURITY`):** Inactive controls (`TORCH`, `FOCUS`, `LOCATION`, `FIREWALL`) sit in dark recessed borders with grey `OFF` switch pills, while active states (`5G NET`, `STEALTH`, `DNS ICE`, `VAULT LOCK`) trigger a full luminous cyan chamfered border glow, glowing vector glyph, and bright cyan `ON`/`SAFE` pill.
2. **Targeting L-Bracket Reticles Framing Circular Gauges & Sensitive Payloads (`page2.jpg` `CYBERPSYCHOSIS // NEURAL LOAD`, `page3.jpg` `AUDIO // BUDS` & `PEDOMETER // A059`, `page4.jpg` `DATA SHARD // QR` & `AUDIO LINK // BUDS`):** Primary radial progress arcs (270°/360° with outer tick scales) and the masked QR matrix (`LOCKED / TAP TO SHOW`) are consistently anchored by thin 4-corner L-brackets that visually isolate the focal metric/payload.
3. **Segmented Horizontal LED Telemetry Bars (`page1.jpg` `CHRONO // BURGAS` & `WX // BURGAS`, `page2.jpg` `NEURAL LOAD`, `page3.jpg` `BLACKWALL` & `SIGNAL // BURGAS`, `page4.jpg` `DATA SHARD // QR` & `HOLO // CHASSIS`):** Quantized rectangular/slanted LED cells convey progress, precipitation probability, battery core charge, 5-minute QR privacy timer decay, and security exposure (`SECURE` green → `CRITICAL` red).
4. **Holographic Wireframe & Cached Tactical Map Viewports with Callout Leaders (`page2.jpg` `SECTOR // BURGAS` & `page4.jpg` `HOLO // CHASSIS A059`):** `SECTOR // BURGAS` embeds a dark blue-tinted cached vector map with concentric radar rings around a coral `HOME` pin above a `|| GPS PAUSED` status bar + `OPEN MAPS` CTA; `HOLO // CHASSIS` centers a tilted isometric wireframe phone hovering over concentric cyan projection rings with dotted horizontal leader lines linking to 4 corner metrics (`BATTERY CORE`, `5G UPLINK`, `NEURAL RAM`, `STORAGE`).

---

## Check 5: Open Documentation Gaps / Contradictions Found
1. **`docs/project/ARCHITECTURE.md` vs. `docs/project/reference-designs/page1.jpg`:** `ARCHITECTURE.md` (line 22) lists `Vitals` among the widgets on `page1.jpg` (`Core HUD: ID Banner, Chrono+Cal, Weather, Vitals, Quick Toggles, Search`), but direct visual inspection of `page1.jpg` shows 5 widgets (`NETRUNNER ID`, `CHRONO // BURGAS`, `WX // BURGAS`, `CYBERWARE // QUICK TOGGLES`, `SEARCH NET`) — **Vitals (`TelemetryWidgetProvider`) is not shown on `page1.jpg`**.
2. **`CyberStyle.java` Header Constant/Javadoc vs. Implementation:** `CyberStyle.java` defines `HDR_PAD_X = 36f` (line 46) and its Javadoc states `x=36` and `Rajdhani SemiBold` (line 306), whereas `drawWidgetHeaderAt()` hardcodes `padX = 32f` (line 332) and draws the title with `fontBold(ctx)` (lines 328, 364).
3. **Hazard Stripe Color Parameter Overridden in `CyberStyle.java` vs. Design System:** `.agents/rules/02-cyberpunk-design-system.md` (line 34) specifies a "6-bar crimson diagonal hazard hatch" (matching the crimson stripes visible across `page1.jpg`–`page4.jpg`), whereas `CyberStyle.drawHazardStripes()` (lines 385–392) ignores its `int color` argument and always substitutes `quietStripeColor()` (`0x6B50949D` muted teal in `PALETTE_KIROSHI`, `0x809E3A3C` muted maroon in `PALETTE_JOURNAL`).
4. **Outer Card Corner Geometry in Reference Screenshots vs. `CyberStyle.drawHudPanelMk2()`:** Most cards in `page1.jpg`–`page4.jpg` display rounded outer corners with a subtle top/bottom crimson rim glow (and `CHRONO // T-77` on `page4.jpg` uses 90° corners), whereas `CyberStyle.drawHudPanelMk2()` (lines 584–654) renders asymmetric 45° chamfered Top-Left & Bottom-Right outer corners with a single 1.8px `TEAL_FRAME`/`MAROON_FRAME` hairline border (note: inner sub-panels in `page1.jpg`–`page4.jpg` do use 45° chamfers).
5. **Blur Shader Wording vs. Existing `CyberStyle.java` Canvas `BlurMaskFilter`:** `.agents/agents/designer/agent.md` (line 28) prohibits designing "blur shaders" in `RemoteViews`, whereas `CyberStyle.java` uses software Canvas `BlurMaskFilter` in `drawNeonText()`, `drawGlowPath()`, `drawGlowLine()`, `drawGlowingSegmentedBar()`, and `drawTacticalMultiRing()`. Worth confirming that the prohibition targets runtime `RemoteViews` / `RenderEffect` glass-blur shaders while existing `CyberStyle` Canvas glow helpers remain permitted.
6. **`AndroidManifest.xml` Comment Discrepancies:** `WeatherWidgetProvider` is commented `(2x2)` (line 314) though rendered at `4×2` in `page1.jpg`; widget comments are numbered 1–22 with numbers 7 and 18 skipped (total count of 20 providers matches `ARCHITECTURE.md`).

ONBOARDING_STATUS: VERIFIED_COMPLETE
