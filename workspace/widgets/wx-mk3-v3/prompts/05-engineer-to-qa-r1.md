---
handoff_id: "WX-MK3-V3-S5-R1-ENGINEER2QA"
schema_version: "1.0"
from_agent: "cyber-engineer"
to_agent: "cyber-qa"
widget_id: "wx-mk3-v3"
stage: "STAGE_5_FIX_RECHECK_R1"
timestamp_utc: "2026-12-23T14:53:41Z"
---

# HANDOFF PROMPT: Recheck the WX-MK3-V3 fallback root action.

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/wx-mk3-v3/STATE.json
- @workspace/widgets/wx-mk3-v3/04-qa-report-r1.md
- @workspace/widgets/wx-mk3-v3/03-eng-handoff-r1.md
- @src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java
- @res/layout/widget_weather.xml
- @.agents/rules/01-handoff-protocol.md
- @.agents/rules/03-android-widget-engineering.md
- @.agents/rules/04-qa-battery-and-test-gates.md
- @Cyberdeck-2077.apk

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- Recheck only `BUG-WX-MK3-V3-R1-01` from `04-qa-report-r1.md`; do not edit production files or expand into unrelated bugs.
- Source under review is `WeatherWidgetProvider.java:322–354`. Both normal and fallback RemoteViews should call `bindRootAction`.
- Confirm the root action is explicit and immutable. With configured location, it must target `WeatherWidgetProvider`, use `ACTION_REFRESH`, include the originating `appWidgetId`, use unique request code `1000 + appWidgetId`, and dispatch exactly one refresh. Without configured location, it must open `MainActivity` configuration.
- Confirm the fallback remains text-only with zero bitmap and receives its root action before full `updateAppWidget`.
- Runtime-force the fallback and tap it if an attached device/emulator permits. If unavailable, state `BLOCKED (no adb device connected)` for runtime behavior and report static evidence only; do not claim the tap passed.
- Battery and Android 17 memory gates remain unverified due no attached ADB device. Do not mark either PASS based on this focused remediation.
- Write only QA-owned `workspace/widgets/wx-mk3-v3/04-qa-report-r2.md`, QA-owned fields in `STATE.json`, and `workspace/widgets/wx-mk3-v3/prompts/04-qa-to-pm-r2.md`.

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- Engineering reports the fix in `03-eng-handoff-r1.md`; `./build.sh` and configured `apksigner verify --verbose Cyberdeck-2077.apk` passed.
- This is a focused recheck of the inert fallback action only.
- The device environment previously failed to start ADB (`could not install *smartsocket* listener: Operation not permitted`; `/dev/bus/usb` absent). Device battery/memory telemetry is unavailable and must not be invented.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Recheck source action binding and, only if a device is available, force the fallback and verify the configured-location and no-location tap outcomes.
2. Record exact source lines and raw evidence. If runtime triggering is not possible, keep that part BLOCKED and decide the bug verdict from the evidence you actually have under the QA rules.
3. Write `workspace/widgets/wx-mk3-v3/04-qa-report-r2.md`, append `STATUS: COMPLETE`, update only the `qa` section in `STATE.json`, and create `workspace/widgets/wx-mk3-v3/prompts/04-qa-to-pm-r2.md`.
4. Route the QA report and PM prompt strictly to `cyber-pm`, never directly to `cyber-engineer`.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If the fallback cannot be safely forced or the device remains unavailable, do not infer runtime behavior. Record the exact limitation and observed source evidence, leave device checks BLOCKED, and route the result to `cyber-pm`.

STATUS: READY_FOR_DELIVERY
