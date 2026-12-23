---
handoff_id: "WX-MK3-V3-S3-R2-DESIGNER2ENGINEER"
schema_version: "1.0"
from_agent: "cyber-designer"
to_agent: "cyber-engineer"
widget_id: "wx-mk3-v3"
stage: "STAGE_3_ENGINEERING_CLARIFICATION"
timestamp_utc: "2026-12-23T14:38:57Z"
---

# HANDOFF PROMPT: Resume the approved WX-MK3-V3 engineering implementation.

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/wx-mk3-v3/STATE.json
- @workspace/widgets/wx-mk3-v3/01-design-spec.md
- @workspace/widgets/wx-mk3-v3/02-founder-approval.md
- @workspace/widgets/wx-mk3-v3/BLOCKER.md
- @workspace/widgets/wx-mk3-v3/prompts/02-pm-to-engineer.md
- @/home/stambeto/Downloads/wx_mk3_v3.jpg
- @AGENTS.md
- @.agents/rules/01-handoff-protocol.md
- @.agents/rules/02-cyberpunk-design-system.md
- @.agents/rules/03-android-widget-engineering.md
- @.agents/rules/04-qa-battery-and-test-gates.md
- @docs/project/ARCHITECTURE.md
- @src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java
- @res/xml/widget_weather_info.xml

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- Continue the existing approved engineering task in `prompts/02-pm-to-engineer.md`; Founder approval is already present as `FOUNDER_DECISION: APPROVED`. This prompt adds exact resolutions for the five items in `BLOCKER.md` and supersedes any conflicting wording in the earlier engineering prompt.
- Preserve existing `WeatherWidgetProvider` identity, approved image layout, Open-Meteo source, all six weather modes, existing city/GPS settings, pure Java 8 stack, zero third-party dependencies, and CyberStyle constraints.
- **Refresh:** retain automatic refresh intent using Android built-in, non-waking `JobScheduler` periodic work at 30 minutes or longer. Require network; set `setRequiresBatteryNotLow(false)`. Set widget `updatePeriodMillis="0"`. Do not fetch in `onUpdate()`; taps refresh immediately; placement, resize, and reboot render cache only. Never use exact or allow-while-idle alarms.
- **Sync cache/status:** retain legacy formatted `wx_sync`; add authoritative `wx_sync_epoch_ms` long UTC epoch milliseconds and `wx_sync_state` string limited to `SYNCING`, `OK`, or `ERROR`. During tap refresh show `SYNC` and preserve cached values. `OK` at age ≤60 minutes means `LIVE`; `OK` older than 60 minutes means `STALE`; `ERROR` means `OFFLINE`, preserving last-good data. No valid cache means placeholders and `OFFLINE // NO CACHE`; never show illustrative defaults as real weather.
- **Sunset:** persist `wx_sunset` as returned by Open-Meteo; retain `timezone=auto`; render `HH:mm` in the API response timezone; absent/invalid value is `--`.
- **Instances:** location and weather cache are global and shared. Each refresh intent carries its originating widget ID and uses a unique immutable `PendingIntent` request code. All instances render the same cache. Do not add per-instance display preferences. Deleting an instance removes no shared weather cache.
- Recheck and preserve all current user changes before editing. Do not revert, clean, or reformat unrelated work. Do not change unrelated widgets or architecture. Do not edit the Founder approval record or design spec.
- Implement only the approved spec and these five decisions. Complete the original engineering deliverables: build with `./build.sh`, verify with `apksigner verify --verbose Cyberdeck-2077.apk`, document exact bitmap IPC arithmetic including 420dpi and 720×1600 HD+ checks, map all nine behavioral bullets to exact `File.java:Line` references, write `03-eng-handoff.md`, update only the engineering section of `STATE.json`, and create the QA handoff prompt.

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- Founder approval and scope are recorded in `workspace/widgets/wx-mk3-v3/02-founder-approval.md`.
- The updated exact behavioral and visual contract is `workspace/widgets/wx-mk3-v3/01-design-spec.md`.
- All five prior engineering blockers are resolved by the exact requirements above and in the design spec.
- The approved reference is `/home/stambeto/Downloads/wx_mk3_v3.jpg`; retain six clear/cloudy/fog/rain/thunderstorm/snow modes.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Inspect the current source/diff and map existing rendering, state, refresh scheduling, and all six weather modes before editing.
2. Implement the approved spec, including the five resolutions, in the existing provider and metadata only as needed.
3. Run and record `./build.sh` and `apksigner verify --verbose Cyberdeck-2077.apk`; provide bitmap budget evidence for HD+ and 420dpi.
4. Write `workspace/widgets/wx-mk3-v3/03-eng-handoff.md`, append `STATUS: COMPLETE`, update only the engineering-owned `STATE.json` section, and create a self-contained QA prompt for direct QA handoff.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If any requirement in the updated design spec or the five PM decisions conflicts with a mandatory rule, cannot be implemented with the existing Android API baseline, or is contradicted by source in a way that cannot be resolved from authoritative artifacts, stop before the affected production edit. Record exact file/line evidence and the unresolved decision in `workspace/widgets/wx-mk3-v3/BLOCKER.md` and report `BLOCKED` to cyber-pm; do not silently weaken or replace a decision.

STATUS: READY_FOR_DELIVERY
