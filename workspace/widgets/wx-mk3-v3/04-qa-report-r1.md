# WX-MK3-V3 QA Report — Round 1

## Verdict

**OVERALL VERDICT: FAIL**

Static/build checks completed. Device-dependent telemetry and rendered behavior are **BLOCKED** because `adb devices -l` could not connect to the ADB daemon in this environment. ADB raw output: `could not install *smartsocket* listener: Operation not permitted`; `/dev/bus/usb` is absent. No battery, memory, screenshots, runtime taps, or lifecycle telemetry are claimed.

## Device availability and raw build evidence

- Device inventory command: `adb devices -l`.
- Result: ADB daemon failed to start; no device inventory was returned.
- `./build.sh`: exit 0; output: `Built /home/stambeto/Work/cyberdeck2077/Cyberdeck-2077.apk`; compiler emitted `warning: [options] bootstrap class path not set in conjunction with -source 8` and deprecation notes.
- Build's configured apksigner verification: `Verifies`; v3 scheme true; one signer.
- Separate `apksigner verify --verbose Cyberdeck-2077.apk`: not run successfully because `apksigner` is not on PATH (`/usr/bin/bash: line 1: apksigner: command not found`). The build's embedded verification is the available signature evidence.
- Files inspected: `WeatherWidgetProvider.java`, `widget_weather_info.xml`, `widget_weather.xml`, `AndroidManifest.xml`, design spec, approval and engineering handoff.

## Seven-pillar results

1. **Build, Static & Logic — FAIL.** Build succeeded and embedded signature verification passed. Static checks confirm `updatePeriodMillis="0"` (`res/xml/widget_weather_info.xml:11`), network-constrained 30-minute scheduler with `setRequiresBatteryNotLow(false)` (`WeatherWidgetProvider.java:482-488`), immutable per-ID tap refresh PendingIntent (`:332-335`), and no `partiallyUpdateAppWidget` or forbidden exact/allow-while-idle API in this provider. Six weather cases exist (`:354-360`), failures preserve weather values and update state only (`:290-294`), and sunset is extracted as HH:mm (`:473-477`). `goAsync()` completion is guarded and finished in `finally` (`:121-129`, `:295-298`). The render/IPC exception fallback (`:337-343`) claims retry in its text/description but does not bind a PendingIntent; reported as BUG-WX-MK3-V3-R1-01. Compiler emitted one Java 8 bootstrap warning, so the zero-warning gate is not met. No visual or runtime behavior is inferred.
2. **Visual & Multi-Launcher — BLOCKED (no adb device connected).** No screenshots or launcher/device rendering available. Clipping, contrast, palettes, resize buckets, wallpaper and font-scale gates remain unmeasured.
3. **Battery & Power — BLOCKED (no adb device connected).** Static source shows one 30-minute network-constrained periodic job and no alarm API in this provider, but no `dumpsys alarm`, jobscheduler, batterystats, unplugged 30–60 minute screen-off soak, wake history, or screen-off refresh evidence exists. Battery gate is not passed.
4. **Android 17 Memory & IPC — BLOCKED (no adb device connected).** Static byte math passes the software ceiling: HD+ 720×1600 gives `6×720×1600=6,912,000`, 35%=2,419,200 bytes; wide target 880×560 RGB_565 gives 985,600 bytes. At 1080×2392, device cap is 15,500,160 and 35%=5,425,056; studio clamp remains 2,419,200, and bitmap estimate is 985,600. Runtime computes `screenCap=min(2,419,200, 35%×6×bounds)` and scales to `screenCap/2` pixels (`:310-320`); bitmap uses RGB_565 (`:380-382`), full update and recycle (`:336`, `:343`). Required meminfo, 3 add/resize/remove cycles, logcat warning scan, and leak checks are blocked. Memory gate is not passed.
5. **Functional, Doze & Lifecycle — BLOCKED (no adb device connected).** Static evidence supports cache-only placement/resize and shared cache fallback; Doze, standby, force-stop, reboot, airplane mode, permission revocation, timezone, and multi-instance tests were not run.
6. **Signed APK, Picker Preview & Security — FAIL / runtime portion BLOCKED.** Embedded build verification passed; separate signer command unavailable as noted. Static manifest shows weather receiver exported true (`AndroidManifest.xml:315-327`), consistent with widget delivery but increases reliance on explicit component/action handling. Picker and runtime tap/security checks are blocked. The fallback click defect in BUG-01 also fails the stated retry behavior.
7. **Accessibility & Ergonomics — BLOCKED (no adb device connected).** Root layout fills the widget and metadata minimum is 250×120dp (`widget_weather.xml:2-5`, `widget_weather_info.xml:3-10`), but actual launcher touch geometry and 1.3× legibility cannot be measured. No icon-only control is present in the declared XML; canvas graphic accessibility cannot be verified without runtime inspection.

## Defects

### BUG-WX-MK3-V3-R1-01 | Severity: HIGH | Pillar: 6

- **Summary & affected files:** `src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java:337-343`.
- **Exact reproduction steps:** Trigger a bitmap render or `updateAppWidget` exception so the catch branch installs the text-only fallback. Tap the fallback card.
- **Observed behavior & raw evidence:** The fallback branch creates a fresh `RemoteViews`, hides the image, shows `txt_weather_fallback`, and sets a content description, then calls `updateAppWidget`. Unlike the success branch at lines 328-335, it never calls `setOnClickPendingIntent`; the displayed “TAP TO RETRY” action is inert. This is a source-level finding; runtime reproduction is blocked by absent ADB.
- **Root cause analysis:** The error path drops the PendingIntent binding when replacing the normal RemoteViews.
- **WHAT NEEDS TO BE DONE:** Bind an explicit immutable retry/configuration PendingIntent to `root_weather` on the fallback RemoteViews using the same location availability logic and originating `appWidgetId` as the normal rendering path.
- **WHAT IS EXPECTED:** Force the fallback path and verify a tap opens configuration when no location is configured, or launches exactly one refresh for the originating widget ID when configured; no runtime exception.

## Required follow-up evidence

A device-connected QA run must collect all blocked pillar evidence, including unplugged screen-off batterystats, alarm/jobscheduler dumps, meminfo and three widget lifecycle cycles, screenshots across required launchers/sizes/palettes/wallpapers/font scales, and Doze/standby/offline/permission/multi-instance flows. This report does not pass either hard telemetry gate.

STATUS: COMPLETE
