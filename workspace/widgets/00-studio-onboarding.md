---
handoff_id: "STUDIO-S0-R1-PM2FOUNDER"
schema_version: "1.0"
from_agent: "cyber-pm"
to_agent: "founder"
widget_id: "studio-onboarding"
stage: "STAGE_0_ONBOARDING"
timestamp_utc: "2026-12-23T10:03:00Z"
---

# CyberDeck Widgets Studio — Stage 0 Studio Onboarding Summary

**Governance Owner:** `cyber-pm` (pane `w3:p1`)
**Studio Stage:** `STAGE_0_ONBOARDING` -> **VERIFIED COMPLETE (Stage 1 Unlocked)**
**Audit Method:** Direct disk inspection of all 3 signed Onboarding Receipts and exact sentinel verification (`ONBOARDING_STATUS: VERIFIED_COMPLETE`), cross-checked against `AndroidManifest.xml`, `build.sh`, `docs/project/ARCHITECTURE.md`, and `src/io/stambeto/cyberdeck2077/CyberStyle.java`.

---

## 1. Specialist Onboarding Audit Matrix

| Agent | Pane | Handoff ID | Receipt File | Checks 1–5 | Vision (`page1`–`page4.jpg`) | Disk Sentinel | PM Audit Verdict |
|---|---|---|---|---|---|---|---|
| `cyber-designer` | `w3:p2` | `STUDIO-S0-R1-PM2DESIGNER` | `workspace/widgets/00-onboarding-designer.md` | 5/5 Verified | 4/4 Verified | `ONBOARDING_STATUS: VERIFIED_COMPLETE` | **PASS** |
| `cyber-engineer` | `w3:p4` | `STUDIO-S0-R1-PM2ENGINEER` | `workspace/widgets/00-onboarding-engineer.md` | 5/5 Verified | 4/4 Verified | `ONBOARDING_STATUS: VERIFIED_COMPLETE` | **PASS** |
| `cyber-qa` | `w3:p5` | `STUDIO-S0-R1-PM2QA` | `workspace/widgets/00-onboarding-qa.md` | 5/5 Verified | 4/4 Verified | `ONBOARDING_STATUS: VERIFIED_COMPLETE` | **PASS** |

---

## 2. Shared Ground-Truth Baseline Verified Across All 3 Specialists
1. **App Identity & SDK Targets (`AndroidManifest.xml`):**
   - `package="io.stambeto.cyberdeck2077"`, `versionCode="21"`, `versionName="1.19.0"`
   - `minSdkVersion="31"` (Android 12), `targetSdkVersion="35"` (Android 15)
   - Forward-compatible with **Android 17 (API 37)** `RemoteViews` bitmap memory cap (`6 * W * H` per `appWidgetId`, studio ceiling `<= 2.31 MiB` / `<= 35%` of active display cap; QA enforces strict `min(2_419_200, active_device_35pct)` bytes) and Google Play Vitals battery rules.
2. **Real Build System & Dependencies (`build.sh` & `ARCHITECTURE.md`):**
   - Pure Java 8 (`javac -source 8 -target 8`), **zero Gradle, zero Kotlin, zero AndroidX/Glance, zero third-party dependencies**.
   - Built via `./build.sh` (`aapt2 compile/link` -> `javac` -> `d8` -> `zip` -> `apksigner sign` -> `apksigner verify --verbose`) using `ANDROID_TOOLCHAIN` (`android-35`, `build-tools/35.0.0`) producing signed `Cyberdeck-2077.apk`.
3. **Role Boundaries & Governance Locks:**
   - `cyber-designer`: Owns `01-design-spec.md` + mandatory Engineer Behavioral Bullet Points; reports ONLY to `cyber-pm`; never edits Java/XML/`build.sh`.
   - `cyber-engineer`: Owns Pure Java/Canvas/XML implementation + `./build.sh` verification; strictly blocked from coding without `FOUNDER_DECISION: APPROVED` in `02-founder-approval.md`; hands completed builds directly to `cyber-qa`.
   - `cyber-qa`: Owns all 7 QA Pillars including mandatory Battery (Pillar 3) & Android 17 Memory (Pillar 4) gates; never fabricates ADB telemetry; reports defects ONLY to `cyber-pm` with itemized **What Needs to Be Done** and **What Is Expected**.
4. **Reference Design Grammar (`CyberStyle.java` & `page1.jpg`–`page4.jpg`):**
   - Invariant 3-zone edge-to-edge HUD anatomy (Header Telemetry Strip, Primary Viewport, Footer Diagnostic Strip).
   - WCAG 2.1 AA wallpaper-bleed protection: `>= 90%` (`0xE6`) outer card surface opacity floor (`drawHudPanelMk2` renders `0xF2`–`0xF7`), readable text floor `#7E92A8`.
   - Exact `CyberStyle.java` tokens (`BG_MAIN=0xFF080B12`, `PANEL=0xFF0E1420`, `CYAN=0xFF5EF6FF`, `YELLOW=0xFFFCEE0A`, `RED=0xFFEC6458`, `GREEN=0xFF1DB866`, `AMBER=0xFFF0B429`, `TEAL_FRAME=0xFF50949D`, `MAROON_FRAME=0xFF7C2626`) and dual palettes (`PALETTE_KIROSHI=0`, `PALETTE_JOURNAL=1`).
   - Core motifs verified directly in `page1.jpg`–`page4.jpg`: active cyan perimeter glow vs. dim slate inactive tiles, L-bracket targeting reticles framing radial gauges/locked QR shards, segmented horizontal LED bars, and holographic wireframe / cached tactical map viewports.

---

## 3. Consolidated Documentation Gaps & Codebase Discrepancies Surfaced (Non-Blocking for Stage 1)
All 3 specialists independently inspected the real repo and flagged the following real discrepancies for Founder awareness (none block Stage 1 kickoff):

1. **`ARCHITECTURE.md:22` vs. `page1.jpg` (Reported by Designer, Engineer, QA):** `ARCHITECTURE.md` lists `Vitals` (`TelemetryWidgetProvider`) as present on `page1.jpg`, but `page1.jpg` actually contains 5 widgets (`NETRUNNER ID`, `CHRONO // BURGAS`, `WX // BURGAS`, `CYBERWARE // QUICK TOGGLES`, `SEARCH NET`) — no Vitals widget appears on `page1`–`page4.jpg`.
2. **`CyberStyle.java` Header/Stripe Drift (Reported by Designer, Engineer, QA):**
   - `HDR_PAD_X = 36f` and Javadoc (`x=36`, `Rajdhani SemiBold`) vs. `drawWidgetHeaderAt()` using hardcoded `padX = 32f` and `fontBold(ctx)`.
   - `drawHazardStripes()` ignores its `int color` argument and always uses `quietStripeColor()`.
   - `drawWidgetHeaderAt()` line 380 hardcodes divider color `0x5550949D` (Kiroshi teal) even when `PALETTE_JOURNAL` is active.
3. **Missing `FOOTER_TEXT` Constant in `CyberStyle.java` (Reported by Engineer, QA):** Rule `02-cyberpunk-design-system.md` mandates `#7E92A8` as the minimum readable footer text floor, but `CyberStyle.java` has no named constant for it (`OFF_UI = 0xFF6B7488` is strictly non-text).
4. **Reference Screenshot Frame Geometry vs. `drawHudPanelMk2()` (Reported by Designer, QA):** Reference screenshots (`page1.jpg`–`page4.jpg`) show rounded outer cards with crimson rims, whereas `drawHudPanelMk2()` draws asymmetric 45° chamfered TL/BR outer corners defaulting to `PALETTE_KIROSHI` teal.
5. **Security & Legacy Manifest Baseline vs. New-Widget Rules (Reported by Engineer, QA):**
   - `AndroidManifest.xml:111` has `android:usesCleartextTraffic="true"` (QA Pillar 6 forbids cleartext HTTP; needs scoping decision for new vs. legacy widgets).
   - Five config activities (`AndroidManifest.xml:146-177`) declare `android:exported="true"` without intent-filters/permissions.
   - Legacy `ACCESS_BACKGROUND_LOCATION` and `ClockCalendarWidgetProvider` `MINUTE_TICK` exist in manifest; all new widgets will strictly obey Rule 03 zero-wakeup/no-background-GPS mandates.
6. **Android 17 Budget HD+ Byte Cap Rounding (Reported by QA):** Exact 35% of `6 * 720 * 1600` is `2,419,200` bytes (`2.3071 MiB`), whereas Rule 03 clamps at `2,422,210` bytes (`2.31 MiB`). QA will enforce the stricter `min(2_419_200, active_device_35pct)` bound so both rules always pass.
7. **Minor Naming/Doc Notes:** `02-cyberpunk-design-system.md` mentions `AUDIO LINK // RAIL` vs. `AUDIO LINK // BUDS` in `page4.jpg`; `ARCHITECTURE.md` omits `CyberMono-Medium.ttf` (`fontMono`); `AndroidManifest.xml` comments skip widget numbers 7 & 18 (total remains 20 providers).

---

## 4. Studio Readiness Declaration
Stage 0 Studio Onboarding is **COMPLETE**. All 3 specialist agents (`cyber-designer`, `cyber-engineer`, `cyber-qa`) are onboarded, aligned on the real Cyberdeck 2077 Pure Java codebase and HUD visual grammar, and standing by for the Founder's first Stage 1 widget brief.

STATUS: COMPLETE
