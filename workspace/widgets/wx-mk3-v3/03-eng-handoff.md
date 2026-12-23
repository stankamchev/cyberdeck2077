# WX-MK3-V3 Engineering Handoff

## Implementation

Updated the existing `WeatherWidgetProvider` to the asymmetric weather dashboard layout and retained its six classification/emblem cases. Rendering uses one opaque `RGB_565` bitmap, computes a screen aware clamp, recycles the bitmap after full `updateAppWidget`, and exposes a zero bitmap text fallback. The cache remains in global `cyberdeck_prefs`; successful values and `wx_sync_epoch_ms`, `wx_sync_state`, and `wx_sunset` are persisted together. A bounded Open-Meteo request keeps the existing coordinate and cached GPS flow.

Added the weather `JobService` registration, a 30 minute network constrained `JobScheduler` task, and changed weather provider metadata to `updatePeriodMillis="0"`. Boot rendering is cache only. Removing the last weather widget cancels its job without removing shared weather data.

## Designer behavioral bullet coverage

1. **Initial placement/default:** [WeatherWidgetProvider.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java:70) renders cache in `onUpdate`; [WeatherWidgetProvider.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java:387) selects placeholders and `NO FIX // CONFIGURE` / `OFFLINE // NO CACHE` when data is absent. Resize re-renders cache at lines 75–79.
2. **Taps/cache keys:** [WeatherWidgetProvider.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java:86) reads the originating ID and persists `SYNCING`; [WeatherWidgetProvider.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java:330) binds per-ID immutable root refresh actions; successful global cache writes are at lines 258–280. Unconfigured location opens `MainActivity` at lines 330–333.
3. **Time:** [WeatherWidgetProvider.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java:254) records UTC epoch and legacy display time; age/state are resolved at lines 394–401 and shown in the footer at lines 470–472. No ticking UI or alarm is used.
4. **Refresh/battery:** `onUpdate` is cache only at [WeatherWidgetProvider.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java:70); the scheduler requires network, disables battery-not-low gating, and runs every 30 minutes at lines 483–492. Bounded request timeouts and HTTP failure handling are at lines 182–186; XML cadence is zero at [widget_weather_info.xml](/home/stambeto/Work/cyberdeck2077/res/xml/widget_weather_info.xml:11). Boot refresh renders cache only at [BootAndRefreshReceiver.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/BootAndRefreshReceiver.java:24).
5. **Resize:** options callback and live dimensions are at [WeatherWidgetProvider.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java:75) and lines 305–323; compact content suppression is at lines 404, 427–436, and 462. Root receives the full-card action at lines 327–338.
6. **Active/inactive status:** [WeatherWidgetProvider.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java:393) maps `SYNCING`, `ERROR`, fresh `OK`, and aged `OK` to `SYNC`, `OFFLINE`, `LIVE`, and `STALE`; status palette and header LED are at lines 396–416.
7. **Offline/stale:** required payload fields are validated before writes at [WeatherWidgetProvider.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java:194); failed fetches preserve successful values and set `ERROR` at lines 293–297. Missing optional visibility/sunset render as `--` at lines 217, 434, and 477–481.
8. **Permission/location fallback:** cached automatic GPS lookup and manual coordinate fallback are at [WeatherWidgetProvider.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java:141); a denied location permission falls through to manual coordinates at lines 141–165. No coordinates set `ERROR` and render configuration/placeholder state at lines 167–171; configuration activity binding is at lines 330–333.
9. **Multi-instance/reboot:** per-instance immutable request identity and shared cache rendering are at [WeatherWidgetProvider.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java:305) and lines 330–338. Boot is cache-only at [BootAndRefreshReceiver.java](/home/stambeto/Work/cyberdeck2077/src/io/stambeto/cyberdeck2077/BootAndRefreshReceiver.java:24); periodic job setup is at WeatherWidgetProvider.java:483–508; last-instance deletion cancels only the job at lines 510–516.

## Bitmap evidence

The provider caps render scale at 2× resolved dp and uses `RGB_565` (2 bytes/pixel). For the wide bucket maximum, the uncapped transmitted bitmap is 880×560 = **985,600 bytes**.

- **720×1600 HD+:** device cap `6×720×1600 = 6,912,000`; 35% cap `2,419,200`; effective ceiling is `min(2,419,200, 2,419,200) = 2,419,200`; bitmap 985,600 bytes (14.26% of device cap and 40.74% of studio ceiling).
- **420dpi / 1080×2392:** device cap `6×1080×2392 = 15,500,160`; 35% cap `5,425,056`; effective ceiling remains 2,419,200 due studio cap; bitmap 985,600 bytes (6.36% of device cap). Density is clamped to 2× dp, so 420dpi does not increase this target.

Runtime clamp is applied using current display bounds before allocation at `WeatherWidgetProvider.java:308–323`. No Android device/emulator memory, resize, or battery soak was available in this engineering run; those measurements remain for QA and must not be inferred from byte arithmetic.

## Build evidence

- `./build.sh`: exit 0; APK produced and its embedded `apksigner verify --verbose` returned `Verifies`.
- Explicit `/home/stambeto/.gemini/antigravity/scratch/android-toolchain/sdk/build-tools/35.0.0/apksigner verify --verbose Cyberdeck-2077.apk`: passed; one signer, v3 scheme true.
- Compiler output: bootstrap class path warning for `-source 8`, plus repository deprecation notes. No compilation errors.

## Changed implementation files

- `src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java`
- `res/xml/widget_weather_info.xml`
- `res/layout/widget_weather.xml`
- `AndroidManifest.xml` (weather job service declaration)
- `src/io/stambeto/cyberdeck2077/BootAndRefreshReceiver.java` (weather boot render changed to cache-only)

The checkout had extensive unrelated pre-existing modifications. They were left in place.

The earlier `BLOCKER.md` is historical; the five issues it records were superseded by the explicit decisions in `prompts/04-pm-to-engineer-resume.md` and are implemented in this handoff.

STATUS: COMPLETE
