# WX-MK3-V3 Design Specification

## 1. Identity and visual target

- **Widget:** `wx-mk3-v3`; parent archetype **D — Cached Telemetry & Weather Feeds**; resizable variant **F**.
- **Target image:** `/home/stambeto/Downloads/wx_mk3_v3.jpg`, inspected directly. Its hierarchy is `WX // BURGAS` header; left hero temperature, fog, feels-like, and fog emblem; upper-right four-point hourly temperature/precipitation plot; lower-left daily low/high and sunset; lower-right humidity, wind, and visibility panels.
- Preserve the asymmetrical two-column composition, cyan live telemetry, coral hazard accents, very dark high-opacity surface, and three-zone HUD anatomy. At compact sizes retain header, hero temperature/condition, and refresh affordance; suppress lower-priority detail before shrinking touch targets.
- The sample values in the image are illustrative only. Never present them as live values without a successful cache write.

## 2. Layout, tokens, and sizing

### Zones

1. **Header (24dp):** `WX // <CITY>` at left; right side status LED and `LIVE // HH:MM`, `STALE`, `OFFLINE`, or `NO FIX`; six short coral hatch strokes; 1dp divider. Use CyberStyle header alignment metrics (`HDR_PAD_X`, `HDR_BASELINE_Y`, `HDR_DIVIDER_Y`, `HDR_TEXT_SIZE`) scaled uniformly.
2. **Viewport:** 10–12dp inset. Left column is hero temperature/condition and daily range/sunset. Right column is hourly plot above humidity/wind/visibility cards. Use chamfered subpanels and L-bracket reticles; chart uses four time slots, cyan temperature line/points, and segmented precipitation indicators. Avoid texture imagery and decorative full-card bitmap layers.
3. **Footer (16–18dp):** `WX // OPEN-METEO` and cache age or `TAP // SYNC`; trailing coral ticks. Footer tap is included in the root refresh action.

### Sizing buckets (resolved from actual widget options in dp)

Supported bounds follow provider metadata (`minWidth=270dp`, `minHeight=135dp`, min resize 250×120dp, max resize 440×280dp). Render continuously within these bounds, with these layout buckets:

| Bucket | Bounds | Content |
|---|---:|---|
| Compact | 250–299 × 120–149dp | Header, hero temperature/condition, feels-like; hourly reduced to four labeled values with rain ticks; no metric cards; tap root to refresh. |
| Standard | 270–349 × 135–184dp; default target 270×135dp | Full left hero and daily range; four-point hourly plot; humidity and wind; visibility moves to footer metadata if space is tight. |
| Wide | 350–440 × 185–280dp | Full image hierarchy: hero, four-point hourly plot, daily low/high and sunset, humidity, wind, visibility. Extra height increases chart/panel breathing room only. |

Minimum cell target is 4×2 (`targetCellWidth=4`, `targetCellHeight=2`). Do not claim a 2×2 placement: the provider’s 270×135dp minimum is the governing bound. No controls are added by resizing. Keep touch regions ≥48×48dp at all supported sizes. Use explicit clipping/ellipsizing at 1.0× and 1.3× font scales.

### Palette and typography

- Surface: `CyberStyle.BG_MAIN` with effective alpha at least `0xE6` (preferred `0xF2`); inner panels `PANEL` at alpha ≥`0xCC`.
- Live temperature/plot: `CYAN` `#5EF6FF`; hero numbers: `TEXT` `#EBF4FA`; labels: `MUTED` `#A9B4C8`; warning/stale: `AMBER` `#F0B429`; failures: `RED` `#EC6458`; clear/ready: `GREEN` `#1DB866`.
- Readable text minimum luminance token: `#7E92A8`. `OFF_UI` and `CONTROL` are strokes only, never text. Structural frame and active accent use `CyberStyle.frameBorderColor()` and `activeHighlightColor()` to honor both `PALETTE_KIROSHI` and `PALETTE_JOURNAL`.
- Use cached Rajdhani bold/semi-bold/medium and CyberMono where available; no new fonts or dependencies.

## 3. MANDATORY BEHAVIORAL BULLET POINTS FOR ENGINEER

1. **Initial placement and default:** A new instance and every `onUpdate()` render the global cache only; neither may fetch. Show `NO FIX // CONFIGURE` with placeholders when no usable coordinates/cache exist. Never display illustrative values as real weather. Default city is the existing configured city/location; do not hardcode Burgas for all users. Placement, resize, and reboot render cache only.
2. **Primary and secondary taps:** One full-card/root target, minimum 48×48dp, dispatches an explicit immutable broadcast `io.stambeto.cyberdeck2077.REFRESH_WEATHER` with the originating `appWidgetId` extra and a unique request code per widget ID. If location is unconfigured, open `MainActivity` configuration instead. A tap starts an immediate fetch and immediately persists `wx_sync_state="SYNCING"` while preserving all prior weather values. On completion persist `"OK"` or `"ERROR"` per Section 4. There are no separate chart/panel actions. All widget instances render the same global cache because app settings select one shared location. Use only existing global `cyberdeck_prefs` weather/location keys and these sync/cache keys: `wx_temp`, `wx_feels`, `wx_hum`, `wx_wind`, `wx_wind_dir`, `wx_gusts`, `wx_precip_mm`, `wx_vis_km`, `wx_uv`, `wx_code`, `wx_is_day`, `wx_max`, `wx_min`, legacy `wx_sync`, `wx_sync_epoch_ms`, `wx_sync_state`, `wx_sunset`, `wx_has`, `wx_h_labels`, `wx_h_temps`, `wx_h_precip`. Do not create per-instance preference keys. Deleting a widget instance removes no shared weather cache.
3. **Time/countdown:** No live countdown or ticking clock. Display cached `wx_sync` timestamp; compute age at render/update time. Timezone labels follow the provider response and current local display settings. No screen-off alarm or per-minute app wakeup.
4. **Refresh and battery:** Retain automatic refresh intent at 30 minutes or longer using Android built-in, non-waking `JobScheduler` periodic work. Require network (`setRequiredNetworkType` with a connected network); do not require battery not-low (`setRequiresBatteryNotLow(false)`). Set widget `updatePeriodMillis="0"`; do not fetch in `onUpdate()`. Never use exact or allow-while-idle alarms. The widget itself is tap-to-refresh immediately. Placement, resize, and reboot only render cache; no fetch solely for these events. A job and a tap each make at most one bounded request, with no retry loop. Existing source is the Open-Meteo forecast endpoint with coordinate query and current/hourly/daily fields; do not add another service.
5. **Resize:** Compact/standard/wide behavior is as defined in Section 2; re-render from cache on `onAppWidgetOptionsChanged`. No network fetch solely because of resize. Keep the root target ≥48×48dp, avoid outer margins, and hide visibility before removing wind or daily range.
6. **Active/inactive visual state:** During a tap refresh, `wx_sync_state="SYNCING"` displays `SYNC` with amber LED while preserving prior data. State `"OK"` with cached age ≤60 minutes displays `LIVE` with cyan LED. State `"OK"` with age >60 minutes displays `STALE` with amber status and last-known values. State `"ERROR"` displays `OFFLINE` with coral status and preserves last-known values. No toggle exists. Missing valid cache shows placeholders and `OFFLINE // NO CACHE`; never reuse illustrative image values.
7. **Offline/stale:** On network error, non-200 response, malformed payload, or timeout, persist `wx_sync_state="ERROR"`, preserve all previous successful weather values and `wx_sync_epoch_ms`, and display `OFFLINE`. Never overwrite valid cache with partial data. State `"OK"` and age >60 minutes displays `STALE`. If cache is absent, display placeholders and `OFFLINE // NO CACHE`.
8. **Permission denied/OS restriction:** Manual city coordinates need no location permission. Automatic location uses only the app’s existing location flow and cached last-known fix. If permission is denied, location unavailable, or restricted, do not request repeatedly or start background GPS; retain configured manual/cached coordinates where available and show `GPS PAUSED` / `NO FIX` with tap-to-configure. If Android blocks an action, keep the same cached display and provide configuration activity fallback.
9. **Multi-instance/reboot:** Weather location and cache are global because app settings select one shared location. Each instance’s refresh intent carries its widget ID and uses a unique immutable `PendingIntent` request code, while every instance renders the same shared cache. There are no per-instance display settings and no per-instance preference keys. Deleting an instance removes no shared weather cache. On reboot render persisted cache only; the OS-scheduled periodic job may run according to its constraints. Do not fetch directly on boot.

## 4. Data and fallback contract

Existing implementation documents and calls `https://api.open-meteo.com/v1/forecast` for current temperature/apparent temperature/humidity/weather code/wind/precipitation, hourly temperature/precipitation probability/visibility/UV, and daily high/low/sunset. Location resolution uses automatic cached fix or configured latitude/longitude. Preserve this source and existing six weather modes; no new backend, credential, or dependency is authorized. Store legacy formatted `wx_sync` for backward compatibility. Add `wx_sync_epoch_ms` (long UTC epoch milliseconds) as authoritative last-success time and `wx_sync_state` (string, exactly `SYNCING`, `OK`, or `ERROR`). Display status precedence: a user-triggered in-progress request displays `SYNC`; otherwise `ERROR` displays `OFFLINE`; otherwise `OK` plus age ≤60 minutes displays `LIVE`; otherwise `OK` plus age >60 minutes displays `STALE`. A periodic job must set/reset state consistently and preserve last-good cache on failure. `wx_has` determines whether valid weather cache exists; absent cache always displays placeholders and `OFFLINE // NO CACHE`.

Persist daily sunset in `wx_sunset` as provided by Open-Meteo. Keep request parameter `timezone=auto` and render only `HH:mm` from the API-provided sunset in that response timezone. If sunset is absent or invalid, render `--`. When another optional field is absent, show `--` for that field and retain other valid fields. The shared location and weather cache are global across all instances; widget ID is used only to distinguish each immutable refresh intent. Do not create per-instance preference keys.

## 5. Bitmap IPC budget

Use a single size-aware opaque `RGB_565` Canvas bitmap when Canvas rendering is required; do not send a full-screen or duplicate background bitmap. Render at a capped target no larger than 2× resolved dp, then clamp dimensions to the byte ceiling `min(2,419,200, floor(0.35 × 6 × screenWidthPx × screenHeightPx))`. Account at 2 bytes/pixel; recycle temporary bitmaps before `updateAppWidget`. This preserves sharpness while setting a hard cap.

The following conservative bucket estimates use the largest bucket dimensions at 2× dp, with aspect fit inside the stated bounds; each estimate is below the HD+ studio ceiling and assumes an opaque RGB_565 bitmap:

| Bucket maximum | Capped pixel target | Arithmetic | Estimated IPC bytes |
|---|---:|---:|---:|
| Compact 299×149dp | 598×298px | 598×298×2 | 356,408 |
| Standard 349×184dp | 698×368px | 698×368×2 | 513,728 |
| Wide 440×280dp | 880×560px | 880×560×2 | 985,600 |

HD+ check: 720×1600 screen cap = `6×720×1600 = 6,912,000` bytes; 35% = `2,419,200` bytes. Wide estimate is 985,600 bytes, or 14.26% of this cap; it is ≤35% of the active device cap by runtime clamp. At 420dpi, the same hard clamp applies after density conversion, so density cannot increase transmitted bytes above the device-aware ceiling. Prefer drawables/shape resources for static accents and no full-card asset bitmap. Rendering failure/IPC failure falls back to text-only `ERR // SYNC LOST — TAP TO RETRY`.

## 6. Acceptance notes

- Widget metadata uses `updatePeriodMillis="0"`; automatic refresh is a non-waking `JobScheduler` periodic job at ≥30 minutes with network required and battery-not-low requirement disabled. No exact/allow-while-idle alarms and no fetch in `onUpdate()`.
- Keep `FOUNDER_DECISION: APPROVED` in `02-founder-approval.md`; these are engineering clarifications within the approved update scope.
- No production Java, XML, manifest, build script, or production asset changes are part of this design task.

STATUS: COMPLETE
