# CYBERDECK 2077 // Android HUD Widgets, Radio & Icon Pack

> **Turn your Android home screen into a Night City Cyberdeck.**  
> Seven custom Canvas-rendered Cyberpunk 2077 HUD widgets, a 15-station **RADIO // NIGHT FM** official OST tuner with live animated cyan/magenta equalizer bars, a 64-icon Cyberpunk pack, and custom Night City wallpapers — built in pure Java + Android SDK with zero third-party dependencies.

---

## Showcase

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/home_hud.png" alt="Cyberdeck 2077 Home Screen HUD" width="260" /><br/>
      <b>Main Cyberdeck HUD</b><br/>
      <sub>ID Banner · Chrono + Cal · Sector Weather · Vitals HUD · Quick Deck</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/radio_widget.png" alt="Step Counter and Night FM Radio Widget" width="260" /><br/>
      <b>Pedometer &amp; Radio Widget</b><br/>
      <sub>Live Step Counter + 4×2 RADIO // NIGHT FM with animated EQ</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/night_fm_app.png" alt="RADIO // NIGHT FM 15-Station Tuner" width="260" /><br/>
      <b>RADIO // NIGHT FM Tuner</b><br/>
      <sub>All 15 Cyberpunk 2077 stations with live 60 FPS equalizer</sub>
    </td>
  </tr>
</table>

### All 15 Official Cyberpunk 2077 Radio Station Emblems

<p align="center">
  <img src="docs/screenshots/radio_stations_art.png" alt="15 Cyberpunk 2077 Radio Station Emblems" width="880" />
</p>

---

## What's Inside

### 7 Custom Home-Screen HUD Widgets
Every widget is rendered with custom chamfered HUD geometry, subtle CRT scanlines, diagonal cyber-grid sheen, 45° neon red-to-yellow borders (`#FF2D55 → #F2E600`), and bundled display fonts (**Chakra Petch**, **Rajdhani**, **Electrolize**, **Teko**):

| Widget | Size | Details |
| --- | :---: | --- |
| **CYBER // ID Banner** | `4 × 1` | Netrunner callsign nameplate with hazard stripes and live sync indicator |
| **CYBER // Chrono + Cal** | `4 × 2` | Electric-yellow Night City clock + integrated monthly calendar with today highlight |
| **CYBER // Sector Weather** | `2 × 2` | Live temperature, range, humidity, wind speed, and custom vector icon via Open-Meteo |
| **CYBER // Vitals HUD** | `2 × 2` | Live battery %, temperature, voltage, RAM usage, and storage gauges with tap-to-rescan |
| **CYBER // Quick Deck** | `4 × 1` | 5-slot chamfered quick-launch dock (`AI`, `MAIL`, `MAPS`, `MEDIA`, `SYS`) |
| **CYBER // Step Counter** | `2 × 2` | Daily step gauge (8,000-step goal) using Android's `TYPE_STEP_COUNTER` sensor |
| **RADIO // NIGHT FM** | `4 × 2` | 15-station Cyberpunk 2077 radio deck with station art, live animated cyan/pink equalizer bars, 3-state controls (`STANDBY` → `LOADING / PAUSE` → `ON AIR`), and YouTube Music sync |

---

### RADIO // NIGHT FM — All 15 Cyberpunk 2077 Stations
Includes all 11 launch stations, 3 Update 2.0 stations, and Update 2.5's *Cyberpunk: Edgerunners* station — each with bespoke station artwork and verified in-game soundtrack playlists on YouTube Music:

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

### Custom Icon Pack & Wallpapers
- **64 bespoke Cyberpunk app icons** generated via [generate_icons.py](generate_icons.py) in standard ADW/Nova `appfilter.xml` format (supported by Nova, Lawnchair, Niagara, Smart Launcher, etc.).
- **15 bespoke Cyberpunk 2077 radio station emblems** generated via [generate_radio_art.py](generate_radio_art.py).
- **Matching Night City home & lock screen wallpapers** (`cp2077_home.png`, `cp2077_lock.png`).

---

## Palette

| Token | Hex | Role |
| --- | --- | --- |
| Electric Yellow | `#F2E600` | Primary display digits, callsign, active accents |
| Cyber Cyan | `#00E5FF` | Secondary telemetry, active play states, equalizer bars |
| Neon Magenta | `#FF3EA5` | Accent stripes, pause states, equalizer bars |
| Crimson Red | `#FF2D55` | Chamfered HUD gradient borders |
| Bio Green | `#91DB70` | Online / battery / connected stream status |
| Deep Night | `#040509` | OLED background |

---

## Install & Setup

1. Grab the latest signed **`Cyberdeck-2077.apk`** from the [Releases](../../releases) page (or build from source below).
2. Install on Android 12+ (`minSdk 31`, tested on Android 17 / Nothing OS 5.0):
   ```bash
   adb install -r Cyberdeck-2077.apk
   ```
3. Long-press your home screen → **Widgets** → **Cyberdeck 2077** and drag any of the 7 HUD panels onto your page.
4. *(Optional)* Open **Cyberdeck 2077** and tap **ENABLE STEP COUNTER ACCESS** to grant Activity Recognition for the Pedometer widget.
5. *(Optional)* Open **RADIO // NIGHT FM** and tap **YOUTUBE MUSIC SYNC** once to enable Android Notification Access (`NIGHT FM Media Sync`) so the widget mirrors live track titles, animated equalizer bars, and background Play/Pause/Prev/Next controls.

---

## Build from Source

Built directly with Android SDK `aapt2`, `javac`, `d8`, and `apksigner` (no Gradle required):

```bash
export ANDROID_TOOLCHAIN=/path/to/android-toolchain   # contains jdk/ and sdk/platforms/android-35 + sdk/build-tools/35.0.0
./build.sh
```

Regenerate artwork:
```bash
python3 generate_icons.py       # 64 app icons
python3 generate_radio_art.py   # 15 Cyberpunk 2077 radio station emblems
```

---

## License & Disclaimer

Personal fan customization project inspired by *Cyberpunk 2077*. All *Cyberpunk 2077* trademarks, station names, and official soundtrack copyrights belong to CD PROJEKT S.A. and their respective rights holders. No copyrighted audio files are included in this repository.
