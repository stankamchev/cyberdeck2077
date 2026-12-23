---
handoff_id: "WX-MK3-V3-S3-R1-ENGINEER2QA"
schema_version: "1.0"
from_agent: "cyber-engineer"
to_agent: "cyber-qa"
widget_id: "wx-mk3-v3"
stage: "STAGE_4_QA"
timestamp_utc: "2026-12-23T14:48:49Z"
---

# HANDOFF PROMPT: Audit the WX-MK3-V3 weather widget implementation.

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/wx-mk3-v3/STATE.json
- @workspace/widgets/wx-mk3-v3/01-design-spec.md
- @workspace/widgets/wx-mk3-v3/02-founder-approval.md
- @workspace/widgets/wx-mk3-v3/03-eng-handoff.md
- @.agents/rules/01-handoff-protocol.md
- @.agents/rules/03-android-widget-engineering.md
- @.agents/rules/04-qa-battery-and-test-gates.md
- @src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java
- @res/xml/widget_weather_info.xml
- @res/layout/widget_weather.xml
- @AndroidManifest.xml
- @Cyberdeck-2077.apk

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- Audit the existing `WeatherWidgetProvider` only; do not add a provider or edit production Java/XML/manifest/build files.
- Preserve the six weather condition cases: clear, cloudy, fog/mist, rain/showers, thunderstorm, and snow/freezing.
- Verify `updatePeriodMillis="0"`, network-constrained 30-minute-or-longer `JobScheduler`, `setRequiresBatteryNotLow(false)`, no fetch on placement/resize/boot, immutable per-instance refresh intents, and no exact/allow-while-idle alarms.
- Verify the shared cache keys and transitions `SYNCING`, `OK`, `ERROR`; last-good values and `wx_sync_epoch_ms` must survive failures. Missing cache must render placeholders, never invented weather.
- Verify sunset `HH:mm` from Open-Meteo response timezone, and optional missing fields render `--`.
- Verify bitmap IPC is one opaque `RGB_565` bitmap, clamped to `min(2,419,200, floor(0.35×6×screenWidth×screenHeight))`; temporary bitmaps recycled; full updates only; text-only fallback on render/IPC error.
- Execute all seven QA pillars in `.agents/rules/04-qa-battery-and-test-gates.md`. Do not fabricate device telemetry. If no adb device/emulator is attached, explicitly mark device-dependent checks BLOCKED and complete static/build/bytecode/math checks.
- Keep interactive target minimum 48×48dp; inspect contrast, clipping, overlap, resize buckets, 1.0× and 1.3× font scales, both palettes, light/dark wallpaper, offline/permission cases, and multiple instances where device access permits.
- Write only QA-owned `workspace/widgets/wx-mk3-v3/04-qa-report-r1.md`, QA-owned fields in `STATE.json`, and `workspace/widgets/wx-mk3-v3/prompts/04-qa-to-pm-r1.md`.

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- Founder approval is logged as `FOUNDER_DECISION: APPROVED`.
- Engineering reports build success and v3 APK signature verification in `03-eng-handoff.md`.
- Engineering bitmap math is documented there; independently verify it and the runtime implementation.
- QA owns the verdict and any defects. Engineering has not performed physical-device, memory-cycle, or battery-soak measurements.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Run the seven-pillar static, build, memory, accessibility, lifecycle, visual, and security audit against this build.
2. Record raw evidence, exact `File.java:Line`/XML references, device availability, battery results, and any blocked pillars. Do not issue PASS without all measurable gates.
3. If any issue fails, itemize every bug with required ID/severity/pillar, reproduction, observed evidence, root cause, **WHAT NEEDS TO BE DONE**, and **WHAT IS EXPECTED** per rule 04. Do not modify engineering files.
4. Write `workspace/widgets/wx-mk3-v3/04-qa-report-r1.md`, append `STATUS: COMPLETE`, update only the `qa` section of `STATE.json`, and write the self-contained PM report prompt to `workspace/widgets/wx-mk3-v3/prompts/04-qa-to-pm-r1.md`.
5. Route the report and prompt strictly to `cyber-pm`, never directly to `cyber-engineer`.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If an acceptance threshold, permission, or source behavior is missing or contradictory, stop the affected check, record the exact artifact and lines in the QA report, and report BLOCKED to `cyber-pm`. Never infer device telemetry or silently weaken a gate.

STATUS: READY_FOR_DELIVERY
