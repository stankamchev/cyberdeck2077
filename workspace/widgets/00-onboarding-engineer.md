---
handoff_id: "STUDIO-S0-R1-PM2ENGINEER"
agent: "cyber-engineer"
role: "Senior Pure Java Android Widget Engineer"
stage: "STAGE_0_ONBOARDING"
timestamp_utc: "2026-12-23T10:01:00Z"
---

# Stage 0 Studio Onboarding Receipt — `cyber-engineer`

## Authoritative Artifacts Verified Directly on Disk
1. `AGENTS.md`
2. `.agents/rules/01-handoff-protocol.md`
3. `.agents/rules/02-cyberpunk-design-system.md`
4. `.agents/rules/03-android-widget-engineering.md`
5. `.agents/agents/engineer/agent.md`
6. `docs/project/ARCHITECTURE.md`
7. `AndroidManifest.xml`
8. `build.sh`
9. `src/io/stambeto/cyberdeck2077/CyberStyle.java`
10. `docs/project/reference-designs/page1.jpg` (inspected via native vision)
11. `docs/project/reference-designs/page2.jpg` (inspected via native vision)
12. `docs/project/reference-designs/page3.jpg` (inspected via native vision)
13. `docs/project/reference-designs/page4.jpg` (inspected via native vision)

---

## Check 1 — App Package ID & SDK Targets (`AndroidManifest.xml`)
- **`package`:** `io.stambeto.cyberdeck2077` (`AndroidManifest.xml:3`)
- **`android:versionCode`:** `21` (`AndroidManifest.xml:4`)
- **`android:versionName`:** `"1.19.0"` (`AndroidManifest.xml:5`)
- **`android:minSdkVersion`:** `31` (Android 12) (`AndroidManifest.xml:7`)
- **`android:targetSdkVersion`:** `35` (Android 15) (`AndroidManifest.xml:7`)
- **Forward Compatibility Mandate:** Engineered for full **Android 17 (API 37)** `RemoteViews` per-`appWidgetId` bitmap memory safety (`6 * W * H` cap; studio ceiling `<= 2.31 MiB` and `<= 35%` of active device `6 * W * H`) and Google Play Vitals battery enforcement (`AGENTS.md:6`, `.agents/rules/03-android-widget-engineering.md:14-38`).

---

## Check 2 — Real Build System & Dependencies (`build.sh` & `docs/project/ARCHITECTURE.md`)
- **Language & Dependencies:** Pure Java compiled with `javac -source 8 -target 8`, **zero Gradle, zero Kotlin, zero AndroidX/Glance, zero third-party dependencies** (`build.sh:18`, `docs/project/ARCHITECTURE.md:7`).
- **Toolchain Path (`build.sh:5-8`):**
  - Root: `ANDROID_TOOLCHAIN` defaulting to `/home/stambeto/.gemini/antigravity/scratch/android-toolchain`
  - Platform JAR: `$SDK_TOOLCHAIN/sdk/platforms/android-35/android.jar`
  - Build Tools: `$SDK_TOOLCHAIN/sdk/build-tools/35.0.0` (`aapt2`, `d8`, `apksigner`)
  - JDK: `$SDK_TOOLCHAIN/jdk` (`javac`, `keytool`)
- **Exact Build & Verification Pipeline (`./build.sh`):**
  1. `aapt2 compile --dir res -o build/resources.zip`
  2. `aapt2 link -I android.jar --manifest AndroidManifest.xml --java build/gen -A assets -o build/unsigned.apk build/resources.zip`
  3. `javac -source 8 -target 8 -classpath android.jar -d build/classes @build/sources.txt`
  4. `d8 --lib android.jar --output build/dex <all .class files>`
  5. `zip -q -j unsigned.apk dex/classes.dex`
  6. `apksigner sign` using `CYBERDECK_KEYSTORE` (default `.signing/cyberdeck.keystore`, auto-generated RSA 2048 via `keytool` if absent)
  7. `apksigner verify --verbose Cyberdeck-2077.apk`
- **Output Artifact:** Signed and verified `Cyberdeck-2077.apk` at repository root (`build.sh:31-34`).

---

## Check 3 — Role Authority & Top 3 Hard Prohibitions (`.agents/agents/engineer/agent.md`)
- **Role Authority (`cyber-engineer`):**
  - Implement Founder-approved Pure Java Android `AppWidgetProvider`s, Canvas rendering via `CyberStyle.java`, `res/xml/*` provider metadata, `res/layout/*` layouts/previews, `AndroidManifest.xml` wiring, and `SharedPreferences` (`cyberdeck_prefs`) persistence with per-`appWidgetId` isolation.
  - Verify builds with `./build.sh` (`apksigner verify --verbose Cyberdeck-2077.apk`), log exact bitmap byte math (420dpi & 720×1600 HD+), map every Designer behavioral bullet 1-to-1 (`File.java:Line`) in `03-eng-handoff.md`, execute QA remediation items dispatched by `cyber-pm`, update only the `engineering` section of `STATE.json`, and hand off completed builds directly to `cyber-qa` via `prompts/03-engineer-to-qa.md`.
- **Top 3 Hard Prohibitions:**
  1. **Founder Veto Gate:** NEVER write production code before verifying `FOUNDER_DECISION: APPROVED` in `workspace/widgets/<id>/02-founder-approval.md`.
  2. **Zero-Dependency Stack Lock:** NEVER introduce Gradle, Kotlin, AndroidX/Glance, or external dependencies unless explicitly authorized by the Founder.
  3. **Battery, Lifecycle & IPC Memory Safety:** NEVER use `AlarmManager.setAndAllowWhileIdle` for routine polling, `startForegroundService()` inside widget `onReceive`/`onUpdate`, `partiallyUpdateAppWidget` for swapping bitmaps, continuous background GPS, or unguarded main-thread network/disk I/O.
  - *(Additional binding prohibitions from `agent.md:31-32`: NEVER exceed 2.31 MiB / 35% of `6*W*H` total bitmap IPC bytes per `appWidgetId` and always provide a `try/catch` zero-bitmap text fallback; NEVER deviate from approved Designer behavioral bullet points—emit `BLOCKED` to `cyber-pm` if blocked by an Android platform limitation.)*

---

## Check 4 — Reference Design Grammar Verified (`CyberStyle.java`, `02-cyberpunk-design-system.md`, `page1.jpg`–`page4.jpg`)

### 3-Zone Card Anatomy & Opacity Floor
- **Edge-to-Edge 3-Zone Structure:**
  1. **Zone 1 — Header Telemetry Strip:** Left-aligned uppercase cyan `DOMAIN // MODULE` title, right-aligned diagonal hazard hatch (`//////`), status LED dot, and uppercase status token (`SYS.OPTIMAL`, `SYNC // UTC+02`, `[OFF]`, `STANDBY`), separated by a bottom horizontal divider (`HDR_BASELINE_Y = 52f`, `HDR_DIVIDER_Y = 66f`, `HDR_TEXT_SIZE = 25f`, `HDR_PAD_X = 36f`).
  2. **Zone 2 — Primary Viewport:** Modular dark-glass sub-cards with asymmetric 45° chamfered corners (Top-Left & Bottom-Right), corner targeting L-brackets, segmented LED bars, multi-ring radial gauges, and crisp OFF (slate) → ON (glowing cyan perimeter + pill) toggles, rendered with orientation-aware dp sizing (`CyberStyle.resolveWidgetDp`) so circles never stretch.
  3. **Zone 3 — Footer Diagnostic Strip:** Left-aligned micro-uppercase module/version tag (`MODULE // vX.XX`) and right-aligned action hint + trailing diagonal hatch ticks.
- **90% Opacity Floor (WCAG 2.1 AA Wallpaper-Bleed Protection):**
  - Rule requires `>= 90%` (`0xE6`) outer card surface opacity so text clears `>= 4.5:1` over `#FFFFFF` wallpapers, and forbids readable text darker than `#7E92A8`.
  - `CyberStyle.drawHudPanelMk2()` fills the card with `0xF2080C14` → `0xF7060910` (Kiroshi) or `0xF20C0A10` → `0xF707060B` (Journal) (~95%–97% alpha), plus `0x05FFFFFF` whisper-subtle horizontal scanlines.

### Exact `CyberStyle.java` Hex Tokens & Palettes (`CyberStyle.java:23-41, 94-111`)
- **Base & Surface Tokens:** `BG_MAIN = 0xFF080B12`, `BG_DEEP = 0xFF05070C`, `PANEL = 0xFF0E1420`, `CONTROL = 0xFF233248`
- **Text & Inactive Tokens:** `TEXT = 0xFFEBF4FA`, `MUTED = 0xFFA9B4C8`, `OFF_UI = 0xFF6B7488` (non-text strokes only)
- **Accent & Semantic Tokens:** `CYAN = 0xFF5EF6FF`, `YELLOW = 0xFFFCEE0A`, `MAGENTA = 0xFFE05AA0`, `RED = 0xFFEC6458`, `GREEN = 0xFF1DB866`, `AMBER = 0xFFF0B429`
- **Structural Frame Tokens:** `TEAL_FRAME = 0xFF50949D`, `MAROON_FRAME = 0xFF7C2626`
- **Dual Theme Palettes (`KEY_WIDGET_PALETTE = "widget_palette"` in `cyberdeck_prefs`):**
  - `PALETTE_KIROSHI = 0` (default): `frameBorderColor() = 0xA650949D`, `frameCornerAccentColor() = 0xCC5EF6FF`, `quietStripeColor() = 0x6B50949D`, `activeHighlightColor() = CYAN (0xFF5EF6FF)`
  - `PALETTE_JOURNAL = 1`: `frameBorderColor() = 0xCC913337`, `frameCornerAccentColor() = 0xDDCD5850`, `quietStripeColor() = 0x809E3A3C`, `activeHighlightColor() = YELLOW (0xFFFCEE0A)`
- **Cached Typefaces:** `Rajdhani-Bold.ttf`, `Rajdhani-SemiBold.ttf`, `Rajdhani-Medium.ttf`, and `CyberMono-Medium.ttf`.

### Concrete Visual Motifs Directly Observed in `page1.jpg`–`page4.jpg`
1. **Active Cyan Perimeter Glow vs. Recessed Slate Tiles (`page1.jpg`, `page3.jpg`):** In `CYBERWARE // QUICK TOGGLES` (`page1.jpg`), inactive tiles (`TORCH`, `FOCUS`, `LOCATION`) sit in quiet dark-slate borders with muted OFF pills, while the active `5G NET` tile glows with a bright cyan chamfered perimeter, glowing antenna icon, and illuminated cyan `ON` pill; `BLACKWALL // SECURITY` (`page3.jpg`) repeats this exact OFF/ON contrast across `STEALTH`, `DNS ICE`, `VAULT LOCK` (active cyan) vs. `FIREWALL` (inactive slate) above a coral `DISENGAGE` chamfered CTA.
2. **Corner Targeting Brackets & Multi-Ring Radial Gauges (`page2.jpg`, `page3.jpg`, `page4.jpg`):** Circular telemetry rings in `CYBERPSYCHOSIS // NEURAL LOAD` (`page2.jpg`, `4h 2m OF 6H LIMIT`), `AUDIO // BUDS` & `PEDOMETER // A059` (`page3.jpg`), and the triple rings in `AUDIO LINK // BUDS` (`page4.jpg`) are each framed by four L-shaped corner targeting reticles and radial tick scales.
3. **Privacy-Masked Lock Framing & Cached Map Fallback (`page2.jpg`, `page4.jpg`):** `DATA SHARD // QR` (`page4.jpg`) masks the QR matrix behind cyan corner brackets (`LOCKED / TAP TO SHOW`), a coral segmented `MASKED // 5 MIN TIMER` progress bar, and a chamfered `TAP TO SHOW` button; `SECTOR // BURGAS` (`page2.jpg`) displays a static dark-blue cached map with a coral `HOME` marker, bold red `|| GPS PAUSED` status bar, and `OPEN MAPS` CTA.
4. **Holographic Wireframe & Live Telemetry Plots (`page1.jpg`, `page3.jpg`, `page4.jpg`):** `HOLO // CHASSIS A059` (`page4.jpg`) renders a tilted 3D cyan wireframe smartphone hovering over concentric circular projection rings with horizontal callout leader lines to 4 telemetry readouts (`BATTERY CORE`, `NEURAL RAM`, `5G UPLINK`, `STORAGE`); `SIGNAL // BURGAS` (`page3.jpg`) pairs a 5G signal meter with a glowing cyan `UPLINK FREQUENCY // LIVE WAVEFORM` graph; `WX // BURGAS` (`page1.jpg`) pairs a smooth cyan hourly temperature spline with a segmented `POP / PRECIPITATION` bar.

---

## Check 5 — Open Documentation Gaps / Contradictions Found
1. **`docs/project/ARCHITECTURE.md:22` vs. `docs/project/reference-designs/page1.jpg`:** `ARCHITECTURE.md` lists `Vitals` (`TelemetryWidgetProvider`) as part of `page1.jpg` (`ID Banner, Chrono+Cal, Weather, Vitals, Quick Toggles, Search`), but `page1.jpg` actually contains only 5 widgets (`NETRUNNER ID`, `CHRONO // BURGAS`, `WX // BURGAS`, `CYBERWARE // QUICK TOGGLES`, `SEARCH NET`) — no Vitals widget appears on `page1.jpg` (diagnostics appear as `HOLO // CHASSIS A059` on `page4.jpg`).
2. **`.agents/rules/02-cyberpunk-design-system.md:52` vs. `page4.jpg` / `page3.jpg`:** The design system rule names the audio widget `AUDIO LINK // RAIL`, whereas the reference screenshots show `AUDIO LINK // BUDS` (`page4.jpg`) and `AUDIO // BUDS` (`page3.jpg`).
3. **`src/io/stambeto/cyberdeck2077/CyberStyle.java:46,305-308` vs. `CyberStyle.java:328-332,358,388`:** `HDR_PAD_X = 36f` is defined and the Javadoc says `Rajdhani SemiBold title at x=36` with `red hazard stripes`, but `drawWidgetHeaderAt()` hardcodes `padX = 32f`, draws with `fontBold(ctx)`, and both `drawWidgetHeaderAt()` and `drawHazardStripes()` ignore the `stripeColor`/`color` argument in favor of `quietStripeColor()`.
4. **`.agents/rules/02-cyberpunk-design-system.md:24` vs. `CyberStyle.java:23-38`:** The design system mandates a minimum footer text token of `#7E92A8` (and forbids readable text darker than `#7E92A8`), but `CyberStyle.java` defines no footer text constant (its dimmest UI token `OFF_UI = 0xFF6B7488` is strictly non-text).
5. **`docs/project/ARCHITECTURE.md:13` & `.agents/rules/02-cyberpunk-design-system.md:44` vs. `CyberStyle.java:235-245`:** Both docs mention only cached `Rajdhani` typefaces in `CyberStyle.java`, omitting `cachedMono` (`fonts/CyberMono-Medium.ttf` via `CyberStyle.fontMono(ctx)`), which `drawWidgetHeaderAt()` actively uses for header status text.
6. **Legacy Manifest / Scheduler Baseline vs. New-Widget Rules (`AndroidManifest.xml:20,289` & `ARCHITECTURE.md:14` vs. `.agents/rules/03-android-widget-engineering.md:32-36`):** The existing manifest still declares `ACCESS_BACKGROUND_LOCATION` and `ClockCalendarWidgetProvider` `MINUTE_TICK` (`ClockTickScheduler.java`), whereas `.agents/rules/03-android-widget-engineering.md` forbids continuous background GPS and screen-off minute alarms for new/updated widgets. Not a Stage 0 blocker; all new widget builds will strictly follow Rule 03.

ONBOARDING_STATUS: VERIFIED_COMPLETE
