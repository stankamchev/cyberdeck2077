# BLOCKED — WX-MK3-V3 Engineering

Engineering stopped before production edits because the authoritative design contract conflicts with the existing provider behavior and does not define the cache/scheduling changes needed to implement its required states safely.

## Exact conflicts and missing decisions

1. **Refresh cadence conflict:** `res/xml/widget_weather_info.xml:11` declares `updatePeriodMillis="1800000"` (30-minute launcher updates). The design requires `updatePeriodMillis=0` when using scheduled refresh and permits optional background refresh only through a non-waking `JobScheduler` at 30 minutes or longer. The existing provider has no `JobScheduler`; `onUpdate()` currently fetches weather (`WeatherWidgetProvider.java:55-56, 84-90`). Please decide whether to remove periodic updates and make refresh tap-only, or authorize adding the specified constrained `JobScheduler` behavior.

2. **Timestamp/state conflict:** The approved behavior requires age-based `LIVE`/`STALE`/`OFFLINE` status computed from a cached `wx_sync` timestamp. Existing code stores a formatted string such as `HH:mm UTC+02` in `wx_sync` (`WeatherWidgetProvider.java:222-241`) and has no persisted request-in-progress/failure state. A timestamp and request status cannot be derived reliably from that value across date/timezone changes or reboot. Please authorize exact additional cache keys and status semantics, or define a compatible encoding/migration for `wx_sync`.

3. **Sunset persistence is unspecified:** The layout requires daily sunset, and the request already asks Open-Meteo for `daily.sunset` (`WeatherWidgetProvider.java:155`), but the response is not read or stored. The authorized key list in behavioral bullet 2 has no sunset key. Please authorize a cache key (for example `wx_sunset`) and define the display timezone/format, or remove sunset from the required image hierarchy.

4. **Per-instance identity conflict:** Behavioral bullet 2 requires refresh broadcasts to contain widget ID and `ACTION_REFRESH`, with UI/action configuration under `wx_mk3_v3_<appWidgetId>_*`. Current refresh intents use a shared request code and contain no widget ID (`WeatherWidgetProvider.java:265-276`), and the renderer has no per-instance state. Please clarify the required per-instance keys/identity behavior when all instances share the same configured weather location and cache.

5. **Status fallback conflict:** The existing fetch catches errors without updating/rendering an `OFFLINE` state (`WeatherWidgetProvider.java:250-254`), while the approved behavior requires preserving last-good data and visibly switching to `OFFLINE`/`STALE`. This depends on the missing status persistence contract in item 2.

## Current worktree note

The checkout contains extensive pre-existing modifications, including `WeatherWidgetProvider.java`. Its existing six condition cases and weather fetch behavior were inspected and preserved. No production files were changed, and no build was run because the missing decisions above affect source and metadata implementation.

STATUS: BLOCKED
