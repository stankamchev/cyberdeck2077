---
trigger: glob
globs: "*.java, *.xml, build.sh"
---

# 03 — Pure Java Android Widget Engineering Charter (Android 12–17 & Battery-First)

## 1. Repository Build & Zero-Dependency Invariant
- **Package:** `io.stambeto.cyberdeck2077` (`minSdkVersion="31"`, `targetSdkVersion="35"`, forward-compatible with Android 17 / API 37).
- **Pure Java, Zero Dependencies, Zero Gradle:** Do NOT add Gradle, Kotlin, AndroidX/Glance, or external JARs unless the Founder explicitly authorizes an architecture migration.
- **Build & Verify Command:** Always compile, sign, and verify using `./build.sh`, which produces and verifies `Cyberdeck-2077.apk` via `aapt2`, `javac -source 8 -target 8`, `d8`, and `apksigner verify --verbose`.
- **Shared Styling & State:** Reuse `CyberStyle.java` (palette tokens, `PALETTE_KIROSHI` / `PALETTE_JOURNAL`, cached `Rajdhani` fonts, shared header metrics `HDR_*`) and `SharedPreferences` (`CyberStyle.PREFS` = `"cyberdeck_prefs"`). Keep per-widget-instance state keyed by `appWidgetId` where multiple instances can coexist.

## 2. Android 17 RemoteViews Bitmap Memory Ceiling (CRITICAL)
Android 17 (API 37) enforces a hard per-`appWidgetId` bitmap memory cap of **`6 * width * height` bytes** (`1.5 * 4 * W * H`) in `system_server`, throwing `IllegalArgumentException: RemoteViews for widget update exceeds maximum bitmap memory usage` (counting both `Bitmap` and bitmap-backed `Icon` objects).
- **Studio Ceiling:** Total bitmap bytes pushed in a single `RemoteViews` update MUST stay **≤ 2.31 MiB** (35% of a 720×1600 Budget HD+ device cap) AND **≤ 35% of the active device's `6 * W * H` cap**.
- **Runtime Clamping:** Resolve exact widget bounds from `AppWidgetManager.getAppWidgetOptions(appWidgetId)` (`OPTION_APPWIDGET_MIN_WIDTH/MAX_HEIGHT`), compute target pixel dimensions capped against device density and `WindowManager.getCurrentWindowMetrics().getBounds()`, and clamp bitmap dimensions so `byteCount <= min(2_422_210, (6L * screenW * screenH) * 35 / 100)`.
- **Pixel-Format Hygiene:**
  - Prefer XML shapes / `VectorDrawable` (≤200×200dp) wherever Canvas is not required.
  - Use `Bitmap.Config.RGB_565` (2 Bpp) for opaque panels/map tiles (e.g., `SECTOR` map background) whenever alpha translucency is not needed.
  - Use `Bitmap.Config.ARGB_8888` (4 Bpp) only when translucent HUD glass or anti-aliased alpha layers are required, and never allocate duplicate full-size bitmaps in the same `RemoteViews`.
  - Always recycle temporary intermediate bitmaps after compositing.
- **Safe IPC Delivery:**
  - NEVER call `AppWidgetManager.partiallyUpdateAppWidget` to swap bitmaps or icons (it leaks old cached bitmaps in `system_server`). Always push a full `updateAppWidget`.
  - Wrap Canvas rendering in a `try/catch (Throwable)` fallback that pushes a **zero-bitmap text-only error layout** (`ERR // SYNC LOST — TAP TO RETRY`) if rendering or IPC fails.

## 3. Battery-Efficiency Laws & Play Vitals Enforcement
Google Play Vitals enforces a hard battery threshold (≥2h average screen-off partial wake locks in >5% of sessions triggers Play Store warnings and discovery penalties). Android 17 Optimized Self-Broadcasts also prevent self-broadcasts from keeping cached processes unfrozen.

| Category | Strictly Approved Pattern | Strictly Forbidden (Automatic QA Rejection) |
| :--- | :--- | :--- |
| **Periodic Data Sync** | `updatePeriodMillis="0"` in widget XML + `JobScheduler` with `setPeriodic(>= 30–60 min)` (15 min OS floor), `setRequiredNetworkType` / `setRequiresBatteryNotLow`, or user tap refresh. | `AlarmManager.setAndAllowWhileIdle` / `setExactAndAllowWhileIdle` for routine widget polling; sub-15-minute background polling. |
| **Live Clocks & Timers** | Native XML `TextClock`, `AnalogClock`, and `Chronometer` (`setChronometerCountDown(true)`) so the launcher ticks with **0 app wakeups**, OR screen-on-only updates that stop completely when screen is off (`ACTION_SCREEN_OFF` / `PowerManager.isInteractive()`). | Screen-off minute alarms, `Handler.postDelayed` loops, or wakeful background services redrawing clocks while the display is off. |
| **`onUpdate()` Lifecycle** | Fast, bounded rendering off the main thread (`goAsync()` + background executor, finishing well under 10s, calling `pendingResult.finish()` in `finally`). | Calling `startForegroundService()` from widget `onReceive`/`onUpdate`; blocking network/disk I/O on the main thread; infinite reschedule loops. |
| **User Taps & Actions** | `PendingIntent.getBroadcast` (with `FLAG_IMMUTABLE` and `FLAG_UPDATE_CURRENT` + unique `requestCode` per `appWidgetId`/action) or `PendingIntent.getActivity` / `Settings.Panel` for OS-restricted toggles. | Mutable `PendingIntent`s without explicit intent targets; missing `FLAG_IMMUTABLE` on API 31+. |
| **Location & Sensors** | Cached last-known coordinates + static `RGB_565` map tile (`GPS PAUSED`), tap-to-refresh, or batched hardware sensors (`maxReportLatencyUs >= 30_000_000`). | Continuous background GPS polling, unbatched `SensorManager` listeners, or `WebView` in background refreshes. |
| **Sizing & Picker Previews** | Declare `targetCellWidth`, `targetCellHeight`, `minWidth`, `minHeight`, `minResizeWidth`, `minResizeHeight`, `maxResizeWidth`, `maxResizeHeight`, `previewLayout` / `previewImage`. Avoid the `70dp` 1-row trap (use `<= 60dp` or `targetCellHeight="1"`). | Hardcoded aspect ratios that stretch circles; outer margins outside widget cell bounds. |

## 4. Engineering Self-Check Before Handoff to QA
Before writing `workspace/widgets/<id>/03-eng-handoff.md`, `cyber-engineer` MUST verify:
1. `02-founder-approval.md` contains `FOUNDER_DECISION: APPROVED`.
2. `./build.sh` exits 0 and `apksigner verify --verbose Cyberdeck-2077.apk` passes.
3. Every Designer behavioral bullet point is mapped 1-to-1 to exact `File.java:Line` in `03-eng-handoff.md`.
4. Exact bitmap byte calculation at 420dpi (`Nothing Phone (3a)`) and 720×1600 HD+ is logged and ≤ 2.31 MiB.
5. Zero forbidden APIs (`setAndAllowWhileIdle` for polling, `startForegroundService` in widget receivers, `partiallyUpdateAppWidget` for bitmaps, background GPS).
