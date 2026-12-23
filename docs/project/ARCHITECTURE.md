# Cyberdeck 2077 — Project Architecture & Reference Manifest

## 1. App Identity & Build System
- **Application ID / Package:** `io.stambeto.cyberdeck2077`
- **Version:** `versionName="1.19.0"`, `versionCode="21"` (from `AndroidManifest.xml`)
- **SDK Targets:** `minSdkVersion="31"` (Android 12), `targetSdkVersion="35"` (Android 15), forward-compatible with Android 17 (API 37) bitmap memory caps (`6 * W * H`) and Google Play Vitals battery enforcement.
- **Language & Dependencies:** Pure Java (`javac -source 8 -target 8`), **Zero third-party libraries, Zero Gradle**.
- **Build Command:** `./build.sh`
  - Uses `aapt2` + `javac` + `d8` + `apksigner` from `ANDROID_TOOLCHAIN` (`/home/stambeto/.gemini/antigravity/scratch/android-toolchain`, `android-35`, `build-tools/35.0.0`).
  - Produces signed & verified `Cyberdeck-2077.apk`.

## 2. Core Shared Modules (`src/io/stambeto/cyberdeck2077/`)
- **`CyberStyle.java`:** Canonical Cyberpunk 2077 anti-fatigue palette (`BG_MAIN=0xFF080B12`, `PANEL=0xFF0E1420`, `CYAN=0xFF5EF6FF`, `RED=0xFFEC6458`, `GREEN=0xFF1DB866`, `AMBER=0xFFF0B429`, `TEAL_FRAME=0xFF50949D`, `MAROON_FRAME=0xFF7C2626`), dual theme palettes (`PALETTE_KIROSHI`, `PALETTE_JOURNAL`), shared header alignment (`HDR_PAD_X`, `HDR_BASELINE_Y`, `HDR_DIVIDER_Y`, `HDR_TEXT_SIZE`), cached `Rajdhani` typefaces, and `SharedPreferences` (`cyberdeck_prefs`).
- **`BootAndRefreshReceiver.java` & `ClockTickScheduler.java`:** Boot recovery and clock scheduling.
- **`MainActivity.java`:** Admin Dashboard, callsign/city/theme config, and 1-tap GitHub Releases self-updater (`CyberUpdater.java`).
- **Existing 20 HUD Widget Providers:** `OrbitalWorldWidgetProvider`, `HoloChassisWidgetProvider`, `ClockCalendarWidgetProvider`, `AnalogWatchWidgetProvider`, `WeatherWidgetProvider`, `TelemetryWidgetProvider`, `QuickTogglesWidgetProvider`, `QuickDeckWidgetProvider`, `SearchBarWidgetProvider`, `NameplateWidgetProvider`, `SectorMapWidgetProvider`, `NeuralLinkWidgetProvider`, `NeuralLoadWidgetProvider`, `AirPodsWidgetProvider`, `SonicShardWidgetProvider`, `StepsWidgetProvider`, `BlackwallWidgetProvider`, `SignalWidgetProvider`, `DockWidgetProvider`, `QrShardWidgetProvider`.

## 3. Authoritative Reference Documents & Screenshots
- Full showcase & widget catalog: `README.md`
- Historical QA bug log: `docs/QA_WIDGET_BUG_REPORT.md`
- 4-Page Live Reference Screenshots (inspect with multimodal vision during Stage 0 Onboarding):
  - `docs/project/reference-designs/page1.jpg` (Core HUD: ID Banner, Chrono+Cal, Weather, Vitals, Quick Toggles, Search)
  - `docs/project/reference-designs/page2.jpg` (Tactical & AI: Sector GPS Map, Neural Link AI, Cyberpsychosis Load)
  - `docs/project/reference-designs/page3.jpg` (Security & Net: Buds Mini, Pedometer, Blackwall MK.III, Signal 5G, Dock)
  - `docs/project/reference-designs/page4.jpg` (Holo & Shards: Data Shard QR, Buds Rings, Holo Chassis 3D, Watch T-77)
