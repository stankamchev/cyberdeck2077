---
trigger: model_decision
description: Exhaustive 7-pillar Android widget QA matrix, mandatory battery & Android 17 memory rejection gates, ADB verification commands, and itemized remediation report schema. Load when auditing builds or triaging QA reports.
---

# 04 — Android Widget QA Matrix, Battery Audit & Rejection Gates

No widget in **Cyberdeck 2077** (`io.stambeto.cyberdeck2077`) may receive a `PASS` verdict without executing and logging hard measurements for **all 7 QA pillars**, especially **Pillar 3 (Battery & Power)** and **Pillar 4 (Android 17 Memory & IPC)**.

## 1. The Seven Mandatory QA Pillars & Hard Rejection Thresholds

| Pillar | Required Verification | Hard Quantitative Pass / Rejection Gate |
| :--- | :--- | :--- |
| **1. Build, Static & Logic Audit** | Run `./build.sh` and `apksigner verify --verbose Cyberdeck-2077.apk`. Audit `AndroidManifest.xml`, widget XML metadata, `PendingIntent` flags (`FLAG_IMMUTABLE`), `goAsync()` `finish()` paths, and 1-to-1 Designer behavioral bullet coverage. | Clean build & valid APK signature; 0 compiler warnings on modified files; 100% of Designer behavioral bullets implemented with degraded/error states. |
| **2. Visual & Multi-Launcher Fidelity** | Inspect rendered widget via `adb exec-out screencap -p` (multimodal vision) across **Nothing OS (Nothing Phone 3a)** and/or Pixel/emulator launchers across min, default, and max resize bounds, `1.0×` & `1.3×` font scales, `PALETTE_KIROSHI` & `PALETTE_JOURNAL`, and pure dark + pure white wallpapers. | **0 clipping, overlap, or stretched circles**; edge-to-edge cell alignment (0dp outer margin); WCAG 2.1 **≥ 4.5:1** text contrast at ≥90% card opacity over white wallpaper; matches 3-zone HUD anatomy in `docs/project/reference-designs/`. |
| **3. Mandatory Battery & Power Audit** | Inspect `adb shell dumpsys alarm`, `adb shell dumpsys jobscheduler io.stambeto.cyberdeck2077`, `adb shell dumpsys batterystats --charged io.stambeto.cyberdeck2077` after an **unplugged** screen-off soak (30–60 min; USB cable MUST be disconnected during soak or battery simulation noted as BLOCKED if no physical device is attached), plus static code audit for forbidden wakeup APIs. | **0 manual partial wake locks**; **0 `AlarmManager` wakeups/hr** while screen is off; **0 screen-off refreshes** for static/clock archetypes; **≤ 2 background sync jobs/hr** for live-feed archetypes; **0 background GPS/WebView/unbatched sensor activity**; **0 `onUpdate` flicker loops**. Any breach = **CRITICAL FAIL**. |
| **4. Android 17 Memory & IPC Audit** | Calculate exact `Bitmap` byte footprint per `appWidgetId` at 420dpi (1080×2392) and 720×1600 HD+; run `adb shell dumpsys meminfo -d io.stambeto.cyberdeck2077`; test 3× add/resize/remove widget cycles; verify zero-bitmap error fallback path. | Total bitmap IPC bytes **≤ 2.31 MiB** (35% of Budget HD+ `6*W*H` cap) and **≤ 35% of active device `6*W*H` cap**; **0** `IllegalArgumentException` or `Slog.w` bitmap warnings in `logcat`; **0** `partiallyUpdateAppWidget` bitmap calls; **0** leaked receivers/contexts. |
| **5. Functional, Doze & Lifecycle Edge Cases** | Force Doze (`dumpsys deviceidle force-idle`), App Standby (`am set-inactive`), `am force-stop`, reboot (`RECEIVE_BOOT_COMPLETED`), airplane mode/offline, timezone & 12H/24H toggle, runtime permission revocation (`LOCATION`, `USAGE_STATS`, `BLUETOOTH_CONNECT`, `READ_PHONE_STATE`), and 2+ simultaneous instances of the same widget. | **100% graceful recovery** exiting Doze/Standby and after reboot; **0 crashes/ANRs** across all offline/permission-denied flows; every Designer behavioral bullet verified end-to-end; independent `appWidgetId` state preserved. |
| **6. Signed APK, Picker Preview & Security** | Install signed `Cyberdeck-2077.apk`, tap every interactive control, inspect widget picker preview, verify `exported` flags in `AndroidManifest.xml`, and verify no cleartext HTTP or insecure `PendingIntent`s. | **0** runtime exceptions on any tap; picker preview renders cleanly and matches live widget; **0** `SecurityException` or `ForegroundServiceStartNotAllowedException`. |
| **7. Accessibility & Ergonomics** | Check touch target sizes (`>= 48x48dp`), `contentDescription` on icon-only buttons, and legibility at `1.3×` font scale. | Every interactive control **≥ 48×48dp**; every icon-only button has a descriptive `contentDescription`. |

*Note on Device Availability:* If no physical Android device or emulator is attached (`adb devices` is empty), `cyber-qa` MUST execute all static/build/bytecode/memory-math checks, mark device-dependent pillars explicitly as `BLOCKED (no adb device connected)`, and NEVER fabricate device telemetry or issue a `PASS`.

## 2. Standard ADB Verification Command Suite (Run in Herdr `adb_pane`)
```bash
PKG="io.stambeto.cyberdeck2077"

# 1. Build & Verify Signed APK
./build.sh

# 2. Install & Inspect Active Widgets, Jobs, Alarms & Memory
adb install -r Cyberdeck-2077.apk
adb shell dumpsys appwidget | grep -A 25 "$PKG"
adb shell dumpsys jobscheduler "$PKG"
adb shell dumpsys alarm | grep -i "$PKG"
adb shell dumpsys meminfo -d "$PKG"

# 3. Force Doze & App Standby Survival
adb shell dumpsys battery unplug
adb shell dumpsys deviceidle force-idle
# (wait 5 min, check 0 unauthorized wakeups, then recover)
adb shell dumpsys deviceidle unforce
adb shell am set-inactive "$PKG" true
adb shell am set-inactive "$PKG" false
adb shell dumpsys battery reset

# 4. Unplugged Real-Battery Soak (UNPLUG USB during 30-60 min soak!)
adb shell dumpsys batterystats --enable full-wake-history
adb shell dumpsys batterystats --reset
# >>> UNPLUG USB; LOCK SCREEN 30-60 MIN; RECONNECT <<<
adb shell dumpsys batterystats --charged "$PKG" > qa_batterystats.txt
```

## 3. Mandatory Remediation Format (`04-qa-report-rN.md` Section 3)
Whenever `OVERALL VERDICT: FAIL`, every single defect MUST include:
- **Bug ID & Severity:** `BUG-<WIDGET_ID>-R<N>-01 | Severity: CRITICAL|HIGH|MEDIUM|LOW | Pillar: <1-7>`
- **Summary & Affected Files:** Exact `File.java:Line` or `res/.../*.xml`
- **Exact Reproduction Steps**
- **Observed Behavior & Raw Evidence:** Stacktrace, `logcat`/`dumpsys` output, screenshot path, or byte math
- **Root Cause Analysis**
- **WHAT NEEDS TO BE DONE (Actionable Engineering Fix):** Exact concrete code/XML/resource change required
- **WHAT IS EXPECTED (Measurable Pass Criterion):** Exact verifiable outcome or numeric metric that flips this item to `PASS`

**Routing Law:** `cyber-qa` delivers `04-qa-report-rN.md` and `prompts/04-qa-to-pm-rN.md` **strictly to `cyber-pm`** — NEVER directly to `cyber-engineer`.
