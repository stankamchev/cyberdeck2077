---
trigger: always_on
---

# 01 — Handoff Protocol, Zero-Ambiguity Prompt Law & Shared State Contract

## 1. Why Zero-Ambiguity Prompts Are Mandatory (Neon4 Safety)
Gemini 4 Neon exhausts output budgets when attempting to infer omitted upstream constraints. Therefore:
1. Every document produced by ANY agent MUST be accompanied by a self-contained Handoff Prompt file in `workspace/widgets/<widget-id>/prompts/`.
2. Never pass a vague chat message ("review my spec" or "fix the bugs").
3. If ANY required constraint, file path, API permission, or pass threshold is missing or contradictory, **STOP immediately**, write the exact missing items to `workspace/widgets/<widget-id>/BLOCKER.md`, and emit `BLOCKED` to `cyber-pm`. Never guess.

## 2. Universal Prompt Envelope Schema
Every file in `workspace/widgets/<widget-id>/prompts/` MUST use this exact structure:

```markdown
---
handoff_id: "<WIDGET_ID>-S<STAGE>-R<ROUND>-<FROM>2<TO>"
schema_version: "1.0"
from_agent: "<cyber-pm | cyber-designer | cyber-engineer | cyber-qa>"
to_agent: "<cyber-pm | cyber-designer | cyber-engineer | cyber-qa>"
widget_id: "<widget-id>"
stage: "<STATE_ID>"
timestamp_utc: "YYYY-MM-DDTHH:MM:SSZ"
---

# HANDOFF PROMPT: <Single-Sentence Unambiguous Goal — No Compound "and" Goals>

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/<widget-id>/STATE.json
- @<primary-document-just-created>
- @<relevant-rule-or-doc-paths>

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- <Hard technical, visual, battery, or scope constraint #1>
- <Hard constraint #2 — exact numeric thresholds, API limits, forbidden patterns>
- <Hard constraint #3 — exact files receiver MAY edit and files they MUST NOT touch>

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- <Approved decision #1 with source reference>
- <Approved decision #2>

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. <Exact numbered task #1>
2. <Exact numbered task #2>
3. Write output artifact to `workspace/widgets/<widget-id>/<target-file>.md`, append `STATUS: COMPLETE`, update your owned section in `STATE.json`, and generate the next Handoff Prompt in `workspace/widgets/<widget-id>/prompts/<next-prompt>.md`.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If ANY constraint, file path, API permission, or acceptance threshold required to finish this task is missing or contradictory, DO NOT speculate. Immediately write the exact missing items to `workspace/widgets/<widget-id>/BLOCKER.md` and report `BLOCKED` to `cyber-pm`.

STATUS: READY_FOR_DELIVERY
```

## 3. Disk Sentinel Completion & Herdr Workarounds
- **Never trust Herdr `idle` alone:** Antigravity CLI (`agy`) can report `idle` while internal subagents/tasks are still running. Before advancing any stage, `cyber-pm` MUST verify:
  1. Target markdown artifact exists on disk and ends with `STATUS: COMPLETE` (or `ONBOARDING_STATUS: VERIFIED_COMPLETE` for Stage 0).
  2. The sender's owned section in `STATE.json` is updated with `"status": "COMPLETE"`.
  3. The companion prompt file exists in `workspace/widgets/<widget-id>/prompts/` and ends with `STATUS: READY_FOR_DELIVERY`.
- **Startup Auth Debounce:** Apply an 8-second debounce on startup if `agy` briefly emits `state=blocked (auth)` before alerting the Founder.
- **Idempotency:** Receiving agents check `STATE.json` for `handoff_id`; if already processed, skip duplicate work.

## 4. Shared `STATE.json` Single-Writer Ownership
Any agent may read `STATE.json`, but ONLY the designated owner may mutate its section:
- **`governance` (`cyber-pm` only):** `widget_id`, `current_stage`, `founder_approval_status` (`PENDING|APPROVED|REJECTED`), `approved_at_utc`, `qa_round`, `active_owner`, `last_handoff_id`
- **`design` (`cyber-designer` only):** `spec_path`, `archetype`, `grid_sizes`, `estimated_bitmap_bytes`, `behavioral_bullets_count`, `status` (`DRAFT|COMPLETE`)
- **`engineering` (`cyber-engineer` only):** `branch_name`, `commit_sha`, `files_changed`, `build_passed`, `apk_verified`, `handoff_path`, `status` (`IN_PROGRESS|COMPLETE`)
- **`qa` (`cyber-qa` only):** `round`, `report_path`, `verdict` (`PASS|FAIL`), `battery_gate` (`PASS|FAIL`), `memory_gate` (`PASS|FAIL`), `open_bugs_critical`, `open_bugs_high`, `status` (`TESTING|COMPLETE`)

## 5. Circuit Breakers
1. **Max 3 QA Rounds:** If `qa_round == 3` and `verdict == FAIL`, `cyber-pm` freezes engineering and escalates to the Founder.
2. **75% Context Compaction:** Before crossing 75% context usage or after completing a widget cycle, flush durable facts to disk and run `/compact`.
3. **Zero-Overengineering Brake:** Never add unrequested libraries, Gradle migrations, daemons, or animations outside the approved spec.
