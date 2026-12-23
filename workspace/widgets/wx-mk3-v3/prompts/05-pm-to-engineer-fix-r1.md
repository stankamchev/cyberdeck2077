---
handoff_id: "WX-MK3-V3-S5-R1-PM2ENGINEER"
schema_version: "1.0"
from_agent: "cyber-pm"
to_agent: "cyber-engineer"
widget_id: "wx-mk3-v3"
stage: "STAGE_5_FIX_R1"
timestamp_utc: "2026-12-23T14:52:16Z"
---

# HANDOFF PROMPT: Fix the inert weather render-error fallback action.

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/wx-mk3-v3/STATE.json
- @workspace/widgets/wx-mk3-v3/01-design-spec.md
- @workspace/widgets/wx-mk3-v3/02-founder-approval.md
- @workspace/widgets/wx-mk3-v3/03-eng-handoff.md
- @workspace/widgets/wx-mk3-v3/04-qa-report-r1.md
- @.agents/rules/01-handoff-protocol.md
- @.agents/rules/03-android-widget-engineering.md
- @.agents/rules/04-qa-battery-and-test-gates.md
- @src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- Founder approval remains valid for this in-scope remediation. Inspect the current diff first and preserve unrelated pre-existing modifications.
- Fix BUG-WX-MK3-V3-R1-01 only: the fallback `RemoteViews` must bind an explicit immutable retry/configuration PendingIntent to `root_weather`, using the same originating `appWidgetId`, unique request code, and location availability behavior as the normal rendering path.
- Ensure tapping fallback opens configuration when no location is configured, or launches exactly one refresh for the originating widget ID when configured. Retain the text-only zero-bitmap fallback and current layout.
- Do not alter unrelated weather layout, data flow, six condition modes, job schedule, or other widgets.
- Device battery and Android 17 memory audits are unverified because QA had no connected ADB device. Do not claim these gates passed, and do not invent device telemetry. Continue with required build and source-level verification after the fix.
- Keep zero dependencies/Gradle/Kotlin, all bitmap limits, full `updateAppWidget` semantics, and existing privacy/location settings.
- Deliver `workspace/widgets/wx-mk3-v3/03-eng-handoff-r1.md` with the exact fix evidence and build/signature result; append `STATUS: COMPLETE`, update only the engineering section in `STATE.json`, and generate `prompts/05-engineer-to-qa-r1.md` using the handoff protocol for a focused recheck.

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- The approved target is the existing weather widget redesign with all six weather modes.
- QA report `04-qa-report-r1.md` reports one in-scope defect: BUG-WX-MK3-V3-R1-01.
- QA had no ADB device. Device-level battery/memory evidence remains unavailable and cannot be fabricated.
- QA also lists the full required fix and expected behavior in its defect section; preserve that meaning exactly:
  - **WHAT NEEDS TO BE DONE:** Bind an explicit immutable retry/configuration PendingIntent to `root_weather` on the fallback RemoteViews using the same location availability logic and originating `appWidgetId` as the normal rendering path.
  - **WHAT IS EXPECTED:** Force the fallback path and verify a tap opens configuration when no location is configured, or launches exactly one refresh for the originating widget ID when configured; no runtime exception.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Implement the fallback click binding fix only.
2. Verify static target/action/request-code behavior and run `./build.sh` plus configured signature verification.
3. Write the round-1 remediation handoff and a focused QA recheck prompt; include exact files/line references and verification limits.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If the renderer’s callback lacks reliable instance identity or location configuration cannot be detected from authoritative code, stop and write exact evidence to `BLOCKER.md`; do not bind an ambiguous shared intent. If no device appears, leave battery/memory tests explicitly unverified.

STATUS: READY_FOR_DELIVERY
