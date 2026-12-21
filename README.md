# CYBERDECK 2077 // Android HUD Widgets, Radio & Icon Pack

<p align="center">
  <img src="https://img.shields.io/badge/Android-12%2B%20(API%2031--37)-00E5FF?style=for-the-badge&logo=android&logoColor=040509" alt="Android 12+" />
  <img src="https://img.shields.io/badge/Widgets-11%20Live%20HUD%20Panels-FF2D55?style=for-the-badge" alt="11 Live HUD Panels" />
  <img src="https://img.shields.io/badge/Dependencies-Zero%20%2F%20Pure%20Java-EBF4FA?style=for-the-badge" alt="Zero Dependencies" />
  <img src="https://img.shields.io/badge/Release-v1.12.0-00E5FF?style=for-the-badge" alt="v1.12.0" />
</p>

> **Jack your Android home screen straight into Night City.**  
> **Cyberdeck 2077** transforms any Android 12+ phone into a live, tactile Cyberpunk 2077 operating HUD — packing **11 bespoke Canvas-rendered widgets**, a **live Kiroshi GPS tactical minimap**, a **6-slot AI Neural Link launcher**, a **1-tap Cyberware Quick Toggles deck**, an **offline scannable Hotspot/Wi-Fi QR Data Shard**, a **15-station official Night FM radio tuner**, and a **64-icon pack** — all engineered in **pure Java + Android SDK** with zero third-party dependencies, zero ads, and zero telemetry.

---

## Live Showcase

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/home_hud.png" alt="Cyberdeck 2077 Main HUD Home Screen" width="260" /><br/>
      <b>Main Cyberdeck HUD</b><br/>
      <sub>ID Banner · Chrono + Cal · Sector Weather · Vitals · Quick Toggles</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/radio_widget.png" alt="Step Counter and Night FM Radio Widget" width="260" /><br/>
      <b>Pedometer &amp; Night FM Deck</b><br/>
      <sub>Live Step Counter + 4×2 RADIO // NIGHT FM with animated EQ</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/night_fm_app.png" alt="RADIO // NIGHT FM 15-Station Tuner" width="260" /><br/>
      <b>RADIO // NIGHT FM Tuner</b><br/>
      <sub>All 15 Cyberpunk 2077 stations with live 60 FPS visualizer</sub>
    </td>
  </tr>
</table>

### NEURAL LINK // SELECT AI — Instant 6-Slot AI Deck

<p align="center">
  <img src="docs/screenshots/neural_link_widget.png" alt="NEURAL LINK // SELECT AI Widget" width="560" />
</p>

### All 15 Official Cyberpunk 2077 Radio Station Emblems

<p align="center">
  <img src="docs/screenshots/radio_stations_art.png" alt="15 Cyberpunk 2077 Radio Station Emblems" width="880" />
</p>

---

## Why Cyberdeck 2077?

- **Built like an actual Cyberdeck OS, not static skins** — every widget is drawn directly on Android `Canvas` with chamfered Neon Crimson (`#FF2D55`) frames, subtle CRT scanlines, aligned Weather-style headers, and bundled **Rajdhani** (`Bold`, `SemiBold`, `Medium`) typography.
- **Zero bloat. Zero API keys. Zero tracking.** — Pure Java + Android SDK (`aapt2`, `javac`, `d8`, `apksigner`), under a few megabytes, using free public endpoints (Esri Dark Gray map tiles, OpenStreetMap Nominatim, OSRM routing, Open-Meteo weather) and a **100% offline pure-Java QR encoder**.
- **Adaptive layouts** — resizable widgets automatically match your launcher's exact cell aspect ratio so icons, circles, maps, and toggle switches stay razor-sharp on `2×2`, `4×2`, `4×3`, and `4×4` grids.
- **Universal Android 12+ plug-and-play** — customizable **Callsign**, automatic **device model & OS detection**, and **Auto GPS or any custom city worldwide** for Weather & Chrono right inside Cyberdeck's setup screen. No hardcoded city, callsign, or coordinates.

---

## All 11 Live Home-Screen HUD Widgets

| Widget | Size | What It Does |
| --- | :---: | --- |
| **CYBER // ID Banner** | `4 × 1` | Netrunner callsign nameplate with chromatic glitch edges, hazard stripes, and live status |
| **CYBER // Chrono + Cal** | `4 × 2` | Rajdhani Bold digital clock + date readout synced every minute alongside a full monthly calendar with today highlight |
| **CYBER // Sector Weather** | `2 × 2` | Live temperature, range, humidity, wind speed, and crisp faceted angular vector weather icons via Open-Meteo |
| **CYBER // Vitals HUD** | `2 × 2` | Real-time battery %, charging state, temperature, voltage, RAM usage, and storage gauges with tap-to-rescan |
| **CYBER // Quick Toggles** | `4 × 2` | 4-card hardware deck for **Torch**, **Focus (DND)**, **5G Net / Wi-Fi**, and **Location (GPS)** with pill switches, live external state sync, and optional 1-click toggle grants |
| **CYBER // Sector Map** | `2×2 → 4×2` | Live Kiroshi cyan GPS minimap with custom saved waypoints, Drive/Walk OSRM routing & ETA, automatic `ON SITE` arrival detection, dimmed cached map while GPS is paused, and 1-tap Google Maps navigation |
| **CYBER // Neural Link** | `4×3 → 4×4` | 6-slot AI launcher (**Perplexity**, **Gemini**, **Claude**, **ChatGPT**, **Muse**, **Grok**) with adaptive real app icons and electric-yellow tap-flash feedback |
| **CYBER // Data Shard QR** | `4 × 2` | Offline scannable **Hotspot & Wi-Fi QR code** generator with multiple switchable networks, configurable **Privacy Auto-Hide** countdown, Hotspot settings shortcut, and bright fullscreen camera scan view |
| **RADIO // NIGHT FM** | `4 × 2` | All 15 official *Cyberpunk 2077* stations with bespoke emblems, live animated cyan/magenta equalizer bars, 3-state transport controls (`STANDBY` → `LOADING / PAUSE` → `ON AIR`), and YouTube Music sync |
| **CYBER // Step Counter** | `2 × 2` | Daily step gauge (8,000-step target) powered by Android's hardware `TYPE_STEP_COUNTER` sensor |
| **CYBER // Quick Deck** | `4 × 1` | 5-slot chamfered quick-launch strip (`AI`, `MAIL`, `MAPS`, `MEDIA`, `SYS`) |

---

## RADIO // NIGHT FM — All 15 Cyberpunk 2077 Stations

Includes all 11 launch stations, 3 Update 2.0 stations, and Update 2.5's *Cyberpunk: Edgerunners* station — each paired with bespoke vector-rendered artwork and verified in-game soundtrack playlists:

| Frequency | Station | Vibe / Notes |
| :---: | --- | --- |
| `88.9 FM` | **Pacific Dreams** | Chill lounge / instrumental |
| `89.3 FM` | **Radio Vexelstrom** | Aggressive rock, industrial & EDM |
| `89.7 FM` | **Growl FM** | Community-made tracks; DJ Ash voiced by Sasha Grey *(Update 2.0)* |
| `91.9 FM` | **Royal Blue Radio** | Nocturnal jazz |
| `92.9 FM` | **Night FM** | Futuristic electronic instrumental |
| `95.2 FM` | **Samizdat Radio** | Underground club & electronic beats |
| `96.1 FM` | **Ritual FM** | Heavy & extreme metal |
| `98.7 FM` | **Body Heat Radio** | Neon pop & Night City hits |
| `99.9 FM` | **Impulse** | Long DJ set by Idris Elba *(Update 2.0)* |
| `101.9 FM` | **The Dirge** | Underground hip-hop & rap |
| `102.0 FM` | **HKGN 102.0 FM** | Tracks from *Cyberpunk: Edgerunners* *(Update 2.5)* |
| `103.5 FM` | **Radio PEBKAC** | Underground techno |
| `106.9 FM` | **30 Principales** | Latin hip-hop, reggaeton & reggae |
| `107.3 FM` | **Morro Rock Radio** | Rock & punk; hosted by Maximum Mike |
| `107.5 FM` | **Dark Star** | Dark electronic, includes Idris Elba tracks *(Update 2.0)* |

---

## Unified Neural Link Design System

| Token | Hex | Role |
| --- | --- | --- |
| Neon Crimson | `#FF2D55` | Chamfered HUD outer frames, hazard stripes, GPS pin, active alerts |
| Cyber Cyan | `#00E5FF` | Headers, active indicators, Kiroshi map roads, QR modules, gauges |
| Ice White | `#EBF4FA` | Primary digits (clock, temperature, battery %, callsign, titles) |
| Cool Slate | `#A9B4C8` | High-legibility secondary labels, dates, telemetry captions |
| Electric Yellow | `#F2E600` | Reserved exclusively for Neural Link AI click-flash feedback |
| Deep Obsidian | `#040509` | OLED canvas backdrop |

**Typography**: Bundled **Rajdhani** (`Bold` for hero figures, `SemiBold` for unified HUD headers, `Medium` for labels and telemetry).

---

## Install & Setup

1. Download the latest signed **`Cyberdeck-2077.apk`** from the [Releases](../../releases) page (or build from source below).
2. Install on Android 12+ (`minSdk 31`, tested on Android 17 / Nothing OS 5.0):
   ```bash
   adb install -r Cyberdeck-2077.apk
   ```
3. Long-press your home screen → **Widgets** → **Cyberdeck 2077** and drag any of the **11 HUD panels** onto your pages.
4. **Optional widget setup**:
   - **Profile & City**: Open **Cyberdeck 2077** to set your custom **Callsign** (shown on ID Banner) and switch Weather & Chrono between **Auto GPS** or any **Custom City** worldwide.
   - **Sector Map**: Tap the widget header (or open Cyberdeck → `CONFIGURE SECTOR // MAP WAYPOINTS`) to grant Location and save your own waypoints.
   - **Data Shard QR**: Tap the widget header (or `CONFIGURE DATA SHARD // HOTSPOT & WI-FI QR`) to add your Hotspot / Wi-Fi networks locally.
   - **Night FM Sync**: Open **RADIO // NIGHT FM** → tap the sync banner once to enable Notification Access for live track metadata & widget controls.
   - **1-Tap System Theme & Quick Toggles Unlock** *(optional ADB power-user unlock)*: Grants 1-tap **System Theme switching** (`CYBERDECK // CYAN`, `CYBERDECK // CRIMSON`, `OS // BLACK & WHITE`, `OS // WALLPAPER`) across Android Quick Settings & Material You apps, plus 1-click Location & Focus (DND) on Quick Toggles:
     ```bash
     adb shell pm grant io.stambeto.cyberdeck2077 android.permission.WRITE_SECURE_SETTINGS
     adb shell cmd notification allow_dnd io.stambeto.cyberdeck2077
     ```

---

## Build from Source

Built directly with Android SDK `aapt2`, `javac`, `d8`, and `apksigner` — **no Gradle required**:

```bash
export ANDROID_TOOLCHAIN=/path/to/android-toolchain   # contains jdk/ and sdk/platforms/android-35 + sdk/build-tools/35.0.0
./build.sh
```

Regenerate bundled vector artwork:
```bash
python3 generate_icons.py       # 64 Cyberpunk app icons (ADW/Nova appfilter format)
python3 generate_radio_art.py   # 15 Cyberpunk 2077 radio station emblems
```

---

## License & Disclaimer

Personal fan customization project inspired by *Cyberpunk 2077*. All *Cyberpunk 2077* trademarks, station names, and official soundtrack copyrights belong to CD PROJEKT S.A. and their respective rights holders. No copyrighted audio files or personal credentials are included in this repository.
