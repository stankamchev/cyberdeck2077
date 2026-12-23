# WX-MK3-V3 Founder-Directed Visual Rework Handoff

## Reference comparison checklist

Inspected the exact supplied image `/home/stambeto/Downloads/wx_mk3_v3.jpg`. Its file dimensions are **1344×756px** (the PM handoff text listed 1344×768px; source file dimensions were used). The comparison below is source-based; no device screenshot was taken.

| Reference region | Source comparison / implementation evidence |
|---|---|
| **Frame** | Full-surface opaque `BG_MAIN` plus shared chamfered `drawHudPanelMk2`, using theme-aware frame/corner accents (`WeatherWidgetProvider.java:386–390, 419`). Inner cards use the shared frame/highlight palette (`:580–587`). |
| **Header** | `WX // <configured city>` at left, shared `drawWidgetHeaderAt` status/LED/hatch/divider grammar with scaled `HDR_*` values (`:416–426`). No city is hardcoded from the image. |
| **Hero** | Left temperature, condition, feels-like, and weather emblem are drawn from the global cache (`:397–410, 441–470`). The weather emblem preserves clear day/night, cloudy, fog, rain, thunderstorm, and snow/freezing branches (`:358–365, 727–749`). |
| **Forecast** | Four cached time/temperature/POP slots at upper right, smoothed cyan curve and points, and five segmented rain ticks per slot (`:476–536`). Missing cache renders dashes with inactive ticks. |
| **Daily range / slider** | Lower-left panel now has LO/HI values, a cyan-to-amber track, a current-temperature thumb clamped to `[0,1]`, and sunset in the header (`:538–540, 606–651`). Missing cache renders placeholders and no live thumb. |
| **Metric cards** | Wide renders three equal humidity/wind/visibility panels; humidity includes segmented bars and wind shows direction (`:545–575`). Standard keeps humidity/wind and moves visibility to footer metadata (`:586–590`). Compact suppresses the lower cards. |

The image’s wide hierarchy is preserved in the renderer’s body split and wide-specific lower zone. Region positions flow from the measured widget dp dimensions rather than an image-sized hardcoded canvas. The output bitmap is derived from each appWidgetId’s resolved width/height and has the same aspect ratio; `fitXY` fills the matching RemoteViews surface (`:298–319, :386–393`, `res/layout/widget_weather.xml:2–10`). The earlier one-off fixed 1000×540 renderer helpers remain removed.

## Size behavior review matrix

The provider resolves actual per-instance options, caps raster scale at 2× density, then applies the runtime bitmap-memory clamp (`WeatherWidgetProvider.java:298–319`). Standard wins the overlap between compact and standard bounds so the required default 270×135dp size shows the daily slider. Compact covers the 250×120dp minimum; wide adds the third metric card and full breathing room through 440×280dp.

| Bucket | Layout behavior | Maximum 2×-dp bitmap | RGB_565 IPC bytes |
|---|---|---:|---:|
| **Compact:** 250–299×120–149dp, except sizes classified standard below | Header, hero/condition/feels-like, four forecast slots and POP ticks; no daily/metric lower panels; full-card tap remains | 598×298px | **356,408** |
| **Standard:** 270–349×135–184dp (priority in overlap; includes default 270×135dp) | Hero, four-slot plot, daily slider/sunset, humidity/wind; visibility in footer | 698×368px | **513,728** |
| **Wide:** 350–440×185–280dp | Full reference hierarchy, daily slider/sunset, three equal humidity/wind/visibility cards | 880×560px | **985,600** |

The design spec’s compact and standard intervals overlap at 270–299×135–149dp. Standard priority honors the explicitly declared default 270×135dp and ensures the daily range slider is available there; compact remains active at the 250×120dp minimum. All rendered bounds stay within metadata minResize 250×120dp and maxResize 440×280dp.

Memory arithmetic:

- **720×1600 HD+:** `6×720×1600 = 6,912,000` byte device cap; 35% is **2,419,200 bytes**. Wide bitmap is **985,600 bytes**, 14.26% of device cap.
- **420dpi / 1080×2392:** density is limited to 2× dp. Device cap is `6×1080×2392 = 15,500,160`; 35% is **5,425,056 bytes**. Studio ceiling remains **2,419,200 bytes**; wide bitmap remains **985,600 bytes**, 6.36% of device cap.
- Runtime limit is `min(2,419,200, floor(0.35×6×screenWidth×screenHeight))`, applied before allocation. The bitmap is opaque `RGB_565` at 2 bytes/pixel (`:302–316, :386–390`).

## Behavior preservation

- Existing provider identity, Open-Meteo source, global cache, scheduler, city/GPS configuration, sync state, and refresh target remain in place.
- Six condition cases remain distinct (`WeatherWidgetProvider.java:358–365, 727–749`).
- The R1 fallback click fix remains: both normal and text-only error RemoteViews call `bindRootAction`, preserving configuration fallback and the originating widget ID (`:323–347`).
- No other widget or dependency was changed.

## Build evidence and limits

- `./build.sh`: exit 0; produced `Cyberdeck-2077.apk`; embedded `apksigner` reported `Verifies`, one signer, v3 scheme true.
- Configured explicit verification `PATH=/home/stambeto/.gemini/antigravity/scratch/android-toolchain/jdk/bin:$PATH /home/stambeto/.gemini/antigravity/scratch/android-toolchain/sdk/build-tools/35.0.0/apksigner verify --verbose Cyberdeck-2077.apk`: passed; one signer, v3 scheme true.
- Compiler output retains the Java 8 bootstrap class path warning and deprecation notes; no compilation errors.
- No ADB device is attached. Actual launcher screenshots, rendered clipping/overlap, touch geometry, runtime palette/font-scale fidelity, battery soak, and Android 17 memory telemetry remain unverified. No runtime fidelity or device-gate PASS is claimed.

Files changed for this Founder-directed rework: `src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java`. Prior unrelated work was preserved.

STATUS: COMPLETE
