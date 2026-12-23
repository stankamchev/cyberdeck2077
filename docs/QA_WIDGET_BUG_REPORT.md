# Cyberdeck 2077 — Senior QA Widget Audit & Bug Report

- **App / Package:** `io.stambeto.cyberdeck2077` (`v1.19.0`, `versionCode 21`, `minSdk 31`, `targetSdk 35`)
- **Audit Scope:** All **20 Home Screen Widgets**, shared core lifecycle (`CyberdeckApp`, `ClockTickScheduler`, `BootAndRefreshReceiver`, `CyberStyle`, `WidgetRegistry`, `MainActivity`, `WidgetDetailActivity`), `AndroidManifest.xml`, all 26 widget layout XMLs, and all 20 `appwidget-provider` metadata XMLs.
- **Role / Constraint:** QA Testing & Defect Reporting Only — **no source code was modified**.
- **Test Methodology:** Full static code audit, Android 8–15 platform-policy compliance checks (Background Activity Launch / BAL, Implicit Broadcast Ban, Package Visibility `<queries>`, BroadcastReceiver `goAsync()` lifecycle), layout/hitbox coordinate math audit, and automated dynamic logic simulations reproducing edge cases.

---

## Executive Summary

| Severity | Count | Summary |
| :--- | :---: | :--- |
| **P0 — Critical / Blocker** | **6** | User-reported bugs (Search Net, Cyberpsychosis Brave tracking, Audio Link Rail stale 50%) + Android 14/15 BAL blocks breaking Dock Bar, Sector Map navigation, and Blackwall fallbacks/VPN consent. |
| **P1 — High** | **10** | Mid-day reboot wipes Step Counter to 0; Orbital World solar daylight collapses to `0H 01M` on midnight wrap / TZ mismatch + `4×2` detail-mode overlap; QR inverted polarity / 2-module quiet zone / privacy-lock tap bypass / unencrypted Auto Backup of Wi-Fi passwords; Blackwall headless spyware detection blind spot + false `ENGAGED` state without ADB perm; Signal `2×2` mixed MB/s–KB/s unit corruption; missing `goAsync()` across 4 async widget providers. |
| **P2 — Medium** | **11** | Weather ignores `wx_is_day` (draws blazing Sun at night) & forces Snowflake on clear `<= 0°C` days; Signal false `5G` default, stale throughput after 5m idle, broken `"PROBING"` banner, mixed Wi-Fi/Mobile usage cap; Quick Toggles false `"5G NET"` when offline/4G; Analog Watch & Weather truncate `:30`/`:45` UTC offsets; Clock ignores 12h/24h setting & falls back Calendar tap to Clock; QuickDeck missing `onAppWidgetOptionsChanged`, null-check, and broad app fallbacks; QrShard infinite per-minute redraw after auto-hide; `WidgetDetailActivity` 40-app firewall truncation, silent failed audit fixes, and incomplete callsign/city refresh fan-out; Android 8+ blocked manifest broadcasts; `minHeight < minResizeHeight` XML anomalies. |
| **P3 — Low / Polish** | **6** | Telemetry double-renders in `onReceive` & never refreshes on screen-on; Sonic Shard records bogus scan timestamp when no scanner app exists; Holo Chassis right-side callout clipping & per-instance state sharing; QR Config leaves `SHOW` button floating when `OPEN` is selected; Search Bar hitbox/scaleType drift & missing `WidgetRegistry.refreshWidget` case; Sector Map walking mode uses OSRM `driving` profile & misleading `WidgetRegistry` help text. |

**Total Defects Logged:** **33** across **20/20 widgets**.

---

## Part 1 — All 20 Widgets QA Status Matrix

| # | Widget | Provider Class | Status | Bug IDs |
| :-: | :--- | :--- | :---: | :--- |
| 1 | **Netrunner Search Bar** *(User-Reported)* | `SearchBarWidgetProvider` | **FAIL (P0)** | `BUG-01`, `BUG-28`, `BUG-32` |
| 2 | **Cyberpsychosis // Neural Load** *(User-Reported)* | `NeuralLoadWidgetProvider` + `NeuralLoadStats` | **FAIL (P0)** | `BUG-02`, `BUG-26`, `BUG-27` |
| 3 | **Audio Link // Buds HUD** *(User-Reported)* | `AirPodsWidgetProvider` + `AirPodsManager` | **FAIL (P0)** | `BUG-03`, `BUG-16`, `BUG-26` |
| 4 | **5-App Dock Bar** | `DockWidgetProvider` + `DockStore` | **FAIL (P0)** | `BUG-04` |
| 5 | **Sector // Tactical GPS Map** | `SectorMapWidgetProvider` + `SectorGeoClient` | **FAIL (P0)** | `BUG-05`, `BUG-16`, `BUG-26`, `BUG-33` |
| 6 | **Blackwall Security Suite** | `BlackwallWidgetProvider` + `BlackwallManager` | **FAIL (P0)** | `BUG-06`, `BUG-13`, `BUG-14`, `BUG-25`, `BUG-26` |
| 7 | **Step Counter** | `StepsWidgetProvider` | **FAIL (P1)** | `BUG-07`, `BUG-16`, `BUG-26` |
| 8 | **Orbital World Sync** | `OrbitalWorldWidgetProvider` + `OrbitalAstronomy` | **FAIL (P1)** | `BUG-08`, `BUG-09`, `BUG-25`, `BUG-26` |
| 9 | **Data Shard // QR** | `QrShardWidgetProvider` + `QrShardStore` + `QrShardConfigActivity` | **FAIL (P1)** | `BUG-10`, `BUG-11`, `BUG-12`, `BUG-24`, `BUG-27`, `BUG-31` |
| 10 | **Signal // Network Diagnostics** | `SignalWidgetProvider` + `SignalDiagnosticsManager` | **FAIL (P1)** | `BUG-15`, `BUG-16`, `BUG-18` |
| 11 | **Sector Weather** | `WeatherWidgetProvider` | **FAIL (P1)** | `BUG-16`, `BUG-17`, `BUG-20` |
| 12 | **Quick Toggles** | `QuickTogglesWidgetProvider` | **FAIL (P2)** | `BUG-19`, `BUG-26`, `BUG-27` |
| 13 | **Chrono + Calendar** | `ClockCalendarWidgetProvider` | **FAIL (P2)** | `BUG-21`, `BUG-26` |
| 14 | **Analog Watch (T-77)** | `AnalogWatchWidgetProvider` | **FAIL (P2)** | `BUG-20`, `BUG-21`, `BUG-26` |
| 15 | **Quick Deck** | `QuickDeckWidgetProvider` | **FAIL (P2)** | `BUG-22` |
| 16 | **Vitals // Battery & Storage** | `TelemetryWidgetProvider` | **FAIL (P3)** | `BUG-29` |
| 17 | **Sonic // Shard** | `SonicShardWidgetProvider` + `SonicShardLaunchActivity` | **FAIL (P3)** | `BUG-30` |
| 18 | **Holo // Chassis 3D** | `HoloChassisWidgetProvider` | **FAIL (P3)** | `BUG-31` |
| 19 | **Name Banner (ID Banner)** | `NameplateWidgetProvider` | **PASS (with Dashboard bug)** | `BUG-25` |
| 20 | **Neural Link // Select AI** | `NeuralLinkWidgetProvider` + `NeuralLinkLaunchActivity` | **PASS (minor dead code)** | `BUG-23` |

---

## Part 2 — Priority P0 Critical Bugs (Including All 3 User-Reported Issues)

### `BUG-01` [P0 — USER-REPORTED] Search Net Widget: Voice & Scan Broken + Main Tap Must Open Default Browser
- **Affected Widget:** `CYBER // Search Bar` (Netrunner Search Bar)
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/SearchBarWidgetProvider.java` (L64–72, L375–435)
  - `res/layout/widget_search_bar.xml` (L1–43)
  - `AndroidManifest.xml` (L33–45 `<queries>`, L456–469)
- **Observed Behavior:**
  1. Tapping **VOICE** does nothing / fails silently.
  2. Tapping **SCAN** (Lens icon) does nothing / fails silently.
  3. Tapping the main **SEARCH NET** bar tries to launch Google Search (`com.google.android.googlequicksearchbox`) instead of opening the user's **default browser** (and also gets blocked by Android 14/15 BAL).
- **Root Cause:**
  1. **Android 14/15 Background Activity Launch (BAL) Block:** `updateAll()` (L64–72) binds all 3 hitboxes (`search_bar_query_tap`, `search_bar_voice_tap`, `search_bar_lens_tap`) to `PendingIntent.getBroadcast(...)`. Inside `onReceive()`, `launchSearch()`, `launchVoice()`, and `launchLens()` call `ctx.startActivity(i)` (L430) from a `BroadcastReceiver`. On Android 14/15 (`targetSdk 35`), Android blocks `startActivity()` from background BroadcastReceivers (unlike `NeuralLinkLaunchActivity` and `SonicShardLaunchActivity`, which correctly use translucent `PendingIntent.getActivity` trampolines).
  2. **Broken Main Search Target (Requirement Mismatch):** `launchSearch()` (L375–392) prioritizes `GLOBAL_SEARCH` / `com.google.android.googlequicksearchbox` instead of resolving and opening the user's **default web browser** (`Intent.CATEGORY_APP_BROWSER` / default `ACTION_VIEW` `https://` handler).
  3. **Broken Voice & Scan Intent Resolution + Missing `<queries>`:**
     - `AndroidManifest.xml` `<queries>` does not declare intents for `ACTION_VOICE_SEARCH_HANDS_FREE`, `RecognizerIntent.ACTION_WEB_SEARCH`, `ACTION_VOICE_COMMAND`, `com.google.ar.lens`, `googleapp://lens`, `ACTION_VIEW` (`https`), or `MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA`.
     - `launchLens()` (L408–424) tries `com.google.android.apps.search.lens.LensActivity` (unexported / throws `SecurityException` on modern Google App builds) and `com.google.android.gms.actions.SEARCH_ACTION` (not a visual scanner!).
     - `launchVoice()` (L394–406) tries `ACTION_VOICE_SEARCH_HANDS_FREE` and `RecognizerIntent.ACTION_WEB_SEARCH` without a foreground Activity context and without checking `resolveActivity()`, while `launchFirstWorking()` blindly swallows exceptions or stops after a BAL-dropped `startActivity()` call.
- **Expected Behavior / Acceptance Criteria:**
  - Replace all 3 `PendingIntent.getBroadcast()` bindings with `PendingIntent.getActivity()` targeting a dedicated translucent BAL-safe `SearchBarLaunchActivity` (matching `NeuralLinkLaunchActivity` / `SonicShardLaunchActivity`) OR direct activity `PendingIntent`s.
  - **Main Search Net tap:** Open the user's **default browser** (resolve default `https://` browser package via `PackageManager.resolveActivity` with `MATCH_DEFAULT_ONLY` -> launch its main activity or `CATEGORY_APP_BROWSER`, falling back to `Intent(ACTION_VIEW, Uri.parse("https://www.google.com"))`).
  - **Voice tap:** From the foreground trampoline Activity, resolve and launch a working voice assistant / voice search intent (`android.speech.action.WEB_SEARCH`, `ACTION_VOICE_COMMAND`, `VOICE_ASSIST`, Google Assistant/Voice activity, or `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` with result forwarding to default browser search URL if needed), showing a clear Toast if no voice recognizer is installed.
  - **Scan tap:** From the foreground trampoline Activity, launch Google Lens reliably (`com.google.ar.lens` -> `googleapp://lens` -> `android-app://com.google.android.googlequicksearchbox/...` / Lens launcher intent -> system QR/Camera fallback `MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA`), verifying `resolveActivity()` BEFORE calling `startActivity()` and adding the required `<queries>` declarations in `AndroidManifest.xml`.

---

### `BUG-02` [P0 — USER-REPORTED] Cyberpsychosis // Neural Load: 3 Hours in Brave Browser Missing from Screen Time
- **Affected Widget:** `CYBER // Neural Load` (Cyberpsychosis Screen Time)
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/NeuralLoadStats.java` (L162, L185–235)
  - `src/io/stambeto/cyberdeck2077/NeuralLoadWidgetProvider.java` (L68–104)
- **Observed Behavior:** User spent **3 hours in Brave Browser** (`com.brave.browser`), and Brave does not appear on Neural Load / screen time total is severely undercounted or missing Brave entirely.
- **Root Cause (4 Compounding Defects in `NeuralLoadStats.sumForegroundEvents()`):**
  1. **Sessions >= 2 Hours Are Dropped to ZERO Instead of Capped (L229–234):**
     ```java
     // Comment says: "(capped to 2h to avoid stale screen-off gaps)"
     if (activeKey != null && activeSince >= 0L && endMs > activeSince) {
         long tail = endMs - activeSince;
         if (tail < 2L * 3600L * 1000L) {   // <-- BUG: >= 2h is DROPPED (0ms), not capped!
             addClippedDuration(totals, activeKey, activeSince, endMs, startMs, endMs);
         }
     }
     ```
     **Verified via simulation (`Case A1`):** A 3-hour continuous Brave session (`tail = 180m >= 120m`) produces **0.0 minutes**!
  2. **Single `activeKey` State Machine Destroyed by Android 10+ Multi-Resume / Translucent Overlays (L186–200):**
     When ANY non-launchable system overlay/dialog appears over Brave (e.g., password autofill prompt, biometric dialog, permission dialog, Picture-in-Picture controller, share sheet, Nothing OS popup/Quick Settings overlay), `ACTIVITY_RESUMED` fires for that non-tracked package and L196 sets `activeKey = null; activeSince = -1L;`. Under Android 10+ multi-resume, Brave was never paused (or stays resumed underneath), so when the overlay closes, Brave does **not** emit a new `ACTIVITY_RESUMED`. Every remaining minute of the 3-hour Brave session is **completely discarded**! (**Verified via `Case A2`: 3h Brave + 2s autofill popup -> 1.0 min recorded.**)
  3. **`SCREEN_NON_INTERACTIVE` Without Re-Emit of `ACTIVITY_RESUMED` (L201–206):**
     If the screen briefly dims/sleeps (`SCREEN_NON_INTERACTIVE`) and wakes (`SCREEN_INTERACTIVE`) while Brave remains the top foreground activity (before lock timeout or with Smart Lock), L204 wipes `activeKey = null` and never restores the last foreground app on `SCREEN_INTERACTIVE` / `KEYGUARD_HIDDEN`. (**Verified via `Case A4`: 3h Brave with 1m screen dim/wake -> 5.0 min recorded.**)
  4. **2-Hour Pre-Midnight Lookback Too Short (L162):**
     `queryStart = startMs - 2h` misses any session opened before 22:00 yesterday that continued past midnight. (**Verified via `Case A3`: 60m after midnight -> 0.0 min recorded.**)
- **Expected Behavior / Acceptance Criteria:**
  - Never drop open foreground sessions `>= 2h`: check `PowerManager.isInteractive()` (or recent `SCREEN_INTERACTIVE` vs `SCREEN_NON_INTERACTIVE` event state) — if screen is interactive, credit the full open tail (up to `endMs`); if non-interactive, close at the screen-off event.
  - Track foreground activities as a **map/stack of active `(pkg, cls)` sessions** (or track `lastInteractiveApp` across non-launchable translucent overlays / `SCREEN_INTERACTIVE`) so a transient system overlay (`com.google.android.gms`, `permissioncontroller`, autofill, etc.) cannot wipe out an active browser/app session.
  - Cross-validate / reconcile `queryEvents` with `UsageStatsManager.queryUsageStats(INTERVAL_DAILY, ...)` (or `queryAndAggregateUsageStats`) as a floor/sanity check when event streams have gaps or truncated lookbacks, and extend lookback before midnight (or seed from `queryUsageStats` / earlier events).
  - Verify with a test covering: 3h continuous Brave session, Brave + autofill/dialog overlay, Brave + screen brief off/on, and midnight-crossing session.

---

### `BUG-03` [P0 — USER-REPORTED] Audio Link // Rail (Buds HUD): Stale 50% Battery Hours After Disconnect
- **Affected Widget:** `CYBER // Buds HUD` (Audio Link // Universal Buds — 2×2 Mini, 4×1 Strip, 4×2 Rings)
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/AirPodsManager.java` (L231–348)
  - `src/io/stambeto/cyberdeck2077/AirPodsWidgetProvider.java` (L52–123, L305)
  - `src/io/stambeto/cyberdeck2077/CyberdeckApp.java` (L117–128, L136–142)
  - `AndroidManifest.xml` (L414–431)
- **Observed Behavior:** User disconnected Skullcandy Rail earbuds several hours ago, yet the widget still displays `50%` battery and has not refreshed/updated.
- **Root Cause (5 Compounding Defects):**
  1. **Android 8+ Implicit Broadcast Ban in `AndroidManifest.xml` (L425–430):**
     `ACTION_ACL_CONNECTED`, `ACTION_ACL_DISCONNECTED`, `ACTION_BATTERY_LEVEL_CHANGED`, and `BluetoothAdapter.ACTION_STATE_CHANGED` are **blocked for manifest-declared receivers** on Android 8+. Once Android caches/kills `CyberdeckApp`'s process, its dynamic receiver is gone and disconnect broadcasts are never delivered.
  2. **Disconnect Handling Preserves Stale 50% Battery for 15 Minutes & Never Clears Persisted Prefs (`AirPodsManager.java` L338–345):**
     Even when `A2DP.ACTION_CONNECTION_STATE_CHANGED` or `ACL_DISCONNECTED` *does* fire while the process is alive:
     - `AirPodsWidgetProvider.onReceive()` ignores `BluetoothProfile.EXTRA_STATE` (`STATE_DISCONNECTED`) and calls `updateAll()` immediately (0ms delay), while `AudioManager.getDevices()` / `getProfileConnectionState()` often still report connected during BT teardown (~200–1500ms).
     - Even if `st.connected` is `false`, `AirPodsManager.readState()` (L339) only clears battery **in memory** if `ageMs > 900_000L` (15 minutes). Right after disconnect (`ageMs < 15m`), it **keeps rendering `50%`** and never wipes `main_pct` / `left_pct` / `right_pct` / `case_pct` in `SharedPreferences`.
  3. **No Periodic Refresh After the 15-Minute Expiry (`CyberdeckApp.java` L117–128, `ClockTickScheduler.java`):**
     `ACTION_TIME_TICK` refreshes 8 widgets (`Clock`, `Analog`, `QrShard`, `NeuralLoad`, `Blackwall`, `Signal`, `HoloChassis`, `OrbitalWorld`), but **completely omits `AirPodsWidgetProvider`**. And `updatePeriodMillis="1800000"` is deferred/throttled under Doze / App Standby, leaving the widget frozen on the `50%` bitmap indefinitely.
  4. **False "Connected" State When Any Other Bluetooth Device (e.g., Smartwatch) Is Paired (`AirPodsManager.java` L257–289):**
     If a smartwatch or other HFP/BLE device is connected (`hfpConn == true`), L261 forces `st.connected = true`. When `activeAudioName` doesn't match a bonded audio device, L274 falls back to `lastAddr` (Skullcandy Rail!). Because `st.connected` is `true`, the `!st.connected` staleness branch at L338 is **completely skipped**, showing **Rail as CONNECTED at 50% forever**!
  5. **BAL Bug on Unpermitted Scan Tap (`AirPodsWidgetProvider.java` L66):**
     Tapping the scan zone without Bluetooth permissions calls `ctx.startActivity(WidgetDetailActivity)` directly from `BroadcastReceiver.onReceive()`, which is blocked by Android 14/15 BAL.
- **Expected Behavior / Acceptance Criteria:**
  - On `BluetoothDevice.ACTION_ACL_DISCONNECTED`, `BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED` (`EXTRA_STATE == STATE_DISCONNECTED`), or `BluetoothAdapter.ACTION_STATE_CHANGED` (`STATE_OFF`), **immediately clear persisted battery values** (`main_pct`, `left_pct`, `right_pct`, `case_pct`) when the disconnecting device matches `addr` (or no audio output device remains), AND schedule a `1500ms` delayed re-check (with `goAsync()`) so teardown lag never leaves stale `CONNECTED` state.
  - When `!st.connected`, **never display stale battery `%`** — immediately show `--%` and `STANDBY` / `OFFLINE` (and pass `lit = false` to `drawMk2Gauge` at `AirPodsWidgetProvider.java` L305).
  - Never attribute `hfpConn` / `a2dpConn` from an unrelated Bluetooth device (e.g., smartwatch) to `lastAddr` — verify the specific bonded device is actually connected (via `AudioDeviceInfo` address/name match or `BluetoothProfile` connected devices / `isConnected()`).
  - Add a periodic/screen-wake refresh path (e.g., `ClockTickScheduler` or `CyberdeckApp` throttled refresh + `AudioDeviceCallback` on `AudioManager` while process is alive) and fix L66 BAL by using `PendingIntent.getActivity` when `!st.btPermissionGranted`.

---

### `BUG-04` [P0] Dock Bar (`CYBER // Dock Bar`): Tapping Any of the 5 App Slots Blocked by Android 14/15 BAL
- **Affected Widget:** `CYBER // Dock Bar` (4×1)
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/DockWidgetProvider.java` (L50–61, L73–83, L303–337)
  - `src/io/stambeto/cyberdeck2077/DockStore.java` (L95–135)
- **Observed Behavior:**
  1. On Android 14/15 (`targetSdk 35`), tapping any of the 5 Dock Bar app slots updates the active crimson/cyan border highlight, then **silently fails to open the app** because `ctx.startActivity()` is invoked inside `BroadcastReceiver.onReceive()` via `PendingIntent.getBroadcast()`.
  2. Secondary issues in `DockStore.java` & `DockWidgetProvider.java`:
     - `BUILTIN_CAMERA` (L125): if `STILL_IMAGE_CAMERA` fails `resolveActivity()`, it falls through to `getLaunchIntentForPackage("__BUILTIN_CAMERA__")` -> opens `DockConfigActivity` instead of Camera.
     - `drawAppIconTinted()` (L325): calling `raw.extractAlpha()` on full-bleed opaque non-adaptive icons renders a **solid cyan square** instead of an icon (unlike `NeuralLinkWidgetProvider` L614 which checks opaque coverage `< 0.72f`).
- **Expected Behavior / Acceptance Criteria:**
  - Route Dock slot taps through a BAL-safe translucent `DockLaunchActivity` via `PendingIntent.getActivity(...)` (same pattern as `NeuralLinkLaunchActivity`), updating `activeSlot`, refreshing the widget, and launching the resolved `Intent` from foreground Activity context.
  - Add opaque-coverage guard in `drawAppIconTinted()` so custom full-bleed app icons render cleanly instead of solid cyan blocks.

---

### `BUG-05` [P0] Sector Map (`CYBER // Sector Map`): Tapping Map or "OPEN MAPS / NAVIGATE" Blocked by Android 14/15 BAL
- **Affected Widget:** `CYBER // Sector Map` (2×2 → 4×2)
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/SectorMapWidgetProvider.java` (L74–76, L86–129, L308–317)
- **Observed Behavior:** Tapping the map viewport (`sector_map_tap`) or the bottom-right `OPEN MAPS` / `NAVIGATE` button (`sector_nav_tap`) fires `PendingIntent.getBroadcast()` -> `onReceive()` -> `launchGoogleMaps(ctx)` -> `ctx.startActivity(...)`. On Android 14/15 (`targetSdk 35`), BAL blocks this activity launch, so tapping **OPEN MAPS** / **NAVIGATE** does nothing.
- **Expected Behavior / Acceptance Criteria:**
  - Bind `sector_map_tap` and `sector_nav_tap` to `PendingIntent.getActivity(...)` (either directly to the computed Google Maps / `SectorConfigActivity` `Intent`, or via a lightweight translucent `SectorNavLaunchActivity` so the active waypoint & arrival state are evaluated fresh on tap).

---

### `BUG-06` [P0] Blackwall Security Suite: Widget Tile Fallbacks & First-Time Firewall VPN Consent Blocked by Android 14/15 BAL
- **Affected Widget:** `CYBER // Blackwall` (4×2 to 4×4)
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/BlackwallWidgetProvider.java` (L56–78, L140–155)
  - `src/io/stambeto/cyberdeck2077/BlackwallManager.java` (L414, L446, L450, L592, L600–611, L766–776)
- **Observed Behavior:** All 5 interactive Blackwall buttons (`ENGAGE`, `STEALTH`, `DNS ICE`, `VAULT`, `FIREWALL`) use `PendingIntent.getBroadcast()`. Inside `onReceive()`:
  - Without ADB `WRITE_SECURE_SETTINGS`, tapping **STEALTH** or **DNS ICE** calls `openSettingsFallback()` -> `ctx.startActivity()` from BroadcastReceiver -> **blocked by BAL** (tap does nothing).
  - Tapping **FIREWALL** (or **ENGAGE** with Firewall enabled) before VPN consent has been granted calls `ctx.startActivity(BlackwallVpnActivity)` from BroadcastReceiver -> **blocked by BAL** (VPN consent dialog never opens).
  - Tapping **FIREWALL** when an external VPN is active calls `openSettingsFallback("android.net.vpn.SETTINGS")` -> **blocked by BAL**.
- **Expected Behavior / Acceptance Criteria:**
  - When `VpnService.prepare(ctx) != null` or `!canWriteSecureSettings(ctx)` (or external VPN active), bind the affected widget tiles directly to `PendingIntent.getActivity(...)` (e.g., `BlackwallVpnActivity` or a translucent `BlackwallBridgeActivity` / Settings `Intent`) so every tap works reliably on Android 14/15 without BAL drops.

---

## Part 3 — Priority P1 High Bugs

### `BUG-07` [P1] Step Counter (`StepsWidgetProvider`): Mid-Day Phone Reboot Permanently Wipes Daily Steps to 0
- **Affected Widget:** `CYBER // Step Counter`
- **File & Lines:** `src/io/stambeto/cyberdeck2077/StepsWidgetProvider.java` (L127–148)
- **Root Cause:**
  `Sensor.TYPE_STEP_COUNTER` resets to `0` on every device reboot. In `dailySteps(ctx, total)`:
  ```java
  if (newDay || total < last) {
      baseline = total;
      prevDaily = 0L;
  }
  long steps = Math.max(0L, total - baseline);
  ```
  When the user walks 5,000 steps and reboots mid-day (`!newDay && total < last`), `baseline` is overwritten with `total` and `prevDaily` is zeroed. **Verified via simulation (`Test C`): 5,000 steps -> reboot (`total=12`) -> displays `0` steps** (all 5,000 pre-reboot steps are lost!).
  Additionally, if the user walks before the first refresh of a new day, `baseline = total` swallows those morning steps into the baseline.
- **Expected Behavior:** Persist a `dayOffset` (accumulated pre-reboot steps for the same calendar day): on `!newDay && total < last`, set `dayOffset += Math.max(0L, last - baseline)`, reset `baseline = 0L` (since the hardware counter started at 0 at boot), and compute `steps = dayOffset + Math.max(0L, total - baseline)`.

---

### `BUG-08` [P1] Orbital World Sync (`OrbitalAstronomy`): Daylight Duration Collapses to `0H 01M` & `isDaytime=false` When Sunset Wraps Past Midnight or Custom City Differs from Phone Timezone
- **Affected Widget:** `CYBER // Orbital World`
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/OrbitalAstronomy.java` (L143–153)
  - `src/io/stambeto/cyberdeck2077/OrbitalWorldWidgetProvider.java` (L232–255)
- **Root Cause:**
  1. In `OrbitalAstronomy.computeSolar()`:
     ```java
     int sr = clampDayMin((int) Math.round(snoonMin - 4.0 * haDeg));
     int ss = clampDayMin((int) Math.round(snoonMin + 4.0 * haDeg));
     int span = Math.max(1, ss - sr);
     ```
     Whenever sunset wraps past midnight (`ss < sr`) — e.g. high-latitude summer cities (Reykjavik, Tromsø, etc.) OR whenever the user sets a custom city in Cyberdeck whose longitude doesn't match the phone's `TimeZone.getDefault()` (e.g. Tokyo or New York on a UTC+2 phone) — `ss - sr` is negative, `span` clamps to **`1` minute (`0H 01M`)**, `isDaytime` evaluates to **`false`**, and `daylightProgress` explodes to bogus values like `+666.0` or `-565.0`!
     **Verified via simulation (`Test B`):** Reykjavik summer solstice -> `sr=02:54, ss=00:04, span=0h 01m, isDay=False, prog=666.0`; Tokyo on Sofia phone -> `span=0h 01m, prog=-565.0`.
  2. `OrbitalWorldWidgetProvider.java` L245 also hardcodes Burgas, Bulgaria (`42.5048, 27.4626`) as default coordinates if no GPS/custom city is set.
- **Expected Behavior:** Compute `daylightMinutes` directly from `Math.round(8.0 * haDeg)` (which never breaks across midnight!), handle `ss < sr` wrap-around properly for `isDaytime` and `daylightProgress`, and clamp `daylightProgress` cleanly when rendering the arc.

---

### `BUG-09` [P1] Orbital World Sync: Solar/Moon Detail Mode Overlaps & Collides When Resized to `4×2` + Heavy Main-Thread Per-Pixel 3D Rendering Every Minute
- **Affected Widget:** `CYBER // Orbital World`
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/OrbitalWorldWidgetProvider.java` (L51–78, L698–706, L1063–1095)
  - `src/io/stambeto/cyberdeck2077/CyberdeckApp.java` (L127)
- **Root Cause:**
  1. **Layout Overlap in `4×2` (`detailMode == true`):** At `4×2` (`H = 580`), `solarH` is ~`170px`. While `!detailMode` adapts via `boolean tightCard = h < 210f`, `detailMode` (L1066–1089) uses hardcoded pixel offsets (`y0 + 68`, `y0 + 132`, divider at `y1 - 74 = y0 + 96`), causing the Moon divider and Moon telemetry to draw **directly on top of `SOLAR NOON` and `DAYLIGHT`**.
  2. **Main-Thread Frame Stall / Memory Pressure:** Every 60 seconds (`ACTION_TIME_TICK` & `ACTION_MINUTE_TICK`), `updateAll()` runs synchronously on the Main Thread and executes `renderTexturedSphere(440)` (~193,600 per-pixel `asin`/`atan2`/`sqrt` + 2× bilinear samples) plus allocates up to a `1040×1120` (~4.66 MB) ARGB_8888 bitmap, while permanently pinning two decoded PNG `int[]` arrays in static memory.
- **Expected Behavior:** Scale `detailMode` coordinates proportionally to `h` (using `tightCard` layout for `h < 210f`), and cache the rendered Earth sphere bitmap (refreshing the sphere only when `viewIdx`, `camLat/Lon`, or solar terminator changes by `>= 5–10 minutes` rather than re-raytracing 200k pixels every 60 seconds on the UI thread).

---

### `BUG-10` [P1] Data Shard // QR: Widget QR Uses Inverted Polarity (Cyan-on-Black) & 2-Module Quiet Zone, Failing Many Camera Scanners
- **Affected Widget:** `CYBER // Data Shard QR`
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/QrShardWidgetProvider.java` (L225, L471–496)
  - `src/io/stambeto/cyberdeck2077/QrShardScanActivity.java` (L88–95)
- **Root Cause:**
  1. On the home screen widget (L225), the revealed QR code is drawn with bright cyan modules (`#5EF6FF`) on dark obsidian (`#050912`) — **inverted polarity**. iOS Camera and many Android OEM QR scanners reject inverted QR codes.
  2. Both the widget and fullscreen `QrShardScanActivity` use `int quiet = 2;` (L473) instead of the ISO/IEC 18004 required **4-module quiet zone** (`quiet = 4`).
- **Expected Behavior:** Use positive polarity (dark modules `#04070E` on crisp light card `#E8F8FF` or `#F2F7FC`) and `quiet = 4` modules for reliable instant scanning on both the widget and fullscreen scanner.

---

### `BUG-11` [P1] Data Shard // QR: Privacy Shield Bypass — Tapping Masked "LOCKED / TAP TO SHOW" QR Opens Fullscreen Unmasked QR Directly
- **Affected Widget:** `CYBER // Data Shard QR`
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/QrShardWidgetProvider.java` (L117, L570–577)
  - `res/layout/widget_qrshard.xml` (L34–40)
- **Root Cause:** When a shard has Privacy Auto-Hide enabled and is currently **masked/locked**, the QR box displays `LOCKED / TAP TO SHOW`, yet L117 binds `qr_code_tap` to `scanPi` (`QrShardScanActivity`) regardless of whether `revealed` is `true` or `false`. Tapping the masked box immediately launches full-brightness unmasked QR instead of toggling the in-widget privacy reveal timer (or only allowing fullscreen scan once revealed).
- **Expected Behavior:** When `active.autoHideMin > 0 && !QrShardStore.isRevealed(ctx, active)`, bind `qr_code_tap` to `togglePi` (reveals in-place with the auto-hide countdown); once revealed (or if `autoHideMin == 0`), bind `qr_code_tap` to `scanPi` (fullscreen scan).

---

### `BUG-12` [P1 — SECURITY] Data Shard // QR: Plaintext Wi-Fi/Hotspot Passwords Included in Android Cloud Auto Backup
- **Affected Widget:** `CYBER // Data Shard QR`
- **Files & Lines:**
  - `AndroidManifest.xml` (L55: `android:allowBackup="true"`)
  - `src/io/stambeto/cyberdeck2077/QrShardStore.java` (L11, L79)
  - `src/io/stambeto/cyberdeck2077/QrShardConfigActivity.java` (L183)
- **Root Cause:** `AndroidManifest.xml` sets `android:allowBackup="true"` with no `android:dataExtractionRules` or `android:fullBackupContent` rule excluding `cyberdeck_qr_shards.xml`. Plaintext Wi-Fi and Hotspot passwords stored in `QrShardStore` are backed up unencrypted to Google Drive / ADB backup, contradicting the UI promise `"stored locally on phone only"`.
- **Expected Behavior:** Add `res/xml/data_extraction_rules.xml` and `res/xml/backup_rules.xml` excluding `cyberdeck_qr_shards.xml` from both cloud backup and device transfer (or set `android:allowBackup="false"`).

---

### `BUG-13` [P1] Blackwall Security Suite: Accessibility Spyware Watchdog Blind to Headless (No-Launcher) Spyware Apps
- **Affected Widget:** `CYBER // Blackwall` (6-Point Security Audit)
- **File & Lines:** `src/io/stambeto/cyberdeck2077/BlackwallManager.java` (L632–658)
- **Root Cause:** `scanThirdPartyAccessibility()` iterates enabled Accessibility services and calls `pm.getApplicationInfo(pkg, 0)` inside a `try/catch (Exception ignored)`. Under Android 11+ (`targetSdk 35`) package visibility rules, `<queries>` only matches packages with `MAIN`/`LAUNCHER` activities. Headless Accessibility spyware APKs (which intentionally omit a launcher icon!) throw `NameNotFoundException` on `pm.getApplicationInfo(pkg, 0)`, get caught and **silently skipped** (`count` remains `0`, falsely reporting `"Zero third-party Accessibility services detected"`!).
- **Expected Behavior:** Read `ApplicationInfo ai = info.getResolveInfo().serviceInfo.applicationInfo;` directly from `AccessibilityServiceInfo` (which Android already provides without needing package query visibility!), and if `ai` is ever null, conservatively count the service as third-party using `pkg` as the name rather than skipping it.

---

### `BUG-14` [P1] Blackwall Security Suite: `ENGAGE` Falsely Marks Widget `ENGAGED` (`SYS.ONLINE`) Even When 0/4 Shields Enabled (No ADB Permission) + `VAULT` Silent No-Op
- **Affected Widget:** `CYBER // Blackwall`
- **File & Lines:** `src/io/stambeto/cyberdeck2077/BlackwallManager.java` (L330–375, L456–487)
- **Root Cause:**
  1. Without `WRITE_SECURE_SETTINGS`, `engage()` calls `setStealthEnabled` (fails), `setPrivateDnsShield` (fails), `setVaultHardened` (fails), and `startLocalFirewall` (blocked by BAL if VPN not consented) — yet L369 unconditionally writes `engaged = true`, turning the widget cyan and displaying **`BLACKWALL // ENGAGED` / `SYS.ONLINE // ICE: ACTIVE`** while **0 of 4 shields are active**.
  2. Tapping **VAULT LOCK** without `WRITE_SECURE_SETTINGS` or `WRITE_SETTINGS` silently fails to hide lockscreen notifications or set 30s timeout with zero fallback or user notice.
  3. In `setStealthEnabled(ctx, false)` (L432), toggling Stealth OFF unconditionally turns GPS ON (`setLocationEnabled(ctx, true)`) even if GPS was originally OFF before Stealth was toggled on (only Wi-Fi/BLE scan was leaking).
- **Expected Behavior:** Verify at least one real defense engaged (or redirect to Blackwall Audit/Setup when `WRITE_SECURE_SETTINGS` is missing and Firewall cannot start), restore `tile_prev_loc` when toggling Stealth OFF, and show/open Settings fallback when Vault hardening lacks write permission.

---

### `BUG-15` [P1] Signal (`2×2` Tile): Mixed `MB/s` and `KB/s` Values Share a Single Unit Label (Corrupts Readings by 1000×)
- **Affected Widget:** `CYBER // Signal` (`2×2` Tile layout)
- **File & Lines:** `src/io/stambeto/cyberdeck2077/SignalWidgetProvider.java` (L482–490)
- **Root Cause:**
  ```java
  String ratePair = SignalDiagnosticsManager.formatRateValue(s.downKbps) + " / "
          + SignalDiagnosticsManager.formatRateValue(s.upKbps);
  c.drawText(ratePair, ...);
  c.drawText(SignalDiagnosticsManager.formatRateUnit(Math.max(s.downKbps, s.upKbps)), ...);
  ```
  **Verified via simulation (`Test D`):** When `down = 2048 KB/s (2.0 MB/s)` and `up = 500 KB/s`, the tile renders **`2.0 / 500 MB/s`**, misrepresenting 500 KB/s as **500 MB/s**!
- **Expected Behavior:** Format each rate with its own unit (`2.0M / 500K`) or convert both values to the same shared unit when `max >= 1024`.

---

### `BUG-16` [P1] Async Widget Providers Spawn Background Threads / Sensors / BLE Scans Without `goAsync()`
- **Affected Widgets:** `WeatherWidgetProvider`, `StepsWidgetProvider`, `SignalWidgetProvider`, `AirPodsWidgetProvider`, and `SectorMapWidgetProvider.onUpdate()`
- **Files & Lines:**
  - `WeatherWidgetProvider.java` (L75) — Open-Meteo HTTPS + Nominatim reverse-geocode thread
  - `StepsWidgetProvider.java` (L78–111) — 3-second `SensorManager` listener
  - `SignalWidgetProvider.java` (L46, L63) — 3× 1.8s TCP ping probes (up to 5.8s)
  - `AirPodsWidgetProvider.java` (L39, L69, L118) — 3.5s BLE GATT / 2.8s BLE scan / RFCOMM thread
  - `SectorMapWidgetProvider.java` (L50, L56) — `onUpdate()` and `onAppWidgetOptionsChanged()` pass `pending = null` instead of `goAsync()`
- **Root Cause:** Returning immediately from `BroadcastReceiver.onReceive()` lets Android freeze/kill the process before network/BLE/sensor callbacks finish, causing dropped updates, blank telemetry, and stale widgets.
- **Expected Behavior:** Acquire `PendingResult pr = goAsync()` in `onReceive()` (and handle `APPWIDGET_UPDATE` safely with `goAsync()` + guaranteed `try/finally { pr.finish(); }` bounded under Android's 9s broadcast window).

---

## Part 4 — Priority P2 Medium Bugs

### `BUG-17` [P2] Weather Widget: Ignores `wx_is_day` (Draws Blazing Sun at Night) & Overrides Clear Sky at `<= 0°C` with Snowflake
- **Affected Widget:** `CYBER // Sector Weather`
- **File & Lines:** `src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java` (L205, L262–268, L317–340, L632–646)
- **Root Cause:**
  1. L205 persists `.putBoolean("wx_is_day", isDay)` from Open-Meteo, but `render()` **never reads `wx_is_day`**. At 02:00 AM on a clear night, the widget displays `"LIVE FEED // SUN"` and draws a glowing Sun emblem instead of a Night/Moon emblem.
  2. L263: `if ((code >= 71 && code <= 77) || code == 85 || code == 86 || temp <= 0) return CASE_SNOW;` forces `CASE_SNOW` (and draws a snowflake!) on dry, sunny winter days at `0°C` or `-2°C`, and also overrides Rain/Fog/Overcast at `<= 0°C`.
- **Expected Behavior:** Read `wx_is_day` and draw a holographic crescent moon + stars (`LIVE FEED // CLEAR NIGHT`) when `!isDay && wxCase == CASE_CLEAR`. Keep precipitation/sky `code` distinct from freezing alerts (show freezing badge/footer when `temp <= 0` without replacing a Clear Sun/Moon emblem with a snowflake).

---

### `BUG-18` [P2] Signal Widget: False `5G` Default, Stale Throughput After 5m Idle, Broken `"PROBING"` Status, Inconsistent Daily Bar Scale & Ambiguous Wi-Fi/Mobile Cap
- **Affected Widget:** `CYBER // Signal`
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/SignalDiagnosticsManager.java` (L103–129, L213–215, L318–329)
  - `src/io/stambeto/cyberdeck2077/SignalWidgetProvider.java` (L45–47, L111–116, L242, L398, L499)
- **Root Cause:**
  1. **False `5G` Default (L213):** `readCellularRadio()` initializes `s.netHero = "5G"`. If `SignalStrength` has neither NR nor LTE (e.g. 2G/EDGE/unknown or `READ_PHONE_STATE` denied), it falsely displays `5G`.
  2. **Stale Throughput After >5m Idle (L103, L124):** When `dtMs > 300_000L`, `last_down_kbps`/`last_up_kbps` are NOT reset to `0`, so stale speeds from hours ago keep rendering.
  3. **`"PROBING // 8.8.8.8"` Never Appears (SignalWidgetProvider L45–46):** `updateAll()` runs *before* `runPingDiagnose()` sets `pinging = true`, so the probing state is never drawn on tap. Also runs 3×1.8s TCP connects even when `s.online == false`.
  4. **Inconsistent Daily Data Bar Scale:** `renderMain` uses a `2 GB` full-bar scale (L242) while `renderStrip` (L398) and `renderTile` (L499) use a `5 GB` scale.
  5. **Ambiguous Data Source (L325):** When on Wi-Fi with `mobToday == 0`, it silently swaps in `wifiMonth` and compares it against the user's **Mobile Plan `MONTHLY LIMIT`** without relabeling it as Wi-Fi.
  6. **Strip Layout Header Tap:** `widget_signal_strip.xml` omits `sig_zone_net`, so tapping the strip cannot open the Internet panel.
- **Expected Behavior:** Default `netHero` to `"CELL"` until proven `5G`/`4G`/`3G`; reset stale throughput to `0` when `dtMs > 300_000L`; set `pinging = true` before first redraw (and skip ping when offline); unify daily bar scale; label Wi-Fi vs Mobile data clearly.

---

### `BUG-19` [P2] Quick Toggles: Hardcoded `"5G NET"` When Offline/4G & BAL Fallback Risk
- **Affected Widget:** `CYBER // Quick Toggles`
- **File & Lines:** `src/io/stambeto/cyberdeck2077/QuickTogglesWidgetProvider.java` (L134, L169, L213–215, L325–327)
- **Root Cause:**
  1. `isCellularConnected()` falls back to `Settings.Global.getInt("mobile_data") == 1` even when `ConnectivityManager` reports zero cellular networks (no SIM / no reception), showing `5G NET` / `5G // ACTIVE` while completely offline.
  2. Hardcodes `"5G NET"` / `"MOBILE // 5G"` even on 4G LTE / 3G connections.
  3. If `WRITE_SECURE_SETTINGS` or DND policy is revoked after widget binding, `toggleOrOpenLocation()` / `toggleFocusDnd()` falls back to `launchBridge()` -> `ctx.startActivity()` from BroadcastReceiver (blocked by BAL).
- **Expected Behavior:** Rely strictly on active/available `TRANSPORT_CELLULAR` capability (not the raw `mobile_data` setting toggle), reflect actual radio label or neutral `"MOBILE"` / `"CELL"`, and avoid `startActivity` from BroadcastReceiver.

---

### `BUG-20` [P2] Analog Watch & Weather Truncate Non-Whole-Hour UTC Offsets (`:30` / `:45` Timezones)
- **Affected Widgets:** `CYBER // Analog Watch`, `CYBER // Sector Weather`
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/AnalogWatchWidgetProvider.java` (L284–285)
  - `src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java` (L273–277)
- **Root Cause:** Both compute `Math.abs(offMin / 60)` and discard `offMin % 60`, displaying `UTC+05` instead of `UTC+05:30` (India), `UTC+09:30` (Adelaide), `UTC+05:45` (Nepal), etc. (`ClockCalendarWidgetProvider.formatUtcOffset()` handles this properly and should be shared in `CyberStyle`.)

---

### `BUG-21` [P2] Chrono + Calendar Ignores System 12h/24h Format & Falls Back Calendar Tap to Clock App; Analog Watch Missing DeskClock Fallback
- **Affected Widgets:** `CYBER // Chrono + Cal`, `CYBER // Analog Watch`
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/ClockCalendarWidgetProvider.java` (L78–96, L162–197)
  - `src/io/stambeto/cyberdeck2077/AnalogWatchWidgetProvider.java` (L62–69)
- **Root Cause:**
  1. `ClockCalendarWidgetProvider` hardcodes `SimpleDateFormat("HH:mm")` and `"24H"` badge instead of checking `DateFormat.is24HourFormat(ctx)` (unlike `AnalogWatchWidgetProvider`).
  2. `ClockCalendarWidgetProvider` (L90–94) only checks `com.google.android.calendar` for `calIntent` and otherwise falls back to **`clockIntent` (Alarms!)** instead of `Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)`.
  3. `AnalogWatchWidgetProvider` (L62–69) relies only on `AlarmClock.ACTION_SHOW_ALARMS` with `resolveActivity()` and lacks `ClockCalendarWidgetProvider`'s `com.google.android.deskclock` / `CATEGORY_APP_CLOCK` fallback.

---

### `BUG-22` [P2] Quick Deck: Missing Null/Empty Guards, No Resize Handling (`onAppWidgetOptionsChanged`), Legacy Red Borders, and Narrow App Package Lists
- **Affected Widget:** `CYBER // Quick Deck`
- **File & Lines:** `src/io/stambeto/cyberdeck2077/QuickDeckWidgetProvider.java` (L31–36, L39–67, L69–123)
- **Root Cause:**
  1. `onReceive()` L32 calls `intent.getAction()` without checking `intent != null` (potential NPE).
  2. `updateAll()` L54 has no `if (ids == null || ids.length == 0) return;` guard, rendering a wasted `1000×190` bitmap on every `BootAndRefreshReceiver.refreshAllWidgets()` even when no Quick Deck widget is placed.
  3. Does not override `onAppWidgetOptionsChanged()` or resolve widget `dp` (fixed `1000×190` stretches/letterboxes) and hardcodes `CyberStyle.RED` borders on slots 02 & 04 instead of respecting the calm Kiroshi/Journal palette hierarchy.
  4. `slotIntent()` checks only 2–3 hardcoded package names per slot (e.g., Mail misses ProtonMail/Thunderbird/Samsung Mail; Media misses Spotify/Apple Music; AI misses Perplexity/Grok/Muse) instead of falling back to `CATEGORY_APP_EMAIL`, `CATEGORY_APP_MAPS`, `CATEGORY_APP_MUSIC`, etc.

---

### `BUG-23` [P2] Neural Link: Residual Dead Broadcast `startActivity` Path & Large 4×4 Bitmap Allocation
- **Affected Widget:** `CYBER // Neural Link`
- **File & Lines:** `src/io/stambeto/cyberdeck2077/NeuralLinkWidgetProvider.java` (L80–103, L154)
- **Root Cause:** `onReceive()` still contains legacy `ACTION_LAUNCH` -> `launchAiApp()` calling `startActivity()` from BroadcastReceiver (unused now that `updateAll` uses `NeuralLinkLaunchActivity`, but exported receiver still accepts `NL_LAUNCH` in `AndroidManifest.xml`). Also at `4×4`, `1000×1260` ARGB_8888 allocates **5.04 MB** per render.

---

### `BUG-24` [P2] Data Shard // QR: Infinite Per-Minute Redraw Loop After Auto-Hide Expires
- **Affected Widget:** `CYBER // Data Shard QR`
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/CyberdeckApp.java` (L292–300)
  - `src/io/stambeto/cyberdeck2077/QrShardWidgetProvider.java` (L61–70, L163–168)
- **Root Cause:** Once a QR shard is revealed, `revealedUntil` is set to `now + N min`. If the inexact `AlarmManager.setAndAllowWhileIdle` auto-hide alarm is missed/deferred, `QrShardStore.isRevealed()` returns `false` once expired, **but `revealedUntilMs(ctx)` stays `> 0L` forever**. `CyberdeckApp.refreshQrShardIfCounting()` checks `if (QrShardStore.revealedUntilMs(this) > 0L)` and re-renders a `1000×470` bitmap **every single minute indefinitely**.
- **Expected Behavior:** In `refreshQrShardIfCounting()` (and `QrShardWidgetProvider.render()`), if `revealedUntil > 0L && System.currentTimeMillis() >= revealedUntil`, call `QrShardStore.hideNow(ctx)` and do one final redraw to re-mask the widget.

---

### `BUG-25` [P2] Admin Dashboard (`WidgetDetailActivity` & `MainActivity`): Silent Audit Fix Lies, 40-App Firewall Truncation, Incomplete Callsign/City Fan-Out
- **Affected Widgets:** Nameplate, Search Bar, Orbital World, Blackwall, Weather, Clock, Signal
- **Files & Lines:**
  - `src/io/stambeto/cyberdeck2077/WidgetDetailActivity.java` (L209, L292–297, L557–579, L612)
  - `src/io/stambeto/cyberdeck2077/MainActivity.java` (L19 comment says "18 widgets")
- **Root Cause:**
  1. **Callsign update (L209):** Only refreshes `nameplate`, NOT `SearchBarWidgetProvider` (which also displays `CyberStyle.callsign(ctx)`).
  2. **City update (L292):** Refreshes Weather, Clock, Signal — NOT `SearchBarWidgetProvider` (`SECTOR: <CITY>`) and NOT `OrbitalWorldWidgetProvider` (`LOC // <CITY>` + solar lat/lon!).
  3. **Audit fixes ignore failures (L557–579):** Without `WRITE_SECURE_SETTINGS` / `WRITE_SETTINGS`, `applyAuditFix()` ignores boolean `false` returns and displays cyan success messages (`"GPS, Wi-Fi scan, and BLE beacon scanning cut off!"`) even though nothing changed.
  4. **Firewall Whitelist truncated at 40 apps (L612):** `if (++shown >= 40) break;` prevents users with >40 installed apps from whitelisting apps further down the alphabet.

---

### `BUG-26` [P2] Manifest Declares Android 8+ Blocked Implicit Broadcasts Across 8 Widget Providers
- **Affected Widgets:** `AirPodsWidgetProvider`, `ClockCalendarWidgetProvider`, `AnalogWatchWidgetProvider`, `OrbitalWorldWidgetProvider`, `StepsWidgetProvider`, `SectorMapWidgetProvider`, `QuickTogglesWidgetProvider`, `NeuralLoadWidgetProvider`, `BlackwallWidgetProvider`
- **File:** `AndroidManifest.xml`
- **Root Cause:** Manifest `<receiver>` filters declare non-exempt implicit broadcasts (`DATE_CHANGED`, `LOCATION.MODE_CHANGED`, `WIFI_STATE_CHANGED`, `INTERRUPTION_FILTER_CHANGED`, `ACL_CONNECTED`, `ACL_DISCONNECTED`, `BATTERY_LEVEL_CHANGED`, `BluetoothAdapter.ACTION_STATE_CHANGED`) which Android 8+ never delivers to manifest receivers once the app process is cached/killed. Relying on `CyberdeckApp`'s dynamic receiver only works while the process stays alive.
- **Expected Behavior:** Document/clean dead manifest filters, ensure `ClockTickScheduler` (or periodic `WorkManager`/alarm + `APPWIDGET_UPDATE`) refreshes time/date/state-sensitive widgets (especially `AirPodsWidgetProvider`, `StepsWidgetProvider`, `NeuralLoadWidgetProvider`, `TelemetryWidgetProvider`) when the process wakes, and validate live state on every widget update.

---

### `BUG-27` [P2] Widget Metadata XML Anomalies: `minHeight < minResizeHeight` on 3 Widgets
- **Affected Widgets:** `NeuralLoad`, `QrShard`, `QuickToggles`
- **Files & Lines:**
  - `res/xml/widget_neuralload_info.xml` (L4 vs L8: `minHeight="130dp"` < `minResizeHeight="135dp"`)
  - `res/xml/widget_qrshard_info.xml` (L4 vs L8: `minHeight="130dp"` < `minResizeHeight="135dp"`)
  - `res/xml/widget_quicktoggles_info.xml` (L4 vs L8: `minHeight="120dp"` < `minResizeHeight="135dp"`)
- **Root Cause:** `minHeight` is smaller than `minResizeHeight`, which causes inconsistent initial cell sizing vs resize snapping on strict Android launchers.
- **Expected Behavior:** Ensure `minResizeHeight <= minHeight` (e.g., `minResizeHeight="110dp"` or `"120dp"`).

---

## Part 5 — Priority P3 Low / Polish Bugs

### `BUG-28` [P3] Search Bar: Hitbox Misalignment (`fitCenter` Letterboxing + Weight Drift) & Missing `WidgetRegistry.refreshWidget` Case
- **Files & Lines:** `res/layout/widget_search_bar.xml` (L12, L20–41), `SearchBarWidgetProvider.java` (L175–186), `WidgetRegistry.java` (L264–284)
- **Details:**
  1. Visual `VOICE` button occupies ~`69.2%–78.6%` of width (`720..818 / 1040`), while `search_bar_voice_tap` spans `66.0%–78.5%`, and `img_search_bar` uses `scaleType="fitCenter"`, causing hitbox drift when launcher aspect ratio differs from `1040×H`.
  2. `WidgetRegistry.refreshWidget()` lacks `case "searchbar":`, so tapping "Refresh This Widget Now" in Search Bar settings triggers `BootAndRefreshReceiver.refreshAllWidgets()` (refreshing all 20 widgets + network calls).

### `BUG-29` [P3] Vitals HUD (`TelemetryWidgetProvider`): Double-Render on Every Broadcast & No Screen-On Refresh
- **Files & Lines:** `TelemetryWidgetProvider.java` (L38–42), `CyberdeckApp.java`
- **Details:** `onReceive()` calls `super.onReceive()` (which calls `onUpdate()` -> `updateAll()`) and then unconditionally calls `updateAll()` a second time (even on `APPWIDGET_DELETED`). Also not refreshed in `CyberdeckApp` on `ACTION_SCREEN_ON` / `USER_PRESENT`, so battery % / RAM / temp sit stale between 30-min updates unless tapped or plugged in.

### `BUG-30` [P3] Sonic Shard (`SonicShardLaunchActivity`): Increments Scan Count & Timestamp Even When No Song-ID App Exists
- **File & Lines:** `SonicShardLaunchActivity.java` (L33–36), `SonicShardWidgetProvider.java` (L121–145)
- **Details:** `recordScanNow(app)` runs before `launchAudioScan()` checks if Shazam or Google Song Search is installed. If neither exists and it falls through to Play Store / Toast, `LAST SCAN` still shows a bogus scan entry. Return `boolean` from `launchAudioScan()` and only record when a recognizer actually launched.

### `BUG-31` [P3] Holo Chassis 3D (`HoloChassisWidgetProvider`): Right-Column Callout Text Can Overflow + Global Angle State Shared Across Instances
- **File & Lines:** `HoloChassisWidgetProvider.java` (L106–111, L848–882)
- **Details:** `BATTERY CORE` scales down its font size (`bScale`) to stay clear of the 3D hologram, but `NEURAL RAM`, `5G UPLINK`, and `STORAGE` do not — long values can collide with the phone wireframe or clip off the right edge. Also `angle_idx` is stored globally rather than per `appWidgetId` (same global state sharing exists in `ClockCalendarWidgetProvider` `cal_month_offset` and `OrbitalWorldWidgetProvider` `view_idx`/`solar_detail_mode`).

### `BUG-32` [P3] QR Config Activity (`QrShardConfigActivity`): Orphan `"SHOW"` Password Button Visible When `"OPEN (NO PASS)"` Selected
- **File & Lines:** `QrShardConfigActivity.java` (L346)
- **Details:** `passInput.setVisibility(isWpa ? View.VISIBLE : View.GONE);` hides the password `EditText` when OPEN security is chosen, leaving `eyeBtn` (`SHOW`) floating alone in `passRow`. Hide `passRow` as a whole instead.

### `BUG-33` [P3] Sector Map: Walking Mode Uses OSRM `/driving/` Profile & `WidgetRegistry` Tap Instructions Are Wrong
- **Files & Lines:** `SectorGeoClient.java` (L292), `WidgetRegistry.java` (L213)
- **Details:**
  1. `SectorGeoClient.fetchRoute()` always queries `https://router.project-osrm.org/route/v1/driving/...` even when `MODE_WALK` is selected (routing pedestrians along car-only/one-way roads). Use `foot` profile when `MODE_WALK` is active (with driving/haversine fallback).
  2. `WidgetRegistry.java` L213 tells users `"Tap the top bar to switch between your saved places"`, whereas the top bar (`sector_header_tap`) actually opens `SectorConfigActivity`, and the bottom-left ETA (`sector_eta_tap`) cycles saved places.

---

## Part 6 — Ready-to-Use Prompt for the Widget Builder

Copy and hand the prompt below directly to the Widget Builder agent/developer:

```text
You are the Senior Android Widget Builder for Cyberdeck 2077 (`io.stambeto.cyberdeck2077`, pure Java, zero third-party dependencies, minSdk 31 / targetSdk 35, built via `./build.sh`).

Read the full QA Bug Report at `docs/QA_WIDGET_BUG_REPORT.md` and fix EVERY logged defect cleanly in strict priority order (P0 -> P1 -> P2 -> P3), preserving the existing zero-dependency pure-Java architecture and anti-fatigue Kiroshi/Journal design system.

### Mandatory P0 Fixes (Must Be 100% Verified First)
1. **BUG-01 (Search Net — `SearchBarWidgetProvider` + `AndroidManifest.xml` + `widget_search_bar.xml`):**
   - Replace `PendingIntent.getBroadcast()` with `PendingIntent.getActivity()` via a new translucent BAL-safe `SearchBarLaunchActivity` (same pattern as `NeuralLinkLaunchActivity` / `SonicShardLaunchActivity`) so Android 14/15 BAL never blocks taps.
   - **Main Search Net tap:** Open the user's **default web browser** (resolve default `https://` browser package via `PackageManager.resolveActivity(..., MATCH_DEFAULT_ONLY)` -> launch its launcher intent or `CATEGORY_APP_BROWSER`, falling back to `Intent(ACTION_VIEW, Uri.parse("https://www.google.com"))`). Update `WidgetRegistry` & `strings.xml` description accordingly.
   - **VOICE tap:** Fix voice search launch from the foreground trampoline Activity (properly declare needed `<queries>` in `AndroidManifest.xml`, check `resolveActivity()` before calling `startActivity()`, try `RecognizerIntent.ACTION_WEB_SEARCH` -> `ACTION_VOICE_SEARCH_HANDS_FREE` -> `ACTION_VOICE_COMMAND` -> `VOICE_ASSIST` -> `ACTION_RECOGNIZE_SPEECH`, and toast cleanly if unavailable).
   - **SCAN tap:** Fix visual scanner / Lens launch from the foreground trampoline Activity (`com.google.ar.lens` -> `googleapp://lens` -> Lens intent -> Camera fallback `MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA`, dropping the broken unexported `LensActivity` & non-scanner `gms.actions.SEARCH_ACTION`, and adding proper `<queries>`).
   - Align `widget_search_bar.xml` hitboxes cleanly with rendered button bounds and add `case "searchbar":` in `WidgetRegistry.refreshWidget()`.

2. **BUG-02 (Cyberpsychosis // Neural Load — `NeuralLoadStats.java`):**
   - Fix the 3-hour Brave Browser missing bug:
     a) Never drop open sessions `>= 2h` (`if (tail < 2h)` currently discards the entire session to 0ms!). Check interactive state (`PowerManager.isInteractive()` + `SCREEN_INTERACTIVE`/`SCREEN_NON_INTERACTIVE` events) and credit the full active foreground duration up to `endMs`.
     b) Handle Android 10+ multi-resume & translucent non-launchable system overlays (autofill, biometric/permission dialogs, PiP, share sheet) so a non-tracked overlay emitting `ACTIVITY_RESUMED` never wipes out the underlying browser/app session (`activeKey = null`).
     c) Restore tracking cleanly after brief `SCREEN_NON_INTERACTIVE` -> `SCREEN_INTERACTIVE` cycles when no new `ACTIVITY_RESUMED` is emitted.
     d) Extend pre-midnight lookback and reconcile against `UsageStatsManager.queryUsageStats(INTERVAL_DAILY, ...)` as a floor/fallback so long sessions (like 3h in Brave) are never lost.

3. **BUG-03 (Audio Link // Rail / Buds HUD — `AirPodsManager.java`, `AirPodsWidgetProvider.java`, `CyberdeckApp.java`):**
   - Fix stale `50%` battery remaining hours after disconnecting earbuds:
     a) On `ACL_DISCONNECTED`, `A2DP.ACTION_CONNECTION_STATE_CHANGED` (`EXTRA_STATE == STATE_DISCONNECTED`), or `BluetoothAdapter.ACTION_STATE_CHANGED` (`STATE_OFF`), immediately clear cached battery percentages (`main_pct`, `left_pct`, `right_pct`, `case_pct`) in `SharedPreferences` for the disconnected device and schedule a `1500ms` post-teardown re-check (using `goAsync()`).
     b) When `!st.connected`, immediately display `--%` and `STANDBY` (never hold stale battery for 15 minutes; set `lit = false` on the battery gauge in `renderRings4x2`).
     c) Fix false `CONNECTED` attribution when another BT device (like a smartwatch on HFP) is connected: verify the specific matched audio device is actually connected before setting `st.connected = true` for `lastAddr`.
     d) Ensure periodic/screen-wake refresh covers `AirPodsWidgetProvider` (e.g., throttled refresh on `ACTION_TIME_TICK` / `ClockTickScheduler` + `AudioManager.registerAudioDeviceCallback` in `CyberdeckApp`) so disconnects never freeze stale bitmaps even if the process was killed.
     e) Fix `AirPodsWidgetProvider` L66 BAL by binding `ap_zone_scan` to `PendingIntent.getActivity(WidgetDetailActivity)` whenever `!st.btPermissionGranted`.

4. **BUG-04, BUG-05, BUG-06 (Remaining Android 14/15 BAL Fixes):**
   - **Dock Bar (`DockWidgetProvider`):** Migrate slot launches to a translucent BAL-safe `DockLaunchActivity` via `PendingIntent.getActivity()`; fix `BUILTIN_CAMERA` fallback and opaque custom icon solid-square tinting.
   - **Sector Map (`SectorMapWidgetProvider`):** Migrate `sector_map_tap` and `sector_nav_tap` to `PendingIntent.getActivity()` (direct or via translucent `SectorNavLaunchActivity`).
   - **Blackwall (`BlackwallWidgetProvider` & `BlackwallManager`):** When `WRITE_SECURE_SETTINGS` is missing or `VpnService.prepare(ctx) != null` or external VPN is active, bind the relevant tiles to `PendingIntent.getActivity()` (`BlackwallVpnActivity` / translucent bridge) so Settings fallbacks and VPN consent open reliably on Android 14/15.

### Mandatory P1, P2, and P3 Fixes
Implement all remaining defects from `docs/QA_WIDGET_BUG_REPORT.md`:
- **BUG-07:** Preserve mid-day pre-reboot steps in `StepsWidgetProvider.dailySteps()` using a per-day `rebootOffset`.
- **BUG-08 & BUG-09:** Fix `OrbitalAstronomy.computeSolar()` midnight wrap-around (`8 * haDeg` daylight duration + wrap-aware `isDaytime`/`daylightProgress`); fix `4×2` Solar/Moon detail-mode overlap; cache the rendered Earth sphere bitmap so `ACTION_TIME_TICK` doesn't raytrace 200k pixels on the Main Thread every minute.
- **BUG-10, BUG-11, BUG-12, BUG-24, BUG-32:** Use dark-on-light QR modules + 4-module quiet zone; fix locked QR tap to reveal in-place with timer instead of bypassing privacy mask; exclude `cyberdeck_qr_shards.xml` from Android backup via `data_extraction_rules.xml` & `backup_rules.xml`; clear `revealedUntil` once expired so `CyberdeckApp` stops redrawing QR every minute; hide the entire `passRow` (including `SHOW` button) when `OPEN` security is selected.
- **BUG-13 & BUG-14:** Fix Blackwall Accessibility spyware watchdog to read `info.getResolveInfo().serviceInfo.applicationInfo` directly (no `pm.getApplicationInfo` visibility drop); prevent `engage()` from marking `ENGAGED` when 0 shields succeeded; restore `tile_prev_loc` when toggling Stealth OFF.
- **BUG-15 & BUG-18:** Fix Signal `2×2` mixed MB/s–KB/s unit corruption; stop defaulting cellular `netHero` to `"5G"`; reset stale throughput after 5m idle; render `"PROBING"` before starting ping (and skip when offline); unify daily bar scale & clarify Wi-Fi vs Mobile data.
- **BUG-16:** Add `goAsync()` with `try/finally { pending.finish(); }` to async `AppWidgetProvider` paths (`Weather`, `Steps`, `Signal`, `AirPods`, `SectorMap.onUpdate`).
- **BUG-17:** Read `wx_is_day` in `WeatherWidgetProvider.render()` for Clear Night moon emblem, and stop overriding dry clear `<= 0°C` weather with a snowflake.
- **BUG-19 to BUG-33:** Fix Quick Toggles offline `mobile_data` false positive & hardcoded `"5G NET"`; share non-hour UTC offset formatting (`UTC+05:30`); respect 12h/24h in Chrono + Calendar & use `CATEGORY_APP_CALENDAR` fallback; add `onAppWidgetOptionsChanged`, null/empty checks, palette support, and category fallbacks to Quick Deck; clean dead `NL_LAUNCH` receiver code; fix `WidgetDetailActivity` callsign/city fan-out, audit-fix failure checks, and 40-app firewall limit; fix `minHeight < minResizeHeight` in the 3 widget info XMLs; fix Telemetry double-render & screen-on refresh; fix Sonic Shard bogus scan recording; fix Holo Chassis right-side callout text scaling; fix Sector Map OSRM walking profile & `WidgetRegistry` help text.

### Verification Requirements Before Reporting Done
1. Run `./build.sh` and confirm a clean, signed `Cyberdeck-2077.apk` builds with zero errors.
2. Verify every P0 and P1 bug with targeted unit/logic checks (including 3h Brave session + overlay + screen dim/wake, Rail disconnect + watch HFP coexistence, mid-day step reboot, midnight-wrapping solar calculation, and Signal mixed-unit formatting).
3. Summarize each fixed Bug ID (`BUG-01`..`BUG-33`) with exact files changed so QA can run regression sign-off.
```
