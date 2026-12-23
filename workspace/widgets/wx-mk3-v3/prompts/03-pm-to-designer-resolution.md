---
handoff_id: "WX-MK3-V3-S3-R2-PM2DESIGNER"
schema_version: "1.0"
from_agent: "cyber-pm"
to_agent: "cyber-designer"
widget_id: "wx-mk3-v3"
stage: "STAGE_3_ENGINEERING_CLARIFICATION"
timestamp_utc: "2026-12-23T14:38:08Z"
---

# HANDOFF PROMPT: Resolve the engineering blocker with precise approved weather behavior.

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/wx-mk3-v3/STATE.json
- @workspace/widgets/wx-mk3-v3/01-design-spec.md
- @workspace/widgets/wx-mk3-v3/BLOCKER.md
- @workspace/widgets/wx-mk3-v3/02-founder-approval.md
- @workspace/widgets/wx-mk3-v3/prompts/02-pm-to-engineer.md
- @AGENTS.md
- @.agents/rules/01-handoff-protocol.md
- @.agents/rules/02-cyberpunk-design-system.md
- @.agents/rules/03-android-widget-engineering.md
- @src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java
- @res/xml/widget_weather_info.xml

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- Do not edit production code. Update only the design spec, design section in `STATE.json`, and the companion engineer clarification prompt.
- Preserve the approved image layout, existing widget identity, existing Open-Meteo source, and all six weather modes.
- The PM has resolved the BLOCKER.md items as follows; encode these as exact behavioral requirements:
  1. Retain the current 30-minute automatic weather refresh intent, but replace widget `updatePeriodMillis` fetching with `updatePeriodMillis="0"` and an Android built-in, non-waking `JobScheduler` periodic job at 30 minutes or longer, requiring network and not requiring battery to be low. Never use exact/allow-while-idle alarms. The widget itself is tap-to-refresh immediately; placement/resize/reboot only render cache. Do not fetch in `onUpdate()`.
  2. Keep legacy `wx_sync` formatted display string for backward compatibility. Add `wx_sync_epoch_ms` (long UTC epoch milliseconds) as the authoritative last-success time. Add `wx_sync_state` string with exact values `SYNCING`, `OK`, or `ERROR`. Display `LIVE` when state is `OK` and age <=60 minutes; display `STALE` when cached age >60 minutes; display `OFFLINE` after a failed request while preserving cache. With no valid cache show placeholders and `OFFLINE // NO CACHE`. Do not show illustrative defaults as real weather.
  3. Persist daily sunset using `wx_sunset` string as provided by Open-Meteo. Request `timezone=auto` as today and render `HH:mm` in the API response timezone; absent value is `--`.
  4. Weather location/cache remain global because app settings select one shared location. Each instance has its own widget ID in refresh intent extras and unique immutable PendingIntent request code, but all instances render the same shared cache. There are no per-instance display settings; do not create unused per-instance preference keys. Deleting an instance removes no shared weather cache.
  5. During tap refresh show `SYNC` while preserving prior data, then `LIVE`, `STALE`, or `OFFLINE` by the exact rules above.
- Update the relevant behavioral bullets, data contract, and acceptance notes to remove conflicts with the exact decisions above. Do not change unrelated design details.
- Keep `FOUNDER_DECISION: APPROVED`; these are engineering clarifications within the approved update scope.

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- Founder approved redesign of existing widget using `/home/stambeto/Downloads/wx_mk3_v3.jpg` and explicitly instructed engineer to start.
- Existing widget is `WeatherWidgetProvider`, with six weather render modes and existing Open-Meteo integration.
- The precise resolutions for all five blocker bullets are fixed in Section 2; no additional Founder decision is needed.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Revise `workspace/widgets/wx-mk3-v3/01-design-spec.md` to encode every resolution above in concrete behavior and cache keys.
2. Update only the `design` section of `STATE.json` if estimates or bullet counts change.
3. Write `prompts/04-pm-to-engineer-resume.md` in the required envelope, attaching the resolutions, exact deliverables, and instruction to continue the existing approved engineering task. Include the zero-guessing stop condition.
4. Ensure the revised spec ends `STATUS: COMPLETE` and the prompt ends `STATUS: READY_FOR_DELIVERY`.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If any decision above conflicts with a mandatory rule or is technically infeasible with the existing Android API baseline, stop and write exact evidence to `BLOCKER.md`; do not soften or replace the decisions by guessing.

STATUS: READY_FOR_DELIVERY
