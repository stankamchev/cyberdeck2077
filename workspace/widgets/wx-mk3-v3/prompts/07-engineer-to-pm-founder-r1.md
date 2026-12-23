---
handoff_id: "WX-MK3-V3-S7-R1-ENGINEER2PM"
schema_version: "1.0"
from_agent: "cyber-engineer"
to_agent: "cyber-pm"
widget_id: "wx-mk3-v3"
stage: "STAGE_7_FOUNDER_REVIEW"
timestamp_utc: "2026-12-23T15:56:48Z"
---

# HANDOFF PROMPT: Review the completed Founder-directed weather visual rework.

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/wx-mk3-v3/STATE.json
- @workspace/widgets/wx-mk3-v3/03-eng-handoff-founder-r1.md
- @workspace/widgets/wx-mk3-v3/04-qa-report-r3.md
- @workspace/widgets/wx-mk3-v3/01-design-spec.md
- @workspace/widgets/wx-mk3-v3/02-founder-approval.md
- @workspace/widgets/wx-mk3-v3/prompts/07-pm-to-engineer-founder-rework.md
- @/home/stambeto/Downloads/wx_mk3_v3.jpg
- @src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java
- @res/layout/widget_weather.xml
- @res/xml/widget_weather_info.xml
- @.agents/rules/01-handoff-protocol.md
- @.agents/rules/02-cyberpunk-design-system.md
- @.agents/rules/03-android-widget-engineering.md

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- This handoff returns the Founder-directed visual rework for PM review. Do not edit production source or unrelated files as part of this review.
- Compare the source checklist in `03-eng-handoff-founder-r1.md` with the exact image `/home/stambeto/Downloads/wx_mk3_v3.jpg`. The file is 1344×756px; use the actual file dimensions.
- Verify the daily LO/HI slider, cyan-to-amber track, current-temperature clamped thumb, and sunset alignment in the existing renderer.
- Verify actual per-instance dp sizing, compact/standard/wide behavior, aspect-ratio source, and `fitXY`. Standard takes priority in the overlapping 270–299×135–149dp range so default 270×135dp includes the slider.
- Preserve the provider identity, Open-Meteo/data/cache/scheduler/actions, six condition modes, and R1 fallback click fix. No second provider or unrelated widget change is in scope.
- Engineering reports build/signature pass. No ADB device is attached; do not claim runtime screenshot fidelity or battery/memory telemetry.
- PM may route the Founder-directed result to QA according to governance. The existing QA round 3 remains recorded; this rework did not modify the QA-owned section.

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- Founder ordered this visual rework against the latest exact reference image.
- The previously missing daily LO/HI slider and temperature thumb are now implemented from cached `wx_min`, `wx_max`, and `wx_temp` values.
- Build and configured signer verification passed; compiler warning and device-validation limits are documented in the engineering handoff.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Review the image-region checklist and source-based size matrix in `03-eng-handoff-founder-r1.md`.
2. Record PM disposition and route the rework to the Founder/QA as directed by the governance process; retain the explicit no-device limitation.
3. If PM produces an artifact, use the required self-contained handoff prompt format and update only PM-owned governance fields.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If the exact image, size contract, or behavior evidence conflicts, record the exact artifact and source lines for the Founder. Do not claim runtime appearance or device QA success without device evidence.

STATUS: READY_FOR_DELIVERY
