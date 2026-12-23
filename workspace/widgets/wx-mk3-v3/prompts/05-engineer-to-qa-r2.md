---
handoff_id: "WX-MK3-V3-S5-R2-ENGINEER2QA"
schema_version: "1.0"
from_agent: "cyber-engineer"
to_agent: "cyber-qa"
widget_id: "wx-mk3-v3"
stage: "STAGE_5_FIX_RECHECK_R2"
timestamp_utc: "2026-12-23T15:26:50Z"
---

# HANDOFF PROMPT: Audit the restarted WX-MK3-V3 visual renderer.

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/wx-mk3-v3/STATE.json
- @workspace/widgets/wx-mk3-v3/01-design-spec.md
- @workspace/widgets/wx-mk3-v3/02-founder-approval.md
- @workspace/widgets/wx-mk3-v3/03-eng-handoff-r2.md
- @workspace/widgets/wx-mk3-v3/04-qa-report-r2.md
- @src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java
- @res/layout/widget_weather.xml
- @res/xml/widget_weather_info.xml
- @AndroidManifest.xml
- @Cyberdeck-2077.apk
- @.agents/rules/01-handoff-protocol.md
- @.agents/rules/02-cyberpunk-design-system.md
- @.agents/rules/03-android-widget-engineering.md
- @.agents/rules/04-qa-battery-and-test-gates.md

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- This is QA round 3, the last allowed round. Audit the visual restart and all seven QA pillars. Do not edit production source, resources, manifest, or build files.
- Focus visual source review on `WeatherWidgetProvider.java:298–610` and `widget_weather.xml:2–10`. Verify per-instance `resolveWidgetDp`, output width/height aspect, `fitXY`, and the documented bucket branch behavior: compact 250–299×120–149dp (priority in overlap), standard 270–349×135–184dp, wide 350–440×185–280dp.
- Independently verify the 2×-dp RGB_565 math and runtime screen clamp. Studio ceiling is 2,419,200 bytes; active-device ceiling is 35% of `6×screenWidthPx×screenHeightPx`. Engineering reports compact 356,408 bytes, standard 513,728 bytes, wide 985,600 bytes.
- Verify CyberStyle shell/header/palette/typefaces/contrast, three-zone anatomy, reference hierarchy, six weather cases and distinct emblem paths, sync/cache behavior, immutable tap actions, and the R1 fallback click fix.
- Build/signature evidence is in `03-eng-handoff-r2.md`; independently rerun if permitted. Compiler warning evidence must remain accurately reported.
- Device QA is unavailable in the current environment. Do not claim launcher screenshots, rendered clipping, touch-size measurements, battery soak, `dumpsys` telemetry, Android 17 runtime IPC results, or runtime interaction PASS without device evidence. Mark dependent checks `BLOCKED (no adb device connected)`.
- Write only QA-owned `workspace/widgets/wx-mk3-v3/04-qa-report-r3.md`, QA-owned fields in `STATE.json`, and `workspace/widgets/wx-mk3-v3/prompts/04-qa-to-pm-r3.md`.

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- The prior visual renderer was rejected by the Founder; engineering replaced it with a dp-based CyberStyle renderer.
- Engineering reports source-based matrix and successful build/signature evidence in `03-eng-handoff-r2.md`; runtime/device claims are explicitly absent.
- Six weather conditions and the R1 fallback click fix remain required.
- QA round 3 is the final allowed round. The existing no-device limitation remains authoritative unless device availability changes.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Audit implementation against the approved design, CyberStyle references, all three size buckets, six modes, data/actions, and fallback click binding.
2. Execute static/build/memory arithmetic checks and all device-dependent checks that the environment supports. Mark unavailable device checks BLOCKED and explain the evidence limit.
3. Record exact file/line evidence and itemize defects using the required BUG ID/severity/pillar, reproduction, observed evidence, root cause, **WHAT NEEDS TO BE DONE**, and **WHAT IS EXPECTED** format.
4. Write `workspace/widgets/wx-mk3-v3/04-qa-report-r3.md`, append `STATUS: COMPLETE`, update only the `qa` section of `STATE.json`, and create `workspace/widgets/wx-mk3-v3/prompts/04-qa-to-pm-r3.md`.
5. Route the round-3 report and prompt strictly to `cyber-pm`, never directly to `cyber-engineer`.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If required visual, size, behavior, or pass criteria are contradictory, stop the affected check and document exact evidence for `cyber-pm`. Never infer runtime results from source geometry or bitmap arithmetic.

STATUS: READY_FOR_DELIVERY
