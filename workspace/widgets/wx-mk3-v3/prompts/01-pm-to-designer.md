---
handoff_id: "WX-MK3-V3-S1-R1-PM2DESIGNER"
schema_version: "1.0"
from_agent: "cyber-pm"
to_agent: "cyber-designer"
widget_id: "wx-mk3-v3"
stage: "STAGE_1_DESIGN"
timestamp_utc: "2026-12-23T14:29:33Z"
---

# HANDOFF PROMPT: Specify the approved visual direction as a build-ready WX widget design.

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/wx-mk3-v3/STATE.json
- @/home/stambeto/Downloads/wx_mk3_v3.jpg (Founder-provided visual reference; inspect this exact image)
- @AGENTS.md
- @docs/project/ARCHITECTURE.md
- @.agents/rules/01-handoff-protocol.md
- @.agents/rules/02-cyberpunk-design-system.md
- @.agents/rules/03-android-widget-engineering.md
- @workspace/widgets/00-onboarding-designer.md
- @src/io/stambeto/cyberdeck2077/CyberStyle.java

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- Produce only the design specification and the companion next-stage handoff prompt; do not edit Java, XML, AndroidManifest.xml, build.sh, or production assets.
- Use widget id `wx-mk3-v3`; archetype D (Cached Telemetry & Weather Feeds), with any needed F resizable variants declared explicitly.
- Treat the attached image as the visual target: wide `WX // BURGAS` HUD; large current temperature and fog condition at left; hourly temperature/precipitation plot at upper right; daily low/high and sunset at lower left; humidity, wind, and visibility panels at lower right. Preserve the visual hierarchy, cyan/coral telemetry language, dark high-opacity HUD surface, and three-zone CyberStyle anatomy.
- The reference is a visual mockup only. Specify data and degraded behavior without inventing access to a weather backend. Use cached last-known data, user-initiated refresh, and/or an approved non-waking periodic strategy; no continuous polling or screen-off wakeups.
- Declare exact sizing buckets, touch targets (each at least 48×48dp), action intents, preference keys, refresh cadence, stale/offline states, permission-denied behavior, per-instance persistence, and reboot behavior.
- Include all nine required behavioral bullet categories from `.agents/rules/02-cyberpunk-design-system.md` Section 4, including every tap, state transition, timer/refresh rule, and degraded fallback.
- Enforce `CyberStyle` palette tokens and readable text floor `#7E92A8`; outer panel opacity at least 90%; zero third-party dependencies and no new frameworks.
- Include an estimated bitmap IPC byte budget that meets both `<= 2,419,200` bytes for the 720×1600 HD+ check and `<=35%` of the active device `6*W*H` cap. Prefer no full-card bitmap where feasible.
- The Founder has requested this image be built. Keep `founder_approval_status` PENDING until the completed spec is presented to and explicitly approved by the Founder; do not dispatch engineering yet.
- Write only `workspace/widgets/wx-mk3-v3/01-design-spec.md`, this designer-owned design section in `STATE.json`, and the companion prompt `workspace/widgets/wx-mk3-v3/prompts/02-pm-to-founder-approval.md`.

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- Package/build baseline: pure Java 8, zero third-party dependencies, zero Gradle; see `AGENTS.md` and `docs/project/ARCHITECTURE.md`.
- Widget visual target and information hierarchy are the exact Founder-provided `/home/stambeto/Downloads/wx_mk3_v3.jpg` image.
- Archetype D and battery/memory constraints above are mandatory.
- Engineering remains gated on a written `FOUNDER_DECISION: APPROVED` in `02-founder-approval.md`.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Inspect the exact reference image and document a complete, implementation-ready design spec with exact responsive layouts and all mandatory behavioral bullets.
2. Resolve weather data assumptions conservatively: specify what the app already supports or leave unavailable backend/API facts explicitly OPEN; do not fabricate them.
3. Estimate worst-case bitmap IPC bytes for each supported size and show the arithmetic.
4. Append `STATUS: COMPLETE` to `01-design-spec.md`, update only the `design` section of `STATE.json` with status `COMPLETE` and accurate counts/estimates, and create `prompts/02-pm-to-founder-approval.md` using the handoff protocol. The Founder prompt must present the spec and ask for an explicit approval or rejection.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If the exact image cannot be read, any required data source/backend fact cannot be determined, or any required constraint or acceptance threshold is missing or contradictory, stop. Record exact missing items in `workspace/widgets/wx-mk3-v3/BLOCKER.md`, append `STATUS: COMPLETE`, and report `BLOCKED` to `cyber-pm`; do not guess.

STATUS: READY_FOR_DELIVERY
