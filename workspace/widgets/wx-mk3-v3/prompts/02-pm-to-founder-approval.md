---
handoff_id: "WX-MK3-V3-S1-R1-DESIGNER2PM"
schema_version: "1.0"
from_agent: "cyber-designer"
to_agent: "cyber-pm"
widget_id: "wx-mk3-v3"
stage: "STAGE_1_DESIGN"
timestamp_utc: "2026-12-23T16:30:00Z"
---

# HANDOFF PROMPT: Present the completed WX-MK3-V3 design for an explicit Founder decision.

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/wx-mk3-v3/STATE.json
- @workspace/widgets/wx-mk3-v3/01-design-spec.md
- @/home/stambeto/Downloads/wx_mk3_v3.jpg
- @AGENTS.md
- @.agents/rules/01-handoff-protocol.md
- @.agents/rules/02-cyberpunk-design-system.md
- @.agents/rules/03-android-widget-engineering.md
- @docs/project/ARCHITECTURE.md

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- Present the complete spec at `workspace/widgets/wx-mk3-v3/01-design-spec.md` to the Founder and ask for an explicit approval or rejection.
- Keep `founder_approval_status` as `PENDING` until an explicit Founder decision is received and logged by cyber-pm in `workspace/widgets/wx-mk3-v3/02-founder-approval.md`.
- Do not dispatch engineering, modify production Java/XML/manifest/build/assets, or infer approval from silence.
- If approved, PM owns the approval record and next engineering handoff; preserve all constraints in the spec and engineering handoff.
- The spec has nine mandatory behavioral categories, archetype D with F resizing, 250–440dp width and 120–280dp height bounds, and a 985,600-byte maximum bucket estimate with runtime clamping to ≤2,419,200 bytes and ≤35% active-device cap.

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- Visual target is the exact Founder image `/home/stambeto/Downloads/wx_mk3_v3.jpg`.
- The requested widget is `wx-mk3-v3`, archetype D, cached telemetry and weather; existing app weather source is Open-Meteo and no additional backend is authorized.
- Pure Java 8, zero third-party dependencies, zero Gradle, CyberStyle palettes, ≥90% outer surface opacity, readable text floor `#7E92A8`, and battery/memory constraints remain mandatory.
- Engineering remains blocked until written `FOUNDER_DECISION: APPROVED` is recorded.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Show the Founder `01-design-spec.md` and obtain an explicit `APPROVED` or `REJECTED` decision; capture the decision text and timestamp.
2. Write `workspace/widgets/wx-mk3-v3/02-founder-approval.md` and the PM-owned governance update in `STATE.json` only after that explicit decision.
3. If approved, prepare the next self-contained handoff prompt for engineering; do not authorize any scope beyond the approved spec.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If the Founder decision is ambiguous, any design acceptance criterion is disputed, or a required approval record cannot be completed, write the exact issue to `workspace/widgets/wx-mk3-v3/BLOCKER.md` and report `BLOCKED`; do not dispatch engineering.

STATUS: READY_FOR_DELIVERY
