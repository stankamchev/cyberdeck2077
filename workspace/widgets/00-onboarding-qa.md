# Stage 0 Studio Onboarding Receipt — QA & Performance Auditor (`cyber-qa`)

- **Agent:** `cyber-qa` (QA & Performance Auditor)
- **Handoff Reference:** `STUDIO-S0-R1-PM2QA`
- **Stage:** `STAGE_0_ONBOARDING`
- **Timestamp (UTC):** `2026-12-23T09:59:37Z`
- **Authoritative Artifacts Inspected Directly on Disk (12/12 + Supporting Rules):**
  1. `AGENTS.md`
  2. `.agents/rules/01-handoff-protocol.md`
  3. `.agents/rules/04-qa-battery-and-test-gates.md`
  4. `.agents/agents/qa/agent.md`
  5. `docs/project/ARCHITECTURE.md`
  6. `AndroidManifest.xml`
  7. `build.sh`
  8. `src/io/stambeto/cyberdeck2077/CyberStyle.java`
  9. `docs/project/reference-designs/page1.jpg` (native vision)
  10. `docs/project/reference-designs/page2.jpg` (native vision)
  11. `docs/project/reference-designs/page3.jpg` (native vision)
  12. `docs/project/reference-designs/page4.jpg` (native vision)
  - *Cross-referenced:* `.agents/rules/02-cyberpunk-design-system.md`, `.agents/rules/03-android-widget-engineering.md`.

---

## Check 1 — App Package ID & SDK Targets (`AndroidManifest.xml`)
- **`package`:** `io.stambeto.cyberdeck2077` (`AndroidManifest.xml:3`)
- **`android:versionCode`:** `21` (`AndroidManifest.xml:4`)
- **`android:versionName`:** `1.19.0` (`AndroidManifest.xml:5`)
- **`android:minSdkVersion`:** `31` (Android 12) (`AndroidManifest.xml:7`)
- **`android:targetSdkVersion`:** `35` (Android 15) (`AndroidManifest.xml:7`)
- **Forward-Compatibility Target:** Engineered for full **Android 17 (API 37)** RemoteViews bitmap memory enforcement (`6 * W * H` bytes per `appWidgetId`) and Google Play Vitals battery enforcement (`AGENTS.md`, `docs/project/ARCHITECTURE.md`).

---

## Check 2 — Real Build System & Dependencies (`build.sh` & `docs/project/ARCHITECTURE.md`)
- **Language Level:** Pure Java compiled with `javac -source 8 -target 8` (`build.sh:18`).
- **Dependencies:** **Zero third-party dependencies, zero Gradle**, zero Kotlin/AndroidX/Glance — compiles strictly against the Android platform JAR (`$ANDROID_JAR`).
- **Toolchain (`build.sh:5-8`):**
  - Root: `SDK_TOOLCHAIN="${ANDROID_TOOLCHAIN:-/home/stambeto/.gemini/antigravity/scratch/android-toolchain}"`
  - Platform SDK: `$SDK_TOOLCHAIN/sdk/platforms/android-35/android.jar` (`android-35`)
  - Build Tools: `$SDK_TOOLCHAIN/sdk/build-tools/35.0.0` (`aapt2`, `d8`, `apksigner`)
  - JDK: `$SDK_TOOLCHAIN/jdk` (`javac`, `keytool`)
- **Build Pipeline (`./build.sh`):**
  1. `aapt2 compile --dir res -o build/resources.zip`
  2. `aapt2 link -I android.jar --manifest AndroidManifest.xml --java build/gen -A assets -o build/unsigned.apk build/resources.zip`
  3. `javac -source 8 -target 8 -classpath android.jar -d build/classes @build/sources.txt`
  4. `d8 --lib android.jar --output build/dex <class files>`
  5. `zip -q -j unsigned.apk dex/classes.dex`
  6. Keystore check / RSA-2048 auto-generation via `keytool` at `${CYBERDECK_KEYSTORE:-$ROOT/.signing/cyberdeck.keystore}`
  7. `apksigner sign` -> produces signed APK
  8. `apksigner verify --verbose Cyberdeck-2077.apk`
- **Output APK:** `Cyberdeck-2077.apk` (repo root).

---

## Check 3 — Role Authority & Top 3 Hard Prohibitions (`.agents/agents/qa/agent.md`)
- **Role Authority:** `cyber-qa` (QA & Performance Auditor) executes all **7 Mandatory QA Pillars** defined in `.agents/rules/04-qa-battery-and-test-gates.md` (1. Build/Static/Logic, 2. Visual & Multi-Launcher Fidelity, 3. Mandatory Battery & Power Audit, 4. Android 17 Memory & IPC Audit, 5. Functional/Doze/Standby/Lifecycle/Multi-Instance Edge Cases, 6. Signed APK/Picker Preview/Security, 7. Accessibility & Ergonomics). Produces `workspace/widgets/<id>/04-qa-report-rN.md` (including mandatory Section 3 Full Detailed Remediation List with **WHAT NEEDS TO BE DONE** and **WHAT IS EXPECTED** whenever any defect exists), companion handoff prompt `prompts/04-qa-to-pm-rN.md`, and owns the `qa` section of `STATE.json`.
- **Top 3 Hard Prohibitions:**
  1. **NEVER edit production Java, XML, or `build.sh` source files.**
  2. **NEVER issue a `PASS` verdict without executing and logging the mandatory Battery (Pillar 3) and Android 17 Memory (Pillar 4) checks.** If no Android device/emulator is attached via `adb`, explicitly mark device-dependent checks `BLOCKED (no adb device)` and NEVER fabricate telemetry.
  3. **NEVER command `cyber-engineer` directly to start fixing bugs; ALWAYS report strictly to `cyber-pm`.**

---

## Check 4 — Reference Design Grammar Verified (`CyberStyle.java`, Design System & `page1.jpg`–`page4.jpg`)

### A. 3-Zone HUD Anatomy (Edge-to-Edge, 0dp Outer Margin)
1. **Zone 1 — Header Telemetry Strip (~24dp, `CyberStyle.HDR_*`):** Left-aligned uppercase cyan `DOMAIN // MODULE` title (`HDR_PAD_X = 36f`, `HDR_BASELINE_Y = 52f`, `HDR_TEXT_SIZE = 25f`), right-aligned diagonal hazard hatch stripes (`//////`), glowing circular LED status dot, and monospace status token (e.g., `SYS.ONLINE`, `SYNC // UTC+02`, `[OFF]`, `RISK: LOW`, `SYS.OPTIMAL`), separated below by a hairline horizontal rule (`HDR_DIVIDER_Y = 66f`).
2. **Zone 2 — Primary Viewport:** Modular chamfered dark-glass sub-cards, corner L-bracket targeting reticles, segmented horizontal LED progress bars, 270°/360° tactical radial gauges, and crisp active-cyan vs inactive-slate toggle tiles with orientation-aware adaptive sizing (`CyberStyle.resolveWidgetDp`) so circles never stretch.
3. **Zone 3 — Footer Diagnostic Strip (~16dp–18dp):** Left-aligned micro-uppercase module/version/device metadata (`[ A059 // ASTEROIDS ]`, `CHRONO // TIME_NET v2.14`, `NAV MODULE // SECTOR_NET v2.77`, `AUDIT // 1 RISK // TAP SHIELD`) and right-aligned action hints with trailing diagonal hatch ticks.

### B. 90% Opacity Floor (Wallpaper-Bleed WCAG ≥ 4.5:1 Protection)
- **Policy:** Primary widget card surfaces enforce a **≥ 90% opacity floor (`0xE6` alpha)** so all readable text meets WCAG 2.1 AA (≥ 4.5:1) even over pure white `#FFFFFF` wallpaper (`.agents/rules/02-cyberpunk-design-system.md:11`, `.agents/rules/04-qa-battery-and-test-gates.md:15`).
- **Verified in Code (`CyberStyle.drawHudPanelMk2()`, lines 594–597):** Uses a vertical linear gradient from `0xF2` (~94.9% opacity) to `0xF7` (~96.9% opacity):
  - `PALETTE_KIROSHI`: `0xF2080C14` → `0xF7060910`
  - `PALETTE_JOURNAL`: `0xF20C0A10` → `0xF707060B`

### C. `CyberStyle.java` Exact Hex Tokens & Dual Palettes (`CyberStyle.java:23-43, 94-111`)
- **Surface & Structure Tokens:**
  - `BG_MAIN = 0xFF080B12` | `BG_DEEP = 0xFF05070C` | `PANEL = 0xFF0E1420` | `CONTROL = 0xFF233248`
  - `TEAL_FRAME = 0xFF50949D` | `MAROON_FRAME = 0xFF7C2626`
- **Text & Semantic Tokens:**
  - `TEXT = 0xFFEBF4FA` | `MUTED = 0xFFA9B4C8` | `OFF_UI = 0xFF6B7488`
  - `CYAN = 0xFF5EF6FF` | `YELLOW = 0xFFFCEE0A` | `MAGENTA = 0xFFE05AA0`
  - `RED = 0xFFEC6458` | `GREEN = 0xFF1DB866` | `AMBER = 0xFFF0B429`
- **Dual Theme Palettes (`KEY_WIDGET_PALETTE = "widget_palette"`):**
  - `PALETTE_KIROSHI = 0` (default): `frameBorderColor = 0xA650949D`, `frameCornerAccentColor = 0xCC5EF6FF`, `quietStripeColor = 0x6B50949D`, `activeHighlightColor = CYAN (0xFF5EF6FF)`
  - `PALETTE_JOURNAL = 1`: `frameBorderColor = 0xCC913337`, `frameCornerAccentColor = 0xDDCD5850`, `quietStripeColor = 0x809E3A3C`, `activeHighlightColor = YELLOW (0xFFFCEE0A)`
- **Cached Typefaces:** `Rajdhani-Bold.ttf`, `Rajdhani-SemiBold.ttf`, `Rajdhani-Medium.ttf`, `CyberMono-Medium.ttf`.

### D. Concrete Visual Motifs Directly Observed in `page1.jpg`–`page4.jpg`
1. **Header Telemetry Strip with `DOMAIN // MODULE` Title, Crimson Diagonal Hatches, LED Dot & Monospace Status:** Present across all 4 pages — e.g., `NETRUNNER ID // NC 2077` + `//////` + cyan dot + `SYS.ONLINE` and `CHRONO // BURGAS` + `//////` + green dot + `SYNC // UTC+02` (`page1.jpg`); `SECTOR // BURGAS` + `//////` + red dot + `[OFF]` (`page2.jpg`); `BLACKWALL // SECURITY` + `//////` + cyan dot + `SYS.ONLINE // ICE: ACTIVE` (`page3.jpg`); `HOLO // CHASSIS A059` + `//////` + `SYS.OPTIMAL` + green dot (`page4.jpg`).
2. **Active-Cyan Glowing Perimeter vs. Dim-Slate Inactive Control Tiles:** Clearly visible in `CYBERWARE // QUICK TOGGLES` (`page1.jpg`, where `5G NET` glows bright cyan with an illuminated `ON` pill while `TORCH`, `FOCUS`, and `LOCATION` stay dim slate `OFF`), `NEURAL LINK // SELECT AI` (`page2.jpg`, 6 chamfered AI launch tiles with vertical cyan side rails), and `BLACKWALL // SECURITY` (`page3.jpg`, where `STEALTH`, `DNS ICE`, and `VAULT LOCK` carry glowing chamfered cyan borders and `SAFE`/`ON` pills while `FIREWALL` is dim `OFF` above a crimson-bordered `DISENGAGE` button).
3. **Tactical Multi-Ring Radial Gauges, L-Bracket Targeting Reticles & Segmented LED Bars:** Observed in `CYBERPSYCHOSIS // NEURAL LOAD` (`page2.jpg`, `4h 2m OF 6H LIMIT` radial ring framed by L-brackets + 10-segment cyan bars for `INSTAGRAM`, `GEMINI`, `YOUTUBE`), `PEDOMETER // A059` and `SIGNAL // BURGAS` (`page3.jpg`, multi-ring `0%` gauge, segmented volume/exposure bars, and cyan `UPLINK FREQUENCY // LIVE WAVEFORM` oscilloscope), and `AUDIO LINK // BUDS` + `DATA SHARD // QR` + `HOLO // CHASSIS A059` + `CHRONO // T-77` (`page4.jpg`, triple radial rings, L-bracketed locked QR tile with red segmented 5-minute countdown bar, 3D wireframe hologram with leader callouts, and octagonal tactical watch dial).

---

## Check 5 — Open Documentation Gaps / Contradictions Found

1. **Manifest Cleartext Policy vs. QA Pillar 6 Security Gate (`AndroidManifest.xml:111` vs. `.agents/rules/04-qa-battery-and-test-gates.md:19`):**
   - `AndroidManifest.xml:111` sets `android:usesCleartextTraffic="true"` on `<application>`, whereas QA Pillar 6 explicitly mandates *"verify no cleartext HTTP or insecure `PendingIntent`s"*. Needs clarification/remediation whether `usesCleartextTraffic` should be disabled (`false`) or exempted for legacy features when auditing new widgets.
2. **Unprotected `android:exported="true"` Configuration Activities (`AndroidManifest.xml:146-177`):**
   - Five config activities (`SectorConfigActivity`, `QrShardConfigActivity`, `DockConfigActivity`, `OrbitalCitiesActivity`, `WidgetDetailActivity`) declare `android:exported="true"` without `<intent-filter>` or permission constraints. Relevant to QA Pillar 6 (`exported` flag verification).
3. **`docs/project/ARCHITECTURE.md` Mislabels `page1.jpg` Contents (`docs/project/ARCHITECTURE.md:22` vs. `docs/project/reference-designs/page1.jpg`):**
   - `ARCHITECTURE.md` describes `page1.jpg` as `(Core HUD: ID Banner, Chrono+Cal, Weather, Vitals, Quick Toggles, Search)`, but `page1.jpg` actually contains **5 widgets** (`NETRUNNER ID`, `CHRONO // BURGAS`, `WX // BURGAS`, `CYBERWARE // QUICK TOGGLES`, `SEARCH NET`) — **Vitals (`TelemetryWidgetProvider`) is absent** from `page1.jpg` (and from `page2.jpg`–`page4.jpg`).
4. **`CyberStyle.java` Header Constants, Font Javadoc, Palette Divider & Parameter Drift (`src/io/stambeto/cyberdeck2077/CyberStyle.java`):**
   - `HDR_PAD_X = 36f` (line 46) and Javadoc (line 306: *"Rajdhani SemiBold title at x=36"*) contradict `drawWidgetHeaderAt()` (lines 328, 332, 364), which uses `fontBold(ctx)` and hardcodes `float padX = 32f`.
   - `drawWidgetHeaderAt()` line 380 hardcodes the header divider color to `0x5550949D` (Kiroshi teal) even when `PALETTE_JOURNAL` is active.
   - `drawWidgetHeader()` / `drawWidgetHeaderAt()` accept an `int stripeColor` parameter and pass it to `drawHazardStripes()`, which ignores `color` and unconditionally substitutes `quietStripeColor()` (lines 385–388).
   - Minor: `drawTacticalMultiRing()` comment (line 720) states `48 ticks spanning 270 deg`, whereas the loop `for (int i = 0; i <= 36; i++)` (line 723) draws 37 ticks.
5. **Reference Screenshots Frame Geometry vs. `CyberStyle.java` Default Palette & Chamfers (`page1.jpg`–`page4.jpg` vs. `CyberStyle.java:39, 584-654`):**
   - `page1.jpg`–`page4.jpg` depict rounded-corner outer widget cards with crimson/maroon rims (matching Journal-style red accents; only `CHRONO // T-77` on `page4.jpg` shows a sharp rectangular + bottom-right chamfered outline), whereas `CyberStyle.java` defaults to `PALETTE_KIROSHI = 0` (`TEAL_FRAME = 0xFF50949D`) with prominent 22–30px top-left/bottom-right 45° diagonal chamfers in `drawHudPanelMk2()`.
6. **Missing `FOOTER_TEXT` Constant in `CyberStyle.java` (`.agents/rules/02-cyberpunk-design-system.md:24` vs. `CyberStyle.java`):**
   - The design system sets `#7E92A8` as the minimum readable footer metadata color, but `CyberStyle.java` defines no footer text constant (only `MUTED = 0xFFA9B4C8` and non-text `OFF_UI = 0xFF6B7488`).
7. **Minor Rounding Variance in Android 17 Budget HD+ Byte Cap (`.agents/rules/03-android-widget-engineering.md:17` vs. `.agents/rules/04-qa-battery-and-test-gates.md:17`):**
   - Exact 35% of Budget HD+ `6 * 720 * 1600` (`6,912,000` bytes) is **`2,419,200` bytes** (`2.3071 MiB`), whereas `03-android-widget-engineering.md:17` clamps against `2_422_210` bytes (`2.31 * 1024 * 1024`, 3,010 bytes higher). QA Pillar 4 will enforce the stricter `min(2_419_200, active_device_35pct)` bound when auditing bitmaps so both rules are always satisfied.

ONBOARDING_STATUS: VERIFIED_COMPLETE
