# WX-MK3-V3 Visual Restart Handoff — Round 2

## Visual implementation

Replaced the prior fixed 1000×540 composition and removed its unused legacy matrix/range/chart helpers. The fresh renderer is `WeatherWidgetProvider.java:386–610`. It paints at the resolved per-instance dp width and height, scales the Canvas independently to the exact bitmap dimensions, uses `CyberStyle.drawHudPanelMk2` for the opaque chamfered shell, and uses `CyberStyle.drawWidgetHeaderAt` with uniformly scaled `HDR_*` values for the title/status/hatch/divider grammar (`:416–428`). Panel borders/accent strokes use palette-aware CyberStyle frame/highlight tokens. Cached CyberStyle fonts and high contrast labels are used throughout.

The renderer preserves the approved two-column hierarchy: temperature/condition/feels-like and emblem on the left; four-slot temperature/rain chart on the right; standard and wide add daily range/sunset and metric cards. Compact hides the lower detail cards. The six cases remain selected in `classifyCase` (`:358–365`) and retain their distinct emblem routines (`:657–683`); clear night remains day/night-aware and freezing remains represented by the snow/freezing treatment.

The R1 root action fix remains intact: both successful and fallback RemoteViews call `bindRootAction` (`:323–330`), whose explicit immutable activity/broadcast actions preserve the no-location configuration behavior and per-widget refresh ID/request code (`:336–354`). Data flow, scheduling, cache behavior, and unrelated widgets were not changed during this visual restart.

## Source-based size and layout review matrix

`renderAndPush` resolves dimensions separately for every `appWidgetId` (`:298–319`). It caps density rendering at 2×, applies the runtime bitmap byte clamp, and calls the dp renderer with the same resolved dimensions. `widget_weather.xml:2–10` has match-parent root/image and `fitXY`; because bitmap dimensions derive from the same `dpW:dpH` pair, the image occupies the measured widget surface without a fit-center letterbox.

| Bucket | Source branch and content | Max raster target at 2× dp | RGB_565 bytes |
|---|---|---:|---:|
| Compact 250–299×120–149dp | `WeatherWidgetProvider.java:412–413, 441–510`; hero + condition + feels-like, four forecast slots; lower metric/range cards suppressed | 598×298px | 598×298×2 = **356,408** |
| Standard 270–349×135–184dp | `WeatherWidgetProvider.java:412–413, 441–510, 517–561`; hero + chart, daily range/sunset, humidity and wind | 698×368px | 698×368×2 = **513,728** |
| Wide 350–440×185–280dp | `WeatherWidgetProvider.java:413, 441–510, 517–561`; full approved hierarchy with daily range/sunset and humidity/wind/visibility | 880×560px | 880×560×2 = **985,600** |

The spec’s compact and standard intervals overlap at 270–299×135–149dp. The renderer gives the explicitly named compact bucket priority there, then selects wide for the stated wide interval, and treats remaining supported dimensions as standard. This makes the bucket choice deterministic while preserving the original declared min/max metadata. All drawing coordinates derive from the actual `dpW` and `dpH`; no fixed aspect canvas remains. Raster target sizing and the <=2× density cap are at `WeatherWidgetProvider.java:300–315`; XML image scaling is `widget_weather.xml:10`.

Memory arithmetic:

- **720×1600 HD+:** `6×720×1600 = 6,912,000` byte device cap; 35% is `2,419,200` bytes. Wide target is `985,600` bytes (14.26% of device cap, below the 2,419,200-byte studio ceiling).
- **420dpi / 1080×2392:** density is capped to 2× dp. Device cap is `6×1080×2392 = 15,500,160`; 35% is `5,425,056`; effective runtime ceiling remains `min(2,419,200, 5,425,056) = 2,419,200`. Wide target remains `985,600` bytes (6.36% of device cap).
- Runtime clamp is calculated before allocation at `WeatherWidgetProvider.java:310–323`; actual device memory telemetry and 3× lifecycle cycles were not available.

## Build evidence

- `./build.sh`: exit 0; built `/home/stambeto/Work/cyberdeck2077/Cyberdeck-2077.apk`; embedded `apksigner` reported `Verifies`, one signer, v3 scheme true.
- Configured explicit command `PATH=/home/stambeto/.gemini/antigravity/scratch/android-toolchain/jdk/bin:$PATH /home/stambeto/.gemini/antigravity/scratch/android-toolchain/sdk/build-tools/35.0.0/apksigner verify --verbose Cyberdeck-2077.apk`: passed, one signer, v3 scheme true.
- Compiler output includes the Java 8 bootstrap class path warning and deprecation notes; no compilation errors.

## Device validation limits

No ADB device is connected. No live launcher screenshots, rendered clipping/touch observations, battery soak, `dumpsys` memory evidence, or Android 17 runtime IPC results are claimed. Round 3 QA must retain those gates as BLOCKED unless a device becomes available.

Files changed in this visual restart: `src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java`, `res/layout/widget_weather.xml`. Pre-existing unrelated work remains untouched.

STATUS: COMPLETE
