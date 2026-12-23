<div align="center">

# CYBERDECK 2077
### **Turn Any Android 12+ Phone Into an Authentic Night City Cyberdeck OS**

<p>
  <img src="https://img.shields.io/badge/Android-12%2B%20(API%2031--37)-5EF6FF?style=for-the-badge&logo=android&logoColor=060910" alt="Android 12+" />
  <img src="https://img.shields.io/badge/Live%20HUD%20Widgets-20%20Panels-EC6458?style=for-the-badge" alt="20 Live HUD Widgets" />
  <img src="https://img.shields.io/badge/Dependencies-Zero%20%2F%20Pure%20Java-EBF4FA?style=for-the-badge" alt="Zero Dependencies" />
  <img src="https://img.shields.io/badge/Release-v1.19.0-1DB866?style=for-the-badge" alt="v1.19.0" />
</p>

**20 custom-drawn Canvas HUD widgets · True 3D Holographic Earth & Phone Diagnostics · Real Android Security Firewall & 6-Point Audit · Live Kiroshi GPS Minimap · 6-Slot AI Matrix · Offline QR Data Shard · Universal Earbuds HUD · 1-Tap System Theme Engine · 64-Icon Pack**

*Zero third-party libraries. Zero Gradle bloat. Zero ads. Zero telemetry. Zero API keys.*

<br/>

<img src="docs/screenshots/hero_banner.jpg" alt="Cyberdeck 2077 — 4-Page Live Android Home Screen Showcase" width="100%" />

</div>

---

## Why Cyberdeck 2077?

Most "cyberpunk" Android themes are static PNG wallpapers or eye-straining neon grids that fall apart when resized. **Cyberdeck 2077** is engineered from the ground up like an actual in-world **Kiroshi Optical HUD**:

- **Authentic Cyberpunk 2077 Anti-Fatigue Architecture** — Instead of competing high-chroma neon red and electric blue borders, Cyberdeck 2077 follows CDPR's real `MainColors.*` hierarchy: deep obsidian navy-black glass (`#080B12`), quiet structural borders (**Kiroshi Optic Slate** `#50949D` or **V's Journal Maroon** `#7C2626`, switchable in 1 tap), asymmetric 45° chamfered inner modules, glowing soft cyan (`#5EF6FF`) reserved strictly for live values, and warm coral (`#EC6458`) reserved for real alerts.
- **Zero-Stretch Live Adaptive Canvas** — Every widget resolves its exact live launcher dimensions in `onAppWidgetOptionsChanged`, redrawing razor-sharp vectors edge-to-edge across `2×2`, `4×1`, `4×2`, `4×3`, and `4×4` grids. Circles always stay circles.
- **Real Hardware, Real Astronomy, Real Security** — No fake sci-fi numbers. Live 5G/Wi-Fi `dBm` and ping waveform, real astronomical Day/Night Earth terminator & Moon phase, real Per-App VPN Whitelist Firewall & Private DNS threat blocking, real hardware step sensor, real BLE/A2DP earbuds telemetry, and a 100% offline pure-Java QR encoder.
- **Universal Android 12+ Plug-and-Play + 1-Tap GitHub Self-Updater** — Includes a plain-English **Admin Dashboard** for all 20 widgets, customizable callsign, automatic device model/OS detection, Auto-GPS or worldwide custom city weather/clock, a **1-Tap GitHub Releases Self-Updater** right inside the app, and a **1-Tap Android System Theme Switcher** (`Cyberdeck Cyan`, `Cyberdeck Crimson`, `OS Monochrome`, `OS Wallpaper`).

---

## Live 4-Page Home Screen Tour

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/page1.jpg" alt="Page 1 — Core HUD" width="210" /><br/>
      <b>Page 1 · Core HUD</b><br/>
      <sub>ID Banner · Chrono + Cal · Weather · Vitals · Quick Toggles · Search</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/page2.jpg" alt="Page 2 — Tactical & AI" width="210" /><br/>
      <b>Page 2 · Tactical &amp; AI</b><br/>
      <sub>Sector GPS Map · Neural Link AI · Cyberpsychosis Load</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/page3.jpg" alt="Page 3 — Security & Signal" width="210" /><br/>
      <b>Page 3 · Security &amp; Net</b><br/>
      <sub>Buds Mini · Pedometer · Blackwall MK.III · Signal 5G · Dock</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/page4.jpg" alt="Page 4 — Holograms & Shards" width="210" /><br/>
      <b>Page 4 · Holo &amp; Shards</b><br/>
      <sub>Data Shard QR · Buds Rings · Holo Chassis 3D · Watch T-77</sub>
    </td>
  </tr>
</table>

---

## Complete Presentation — All 20 Live HUD Widgets

### I. Essentials & 3D Holograms

#### 1. `ORBITAL // WORLD SYNC` — 3D Holographic Earth & World Clock (`4×3`, resizable `4×2–4×4`)
<table>
  <tr>
    <td width="48%" align="center">
      <img src="docs/screenshots/widgets/19_orbital_world.jpg" alt="ORBITAL // WORLD SYNC Widget" width="100%" />
    </td>
    <td width="52%" valign="top">
      <b>A live astronomical 3D globe right on your home screen.</b><br/><br/>
      • <b>True 3D Orthographic Earth:</b> Vector continents, glowing wireframe graticule, and concentric holographic emitter rings.<br/>
      • <b>Real Day/Night Solar Terminator:</b> Computes the exact live subsolar coordinates so <b>66 real urban hubs glow golden-amber</b> only when on the night side.<br/>
      • <b>Curved 3D Great-Circle Flight Arcs:</b> Connects your live GPS sector to <b>3 customizable world cities</b> (24-city DST-aware catalog).<br/>
      • <b>Solar Daylight Arc &amp; Moon Phase:</b> Real sunrise, sunset, daylight duration, and live lunar illumination %.<br/>
      • <b>Interactive Controls:</b> <code>ROTATE VIEW</code> (5 orbital angles), <code>PINNED CITIES</code> picker, and <code>SOLAR / MOON</code> detail toggle.
    </td>
  </tr>
</table>

#### 2. `HOLO // CHASSIS` — 3D Holographic Phone Diagnostics (`4×2`, resizable `2×2–4×3`)
<table>
  <tr>
    <td width="48%" align="center">
      <img src="docs/screenshots/widgets/17_holo_chassis.jpg" alt="HOLO // CHASSIS 3D Widget" width="100%" />
    </td>
    <td width="52%" valign="top">
      <b>Ripperdoc X-Ray diagnostics for your actual hardware.</b><br/><br/>
      • <b>True 3D Perspective Wireframe:</b> Floating smartphone chassis hovering above a glowing cyan emitter ring with upward beam cone, scanlines, and chromatic-aberration edges.<br/>
      • <b>4 Live Callout Lines:</b> Battery Core (<code>%</code>, charging bolt, <code>°C</code>), Neural RAM, 5G/Wi-Fi Uplink (<code>dBm</code>), and Free Storage.<br/>
      • <b>Interactive Rotation:</b> Tap the center hologram to rotate through <b>4 Ripperdoc angles</b> (including Rear X-Ray triple-camera view); alerts turn crimson automatically if battery is low or hot.
    </td>
  </tr>
</table>

#### 3. `CHRONO // CALENDAR` (`4×2`) & 4. `CHRONO // T-77 ANALOG WATCH` (`2×2`)
<table>
  <tr>
    <td width="62%" align="center">
      <img src="docs/screenshots/widgets/02_chrono_calendar.jpg" alt="CHRONO // CALENDAR Widget" width="100%" /><br/>
      <b>CYBER // Chrono + Cal (<code>4×2</code>)</b><br/>
      <sub>Glowing Rajdhani Bold digital clock, <code>24H</code> badge, UTC offset sync, live day-progress bar, and interactive monthly calendar with <code>&lt;</code>/<code>&gt;</code> month navigation and 1-tap jump to today.</sub>
    </td>
    <td width="38%" align="center">
      <img src="docs/screenshots/widgets/18_analog_watch.jpg" alt="CHRONO // T-77 Analog Watch Widget" width="100%" /><br/>
      <b>CYBER // Analog Watch (<code>2×2</code>)</b><br/>
      <sub>12-segment faceted metallic bezel, glowing cyan/crimson tactical hands, 3 o'clock date window, and digital time telemetry bar.</sub>
    </td>
  </tr>
</table>

#### 5. `WX // SECTOR WEATHER` (`2×2`) & 6. `VITALS // BATTERY & STORAGE` (`2×2`)
<table>
  <tr>
    <td width="50%" align="center">
      <img src="docs/screenshots/widgets/03_weather.jpg" alt="WX // SECTOR WEATHER Widget" width="320" /><br/>
      <b>CYBER // Sector Weather (<code>4×2</code>)</b><br/>
      <sub>Adaptive 6-Case Weather Matrix (Clear/Sun, Overcast, Fog/Mist, Heavy Rain, Thunderstorm Alert, Snow/Freezing): bespoke glowing cyan holographic weather emblems, horizontal LO→HI thermal slider, 4-slot live Open-Meteo hourly temperature curve, segmented POP/Precipitation meters, and adaptive telemetry footer.</sub>
    </td>
    <td width="50%" align="center">
      <img src="docs/screenshots/widgets/04_vitals.jpg" alt="VITALS // BATTERY & STORAGE Widget" width="320" /><br/>
      <b>CYBER // Vitals HUD (<code>2×2</code>)</b><br/>
      <sub>Real-time battery %, circular charging ring with live voltage (<code>V</code>), battery temperature (<code>°C</code>), RAM usage, and internal storage bars with tap-to-rescan.</sub>
    </td>
  </tr>
</table>

#### 7. `NETRUNNER // ID BANNER` (`4×1`) & 8. `PEDOMETER // STEP COUNTER` (`2×2–4×2`)
<table>
  <tr>
    <td width="60%" align="center">
      <img src="docs/screenshots/widgets/01_nameplate.jpg" alt="NETRUNNER // ID BANNER Widget" width="100%" /><br/>
      <b>CYBER // ID Banner (<code>4×1</code>)</b><br/>
      <sub>Customizable Netrunner callsign nameplate with automatic hardware model &amp; Android version telemetry. Tap anytime to open the Cyberdeck Admin Dashboard.</sub>
    </td>
    <td width="40%" align="center">
      <img src="docs/screenshots/widgets/11_pedometer.jpg" alt="PEDOMETER // STEP COUNTER Widget" width="260" /><br/>
      <b>CYBER // Step Counter (<code>2×2 → 4×2</code>)</b><br/>
      <sub>Hardware <code>TYPE_STEP_COUNTER</code> daily steps, 8,000-step radial goal gauge, walking distance (<code>KM</code>), and calories burned (<code>KCAL</code>).</sub>
    </td>
  </tr>
</table>

---

### II. Privacy, Security & Network Diagnostics

#### 9. `BLACKWALL // SECURITY SUITE MK.III` (`4×2` compact to `4×4` tall)
<table>
  <tr>
    <td width="65%" align="center">
      <img src="docs/screenshots/widgets/12_blackwall.jpg" alt="BLACKWALL // SECURITY SUITE Widget" width="100%" />
    </td>
    <td width="35%" align="center">
      <img src="docs/screenshots/blackwall_audit.jpg" alt="Blackwall 6-Point Security Audit" width="100%" />
    </td>
  </tr>
</table>

**Real Android security hardening — not cosmetic switches:**
- **1 · `STEALTH`**: Cuts GPS location plus hidden background Wi-Fi scanning (`wifi_scan_always_enabled=0`) and BLE beacon scanning (`ble_scan_always_enabled=0`).
- **2 · `DNS ICE`**: Enforces encrypted threat-blocking Private DNS presets (`Quad9`, `AdGuard`, `Cloudflare Security`) and flags unfiltered DNS.
- **3 · `VAULT LOCK`**: Wipes your clipboard, hides sensitive 2FA notifications from the lock screen, tightens screen auto-lock timeout to 30s, and supports optional opt-in Device Admin (`force-lock` only) for 1-tap panic hard lock.
- **4 · `FIREWALL`**: Built-in local Android `VpnService` supporting **Per-App Whitelist Firewall** (allow only your trusted apps online) or full **Airgap Mode** with live blocked-packet telemetry.
- **6-Point Live Security Audit**: Tap the Blackwall shield to scan your device (including third-party Accessibility spyware detection) with 1-tap Fix actions.

#### 10. `SIGNAL // NETWORK DIAGNOSTICS` (`4×2` main, `4×1` strip, `2×2` tile)
<table>
  <tr>
    <td width="54%" align="center">
      <img src="docs/screenshots/widgets/13_signal.jpg" alt="SIGNAL // NETWORK DIAGNOSTICS Widget" width="100%" />
    </td>
    <td width="46%" valign="top">
      <b>Live cellular &amp; Wi-Fi RF telemetry on your home screen.</b><br/><br/>
      • Real <b>5G NR / LTE / Wi-Fi</b> detection with live <b>RSRP/RSSI <code>dBm</code></b> &amp; signal bars.<br/>
      • Live <b>Down / Up throughput</b> + 60-second glowing oscilloscope traffic waveform.<br/>
      • On-demand <b>Ping &amp; Jitter</b> probe to <code>8.8.8.8</code> (tap body to diagnose).<br/>
      • <b>Data Consumed Today &amp; Monthly Limit</b> progress bars.<br/>
      • Resizes cleanly into <code>4×2</code> full graph, <code>4×1</code> strip, or <code>2×2</code> tile.
    </td>
  </tr>
</table>

#### 11. `CYBERWARE // QUICK TOGGLES` (`4×2`) & 12. `DATA SHARD // QR` (`4×2`)
<table>
  <tr>
    <td width="50%" align="center">
      <img src="docs/screenshots/widgets/05_quick_toggles.jpg" alt="CYBERWARE // QUICK TOGGLES Widget" width="100%" /><br/>
      <b>CYBER // Quick Toggles (<code>4×2</code>)</b><br/>
      <sub>4-card hardware bay for <b>Torch</b>, <b>Focus (DND)</b>, <b>5G Net / Wi-Fi</b>, and <b>Location (GPS)</b> — live-synced with system toggles via ContentObservers &amp; CameraManager TorchCallback.</sub>
    </td>
    <td width="50%" align="center">
      <img src="docs/screenshots/widgets/15_qr_shard.jpg" alt="DATA SHARD // QR Widget" width="100%" /><br/>
      <b>CYBER // Data Shard QR (<code>4×2</code>)</b><br/>
      <sub>100% offline pure-Java <b>Hotspot &amp; Wi-Fi QR generator</b> with multi-network switching, <b>Privacy Shield</b> (masked by default with 5-min auto-hide timer), and bright fullscreen scan mode.</sub>
    </td>
  </tr>
</table>

#### 13. `CYBERPSYCHOSIS // NEURAL LOAD` (`4×2`)
<table>
  <tr>
    <td width="54%" align="center">
      <img src="docs/screenshots/widgets/09_cyberpsychosis.jpg" alt="CYBERPSYCHOSIS // NEURAL LOAD Widget" width="100%" />
    </td>
    <td width="46%" valign="top">
      <b>Cyberpunk screen-time monitor that actually keeps you off doomscrolling.</b><br/><br/>
      • Accurate daily screen-time tracking via <code>UsageStatsManager</code> (handles multi-instance activities cleanly and separates Gemini from Google).<br/>
      • Radial limit gauge against your custom daily quota (<code>2h–8h</code>), <b>Top 3 Neural Drains</b> with segmented bars, <b>vs-Yesterday % delta</b>, and a <b>1-tap Focus Mode (DND)</b> button.
    </td>
  </tr>
</table>

---

### III. Audio & Gear

#### 14. `SONIC // SHARD` — Pure Cyberdeck Audio Scanner (`2×2`)
<table>
  <tr>
    <td width="46%" align="center">
      <img src="docs/screenshots/widgets/20_sonic_shard.jpg" alt="SONIC // SHARD Audio Scanner" width="100%" />
    </td>
    <td width="54%" valign="top">
      <b>Brand-free 2×2 glowing acoustic equalizer &amp; 1-tap song finder.</b><br/><br/>
      • Centered glowing <b>56-bar radial equalizer core</b> with a 7-bar acoustic waveform inside Kiroshi targeting brackets.<br/>
      • 1-tap <code>ID TRACK &gt;</code> flashes active <code>LISTENING</code> feedback and jumps straight into instant song recognition (<b>Shazam</b> instant-tag primary, automatic <b>Google Song Search</b> fallback).<br/>
      • Subtle 1-line <code>LAST SCAN</code> timestamp ticker that opens your recognized song history on tap.
    </td>
  </tr>
</table>

#### 15. `AUDIO LINK // UNIVERSAL BUDS HUD` (`4×2` rings, `4×1` strip, `2×2` mini)
<table>
  <tr>
    <td width="64%" align="center">
      <img src="docs/screenshots/widgets/16_buds_rings.jpg" alt="AUDIO LINK // BUDS 4x2 Ring Gauges" width="100%" /><br/>
      <b>4×2 Multi-Ring Tactical Gauges</b>
    </td>
    <td width="36%" align="center">
      <img src="docs/screenshots/widgets/10_buds_mini.jpg" alt="AUDIO // BUDS 2x2 Mini" width="100%" /><br/>
      <b>2×2 Compact Mini Tile</b>
    </td>
  </tr>
</table>

Universal Bluetooth earbuds widget supporting **CMF / Nothing** (Left, Right, Case battery + ANC / Transparency / Off switching), **Sony**, **Skullcandy Rail**, **AirPods**, **Bose**, **JBL**, and any standard A2DP/HFP headset — with live battery rings, volume `-`/`+`, and Play/Pause controls.

---

### IV. Navigation, AI & Launchers

#### 16. `SECTOR // TACTICAL GPS MAP` (`2×2 → 4×2`)
<table>
  <tr>
    <td width="52%" align="center">
      <img src="docs/screenshots/widgets/07_sector_map.jpg" alt="SECTOR // TACTICAL GPS MAP Widget" width="100%" />
    </td>
    <td width="48%" valign="top">
      <b>Live Kiroshi cyan minimap right on your home screen.</b><br/><br/>
      • Fetches real dark-styled vector/raster tiles around your live GPS location with tactical radar reticle &amp; elevation scales.<br/>
      • Supports multiple custom saved waypoints, live <b>Walk / Drive OSRM ETA</b>, and automatic <code>ON SITE</code> arrival lock.<br/>
      • Keeps a dimmed cached map visible when GPS is paused and reloads automatically the moment Location turns back on. 1-tap <code>OPEN MAPS</code> navigation.
    </td>
  </tr>
</table>

#### 17. `NEURAL LINK // SELECT AI` (`4×3 → 4×4`)
<table>
  <tr>
    <td width="52%" align="center">
      <img src="docs/screenshots/widgets/08_neural_link.jpg" alt="NEURAL LINK // SELECT AI Widget" width="100%" />
    </td>
    <td width="48%" valign="top">
      <b>Your 6-slot AI command matrix.</b><br/><br/>
      • Instant 1-tap launch into <b>Perplexity</b>, <b>Gemini</b>, <b>Claude</b>, <b>ChatGPT</b>, <b>Muse (Meta AI)</b>, and <b>Grok</b> — falling back cleanly to web if an app isn't installed.<br/>
      • Flashes electric Cyber Yellow on tap via a BAL-safe translucent launcher and clears immediately as the AI app opens.
    </td>
  </tr>
</table>

#### 18. `NETRUNNER // SEARCH BAR` (`4×1`), 19. `DOCK // CYBERDECK BAR` (`4×1`) & 20. `QUICK DECK` (`4×1`)
<table>
  <tr>
    <td width="50%" align="center">
      <img src="docs/screenshots/widgets/06_search_bar.jpg" alt="NETRUNNER // SEARCH BAR Widget" width="100%" /><br/>
      <b>CYBER // Search Bar (<code>4×1</code>)</b><br/>
      <sub>Custom callsign prompt with 1-tap Google Search, Voice Search, and Lens Visual Scanner.</sub>
    </td>
    <td width="50%" align="center">
      <img src="docs/screenshots/widgets/14_dock.jpg" alt="DOCK // CYBERDECK BAR Widget" width="100%" /><br/>
      <b>CYBER // Dock Bar (<code>4×1</code>)</b><br/>
      <sub>5 customizable neon-bloom app slots (pick any installed apps) with active glow on last-opened app. Also pairs with <b>CYBER // Quick Deck (<code>4×1</code>)</b> for auto-detected AI / Mail / Maps / Media / Settings shortcuts.</sub>
    </td>
  </tr>
</table>

---

## Authentic Anti-Fatigue Design System

Cyberdeck 2077 includes **two switchable authentic palettes** right in the Admin Dashboard (plus a **1-Tap Android System Theme Switcher** for Quick Settings & Material You):

| Token | Kiroshi Optic Slate *(Default)* | V's Journal Maroon | Role |
| --- | :---: | :---: | --- |
| **Deep Obsidian Glass** | `#080B12` | `#080B12` | Translucent OLED panel backing |
| **Structural Rail Border** | `#50949D` | `#7C2626` | Quiet hairline outer frame & hazard stripes (zero eye fatigue) |
| **Kiroshi Cyan** | `#5EF6FF` | `#5EF6FF` | Unified glowing headers, active states, live hero telemetry |
| **Status Green** | `#1DB866` | `#1DB866` | Live feeds, optimal system & low-exposure badges |
| **Alert Coral** | `#EC6458` | `#EC6458` | Strictly reserved for real warnings, alerts & off-state threats |
| **Solar / Focus Gold** | `#FCEE0A` | `#FCEE0A` | Solar daylight arcs & Neural Link active launch flash |
| **Ice White / Slate** | `#EBF4FA` / `#A9B4C8` | `#EBF4FA` / `#A9B4C8` | Primary readouts & crisp secondary labels |

**Bundled Typography**: **Rajdhani** (`Bold`, `SemiBold`, `Medium`) for HUD headers and hero figures paired with **CyberMono-Medium** for tabular aligned telemetry.

---

## Install & Setup

1. Download the latest signed **`Cyberdeck-2077.apk`** from the [Releases](../../releases) page (or build from source below).
2. Install on Android 12+ (`minSdk 31`, tested up to Android 17 / Nothing OS 5.0):
   ```bash
   adb install -r Cyberdeck-2077.apk
   ```
3. Open **Cyberdeck 2077** to browse all **20 widgets** in the plain-English **Admin Dashboard**, tap **CHECK UPDATES** anytime to pull future GitHub releases in 1 tap directly on your phone, set your **Callsign**, pick your **Widget Color Palette**, and pin widgets straight to your home screen.
4. **Optional Power-User ADB Unlock** *(enables 1-tap Android System Theme switching, 1-tap GPS/Stealth radio kill, Private DNS ICE switching, and 1-tap Focus/DND toggles)*:
   ```bash
   adb shell pm grant io.stambeto.cyberdeck2077 android.permission.WRITE_SECURE_SETTINGS
   adb shell cmd notification allow_dnd io.stambeto.cyberdeck2077
   ```

---

## Build from Source (Zero Gradle)

Compiled directly with Android SDK `aapt2`, `javac` (`-source 8 -target 8`), `d8`, and `apksigner` in ~3 seconds:

```bash
export ANDROID_TOOLCHAIN=/path/to/android-toolchain   # jdk/ + sdk/platforms/android-35 + sdk/build-tools/35.0.0
./build.sh
```

Regenerate the bundled 64-icon pack (ADW / Nova / Nothing Launcher compatible):
```bash
python3 generate_icons.py
```

---

## License & Disclaimer

Personal fan customization project inspired by *Cyberpunk 2077*. All *Cyberpunk 2077* trademarks belong to CD PROJEKT S.A. and their respective rights holders. Zero tracking, zero third-party SDKs, and zero personal credentials are included in this repository.
