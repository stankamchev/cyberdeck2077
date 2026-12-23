---
handoff_id: "WX-MK3-V3-S5-R2-PM2ENGINEER"
schema_version: "1.0"
from_agent: "cyber-pm"
to_agent: "cyber-engineer"
widget_id: "wx-mk3-v3"
stage: "STAGE_5_FIX_R2"
timestamp_utc: "2026-12-23T15:11:09Z"
---

# HANDOFF PROMPT: Rebuild the weather widget visual layer to match the CyberDeck system and supported widget sizes.

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/wx-mk3-v3/STATE.json
- @workspace/widgets/wx-mk3-v3/01-design-spec.md
- @workspace/widgets/wx-mk3-v3/02-founder-approval.md
- @workspace/widgets/wx-mk3-v3/03-eng-handoff-r1.md
- @workspace/widgets/wx-mk3-v3/04-qa-report-r2.md
- @workspace/widgets/wx-mk3-v3/prompts/05-pm-to-engineer-fix-r1.md
- @/home/stambeto/Downloads/wx_mk3_v3.jpg
- @docs/screenshots/widgets/03_weather.jpg
- @docs/screenshots/widgets/04_vitals.jpg
- @docs/screenshots/widgets/05_quick_toggles.jpg
- @docs/screenshots/widgets/13_signal.jpg
- @.agents/rules/01-handoff-protocol.md
- @.agents/rules/02-cyberpunk-design-system.md
- @.agents/rules/03-android-widget-engineering.md
- @.agents/agents/engineer/agent.md
- @src/io/stambeto/cyberdeck2077/CyberStyle.java
- @src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java
- @src/io/stambeto/cyberdeck2077/QuickTogglesWidgetProvider.java
- @src/io/stambeto/cyberdeck2077/SignalWidgetProvider.java
- @res/xml/widget_weather_info.xml
- @res/layout/widget_weather.xml

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- Founder feedback authorizes a full restart of the weather widget's **visual rendering layer**. Do not defend or incrementally patch the current visual composition. Rebuild its Canvas layout from a clean render design while retaining the existing provider/data/settings behavior and the R1 fallback click fix.
- **Founder feedback:** “this doesnt even fit the theme of other widgets, its completely different theme than others, it doesnt even fit the widget size.” Treat the current render as rejected.
- **WHAT NEEDS TO BE DONE:** Rebuild the current visual layer around the approved `wx_mk3_v3.jpg` information hierarchy, using the exact CyberDeck visual grammar and sizing behavior shared by existing widgets. Make the weather card’s outer shell, header, borders, palette, typography, and content density look like one of the existing `CyberStyle` widgets. Remove independent one-off styling/geometry that makes it look like a different product. Render correctly at every supported size bucket with no letterboxing, clipping, oversized blank regions, or stretched content. Keep the error fallback’s retry/configuration tap working.
- **WHAT IS EXPECTED:** At 250–299×120–149dp compact, 270–349×135–184dp standard, and 350–440×185–280dp wide, the widget renders edge-to-edge in its actual measured cell dimensions and clearly matches the `CyberStyle` frame/header/footer, palette, and typography seen in the existing weather/quick-toggle/signal widgets. The approved visual information hierarchy remains recognizable. All labels and taps stay legible and usable; the six conditions continue to have distinct emblems/status treatments.
- Use `CyberStyle.resolveWidgetDp()` from actual widget options per `appWidgetId`, respect the real render surface dimensions and aspect ratio, and provide compact/standard/wide behavior. Recheck `android:minWidth`, `minHeight`, resize bounds, `resizeMode`, `ImageView` scaling, and any Canvas target sizing together; do not fix geometry with a single hard-coded bitmap size.
- Reuse canonical `CyberStyle` helpers/tokens: `drawHudPanelMk2`, header helpers, palette-aware frame/accent colors, cached typefaces, opacity floor and text contrast requirements. Follow the three-zone anatomy and existing widget proportions in `.agents/rules/02-cyberpunk-design-system.md`. Do not invent a second visual design system.
- Preserve the provider identity, Open-Meteo data/scheduler/cache behavior, six modes (clear, cloudy, fog/mist, rain, thunderstorm, snow/freezing), and existing city/GPS/user settings. Preserve the R1 fallback click fix. Do not add a second provider or change unrelated widgets.
- Inspect the worktree and preserve all pre-existing unrelated changes. Edit only weather visual implementation/metadata/layout files required to rebuild the weather widget. Keep zero third-party dependencies and the Android 12–17 battery/memory constraints.
- Device QA has no connected Android device. Do not claim live screenshots, launcher rendering, touch sizes, battery soak, or Android 17 memory telemetry. Build and verify in the repo; produce a source/render-dimension review matrix for all size buckets. QA round 3 is the final allowed round, so include clear source evidence and all remaining runtime limitations.
- Produce `workspace/widgets/wx-mk3-v3/03-eng-handoff-r2.md`, append `STATUS: COMPLETE`, update only the engineering section of `STATE.json`, and create a self-contained `prompts/05-engineer-to-qa-r2.md` for QA round 3.

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- Founder approves the weather widget update and now explicitly rejects the current rendering layer as visually inconsistent and incorrectly sized.
- The desired visual target remains `/home/stambeto/Downloads/wx_mk3_v3.jpg`.
- Existing widgets in `docs/screenshots/widgets/` and implementations `QuickTogglesWidgetProvider`/`SignalWidgetProvider` are the canonical visual and size references; `CyberStyle` is authoritative.
- This is QA loop round 2. The next QA pass is round 3, the last allowed round.
- Existing six weather conditions, data flow, battery scheduling, and repaired fallback tap stay in scope and must continue to work.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Inspect and compare the current renderer with CyberStyle and the listed existing widget screenshots; replace the render layout so it matches the system and the supplied design at every size bucket.
2. Verify compact/standard/wide dimension mapping and the actual RemoteViews image scaling; document a source-based render matrix with exact `File.java:Line` evidence.
3. Keep all six modes and existing data/actions intact, including the fallback retry binding.
4. Run `./build.sh` and configured `apksigner verify --verbose Cyberdeck-2077.apk`; update bitmap-byte math and record exact output.
5. Write the round-2 handoff, update the engineering-owned state, and create the round-3 QA prompt. Be explicit that device runtime validation is still unavailable.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If the approved image’s target dimensions or existing provider metadata conflict such that the requested supported sizes cannot be rendered, stop and write exact source/image dimensions and the conflict to `BLOCKER.md`. Do not choose a new minimum/resize contract without authorization. If no device is connected, keep runtime and battery/memory claims unverified.

STATUS: READY_FOR_DELIVERY
