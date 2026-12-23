---
handoff_id: "STUDIO-S0-R1-PM2ENGINEER"
schema_version: "1.0"
from_agent: "cyber-pm"
to_agent: "cyber-engineer"
widget_id: "studio-onboarding"
stage: "STAGE_0_ONBOARDING"
timestamp_utc: "2026-12-23T09:58:00Z"
---

# HANDOFF PROMPT: Complete Stage 0 Studio Onboarding and Submit Signed Onboarding Receipt

## 1. AUTHORITATIVE ARTIFACTS TO READ (Inspect Every File Directly)
1. `AGENTS.md`
2. `.agents/rules/01-handoff-protocol.md`
3. `.agents/rules/03-android-widget-engineering.md`
4. `.agents/agents/engineer/agent.md`
5. `docs/project/ARCHITECTURE.md`
6. `AndroidManifest.xml`
7. `build.sh`
8. `src/io/stambeto/cyberdeck2077/CyberStyle.java`
9. All 4 reference screenshots using native vision (`read_file`):
   - `docs/project/reference-designs/page1.jpg`
   - `docs/project/reference-designs/page2.jpg`
   - `docs/project/reference-designs/page3.jpg`
   - `docs/project/reference-designs/page4.jpg`

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- Follow `AGENTS.md`, `.agents/rules/01-handoff-protocol.md`, `.agents/rules/03-android-widget-engineering.md`, and `.agents/agents/engineer/agent.md` strictly.
- You MUST inspect the real files on disk (including all 4 `.jpg` screenshots with native vision) — do NOT rely on memory or assumptions.
- You MUST NOT edit any Android Java, XML, `build.sh`, or rule files during Stage 0 Onboarding (and NEVER start widget coding without explicit `FOUNDER_DECISION: APPROVED`).
- The ONLY file you are authorized to create/write in this task is `workspace/widgets/00-onboarding-engineer.md` (or `workspace/widgets/studio-onboarding/BLOCKER.md` if blocked).
- Your receipt MUST end with the exact final sentinel line:
  `ONBOARDING_STATUS: VERIFIED_COMPLETE`

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- Founder has authorized Stage 0 Studio Onboarding kickoff for `cyber-designer`, `cyber-engineer`, and `cyber-qa`.
- No widget work (Stage 1+) begins until all 3 Onboarding Receipts are verified on disk by `cyber-pm`.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Read all 12 authoritative files/images listed in Section 1.
2. Write your signed Onboarding Receipt to `workspace/widgets/00-onboarding-engineer.md` containing your role header and explicit, verified answers to all 5 checks derived directly from the real repo files:
   1. **App Package ID & SDK Targets** (exact values from `AndroidManifest.xml`, including `package`, `versionCode`, `versionName`, `minSdkVersion`, `targetSdkVersion`).
   2. **Real Build System & Dependencies** (exact toolchain, language level, dependencies, and output APK from `build.sh` & `docs/project/ARCHITECTURE.md`).
   3. **Role Authority & Top 3 Hard Prohibitions** (from `.agents/agents/engineer/agent.md`).
   4. **Reference Design Grammar Verified** (3-zone HUD anatomy, 90% opacity floor, `CyberStyle.java` exact hex tokens & palettes, and at least 2 concrete visual motifs directly observed in `page1.jpg`–`page4.jpg`).
   5. **Open Documentation Gaps / Contradictions Found** (list any exact discrepancies found across docs/code, or explicitly write `NONE`).
3. End `workspace/widgets/00-onboarding-engineer.md` with the exact sentinel line:
   `ONBOARDING_STATUS: VERIFIED_COMPLETE`

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If ANY file listed in Section 1 is missing, unreadable, or contradictory such that you cannot complete the 5 checks truthfully, DO NOT speculate. Immediately write the exact missing/contradictory items to `workspace/widgets/studio-onboarding/BLOCKER.md` and report `BLOCKED` to `cyber-pm`.

STATUS: READY_FOR_DELIVERY
