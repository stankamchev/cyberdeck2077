# WX-MK3-V3 Remediation Handoff — Round 1

## BUG-WX-MK3-V3-R1-01 fix

The normal and render-error `RemoteViews` now use the same `bindRootAction` helper in `WeatherWidgetProvider.java:328–335`. The helper at lines 341–354 selects configuration when no location is configured; otherwise it creates one explicit broadcast PendingIntent using `ACTION_REFRESH`, carries the originating `appWidgetId`, uses request code `1000 + appWidgetId`, and sets `FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT`. It binds the action to `R.id.root_weather` for both paths. The error branch still hides the bitmap and displays the text-only retry message (`:330–336`).

Source-level verification: the configured branch creates a single explicit `WeatherWidgetProvider` broadcast; receiver validation reads the widget ID at lines 86–94. The unconfigured branch targets `MainActivity`. No layout, weather data flow, six condition modes, schedule, or other widget was changed for this remediation.

## Build and signature evidence

- `./build.sh`: exit 0, produced `Cyberdeck-2077.apk`, embedded signature verification returned `Verifies` with one signer and v3 scheme true.
- Configured signature command: `PATH=/home/stambeto/.gemini/antigravity/scratch/android-toolchain/jdk/bin:$PATH /home/stambeto/.gemini/antigravity/scratch/android-toolchain/sdk/build-tools/35.0.0/apksigner verify --verbose Cyberdeck-2077.apk`: passed; one signer, v3 scheme true.
- Compiler output contains the Java 8 bootstrap class path warning and deprecation notes; no compilation errors.

## Recheck limits

Static source confirms the retry/configuration binding, explicit target, ID extra, immutable flag, and per-instance request code. Runtime forcing/tapping of the fallback was not possible because no ADB device is attached. Per the QA report, device-level battery and Android 17 memory gates also remain unverified. No device telemetry is claimed.

Changed for this remediation: `src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java` only.

STATUS: COMPLETE
