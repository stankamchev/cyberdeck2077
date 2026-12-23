---
handoff_id: "WX-MK3-V3-S3-R1-PM2ENGINEER"
schema_version: "1.0"
from_agent: "cyber-pm"
to_agent: "cyber-engineer"
widget_id: "wx-mk3-v3"
stage: "STAGE_3_ENGINEERING"
timestamp_utc: "2026-12-23T14:35:47Z"
---

# HANDOFF PROMPT: Redesign the existing weather widget to match the approved WX-MK3-V3 reference.

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/wx-mk3-v3/STATE.json
- @workspace/widgets/wx-mk3-v3/01-design-spec.md
- @workspace/widgets/wx-mk3-v3/02-founder-approval.md
- @/home/stambeto/Downloads/wx_mk3_v3.jpg
- @AGENTS.md
- @.agents/rules/01-handoff-protocol.md
- @.agents/rules/02-cyberpunk-design-system.md
- @.agents/rules/03-android-widget-engineering.md
- @.agents/agents/engineer/agent.md
- @docs/project/ARCHITECTURE.md
- @src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java
- @res/xml/widget_weather_info.xml
- @docs/QA_WIDGET_BUG_REPORT.md

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- Verify `FOUNDER_DECISION: APPROVED` in `02-founder-approval.md` before production edits. It is present and authorizes this work.
- This task updates the existing `WeatherWidgetProvider` and its existing provider metadata. Do NOT add a second weather widget/provider or change the weather widget registry identity.
- Implement the approved image’s wide two-column hierarchy: `WX // <CITY>` header; left hero temperature, condition, feels-like, and weather emblem; upper-right hourly temperature/precipitation plot; lower-left daily low/high and sunset; lower-right humidity, wind, and visibility panels. Adapt content to valid widget resize bounds without breaking touch target minimums.
- Preserve the existing six weather condition render modes and data behavior: clear, cloudy, fog/mist, rain/showers, thunderstorm, and snow/freezing. Adapt each emblem/status to the new layout. Do not remove any mode or collapse them into one generic icon.
- Use existing Open-Meteo data flow and existing `cyberdeck_prefs` weather keys. Do not add a new backend, credential, dependency, framework, or background poller. Do not invent live values when cache is absent; replace existing illustrative defaults with clear placeholders if required to meet the approved spec.
- Preserve existing settings, city/GPS configuration, app actions, and per-instance behavior. Keep the existing “tap to refresh” action. Network/data work must remain bounded and battery compliant; no screen-off wakeup polling.
- Use shared CyberStyle tokens and palettes, outer surface opacity >=90%, readable text >=`#7E92A8`, and zero third-party dependencies/Gradle/Kotlin/AndroidX.
- Keep RemoteViews bitmap IPC <=2,419,200 bytes for 720×1600 HD+ and <=35% of the active device’s `6*W*H` cap. Use actual widget dimensions, runtime clamp, full `updateAppWidget`, recycle temporary bitmaps, and a zero-bitmap text fallback on render/IPC failure.
- The checkout already contains unrelated modified and untracked files. Inspect the existing diff before editing; preserve all pre-existing work and do not revert, clean, or reformat unrelated files.
- Implement only what the approved spec and this prompt define. Do not change global app architecture or unrelated widgets.
- Write only your engineering implementation files plus `workspace/widgets/wx-mk3-v3/03-eng-handoff.md`, your engineering-owned `STATE.json` fields, and `workspace/widgets/wx-mk3-v3/prompts/03-engineer-to-qa.md`.

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- Founder approval is logged in `workspace/widgets/wx-mk3-v3/02-founder-approval.md`.
- Existing widget identity/provider stays in place. The approved visual reference is `/home/stambeto/Downloads/wx_mk3_v3.jpg`.
- Six weather conditions remain supported: clear, cloudy, fog/mist, rain/showers, thunderstorm, and snow/freezing.
- The build stack is pure Java 8 with `./build.sh`; no Gradle or new dependencies.
- Battery, Android 17 memory, accessibility, and exact spec constraints in the referenced rules are mandatory.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Inspect current source and existing user changes; map the current rendering and six-case behavior before edits.
2. Implement the approved reference layout in the existing weather provider, retaining all six weather condition treatments and existing user/configuration flows.
3. Build and verify with `./build.sh` and `apksigner verify --verbose Cyberdeck-2077.apk`; record output and exact bitmap-byte arithmetic at 420dpi and 720×1600 HD+.
4. Map every designer behavioral bullet to exact `File.java:Line` in `03-eng-handoff.md`; append `STATUS: COMPLETE`, update only your `engineering` section in `STATE.json`, and create the self-contained QA prompt for direct handoff to `cyber-qa`.
5. Do not stop after code edits; complete the build and handoff evidence required by the engineer role.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If the existing source has a contradiction with the approved visual or behavioral spec, or an API/data field needed for the image cannot be verified from current code/docs, stop and write exact missing items to `workspace/widgets/wx-mk3-v3/BLOCKER.md`; report `BLOCKED` to cyber-pm. Never speculate or replace existing behavior silently.

STATUS: READY_FOR_DELIVERY
