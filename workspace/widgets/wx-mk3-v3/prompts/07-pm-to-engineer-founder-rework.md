---
handoff_id: "WX-MK3-V3-S7-R1-PM2ENGINEER"
schema_version: "1.0"
from_agent: "cyber-pm"
to_agent: "cyber-engineer"
widget_id: "wx-mk3-v3"
stage: "STAGE_7_FOUNDER_DIRECTED_REWORK"
timestamp_utc: "2026-12-23T15:48:56Z"
---

# HANDOFF PROMPT: Rebuild the weather widget against the exact latest Founder image.

## 1. AUTHORITATIVE ARTIFACTS TO READ (References, Never Stale Copies)
- @workspace/widgets/wx-mk3-v3/STATE.json
- @workspace/widgets/wx-mk3-v3/02-founder-approval.md
- @workspace/widgets/wx-mk3-v3/03-eng-handoff-r2.md
- @workspace/widgets/wx-mk3-v3/04-qa-report-r3.md
- @/home/stambeto/Downloads/wx_mk3_v3.jpg
- @.agents/rules/02-cyberpunk-design-system.md
- @.agents/rules/03-android-widget-engineering.md
- @src/io/stambeto/cyberdeck2077/CyberStyle.java
- @src/io/stambeto/cyberdeck2077/WeatherWidgetProvider.java
- @res/xml/widget_weather_info.xml
- @res/layout/widget_weather.xml

## 2. EXPLICIT RULES & CONSTRAINTS (Zero Implicit Assumptions)
- Founder has directly ordered that `wx_mk3_v3.jpg` is the latest and exact design target, and that engineering must build that design. Treat this as a Founder-directed continuation after QA escalation.
- The current implementation is still reported visually off. Do not defend the previous version or use it as the layout authority. Start a fresh visual comparison from the exact image pixels.
- **Specific known mismatch from source inspection:** the image shows a daily range panel with `LO` and `HI` values and a horizontal gradient slider/track with a current-temperature thumb. Current code only renders `RANGE <low> · <high> · SUN <time>` text in standard and text-only daily range in wide; it omits the slider. Implement the slider from live `wx_min`, `wx_max`, and `wx_temp` values, with clamped thumb position and CyberStyle cyan-to-amber track. Keep the low/high labels and sunset aligned as in the target image.
- Rebuild the proportions from the actual supplied image (1344×768 reference): framed dark HUD panel nearly full bleed with small outer edge, compact telemetry header across the top, two-column main area, hero temperature + condition + feels-like and large fog/weather emblem on the left, four-slot hourly curve and precipitation ticks at upper right, daily range/slider at lower left, and three equal humidity/wind/visibility cards at lower right. Preserve these relative proportions as the widget scales; do not make a generic alternate dashboard.
- Match the specific CyberDeck visual grammar while following the reference: use shared `CyberStyle` outer panel/header and palette/typeface helpers; use the reference’s cyan perimeter, teal/cyan structural details, restrained coral hazard accents, asymmetric chamfers, and established typography. Reuse shared helpers instead of inventing new colors, fonts, or a different frame system.
- Keep `WeatherWidgetProvider` as the existing provider. Preserve Open-Meteo data/scheduler/cache behavior, city/GPS settings, all six weather modes (clear, cloudy, fog/mist, rain, thunderstorm, snow/freezing), and the R1 fallback click fix. Do not add a second widget provider or alter unrelated code.
- Use per-appWidgetId resolved dp dimensions and render the image to the same aspect ratio as the RemoteViews surface. Do not hard-code a single raster size, introduce letterboxing, or stretch circles/icons. Respect minimum 250×120dp, standard 270×135dp, and maximum 440×280dp dimensions and touch targets.
- Preserve pre-existing unrelated changes. Edit only weather visual files needed for this correction; do not stage or commit unrelated user changes.
- Build with `./build.sh` and verify the configured signer. Document a source comparison checklist tied to the exact image sections (header, hero, forecast, range slider, metric cards, frame) and the compact/standard/wide behavior. Since no adb device is available, make no claim of actual runtime screenshot fidelity.
- Write `workspace/widgets/wx-mk3-v3/03-eng-handoff-founder-r1.md`, append `STATUS: COMPLETE`, update only the engineering section of `STATE.json`, and create the self-contained `prompts/07-engineer-to-pm-founder-r1.md`. This Founder-directed rework does not restart the QA-round counter; prior QA3 result remains recorded.

## 3. WHAT IS ALREADY DECIDED (Do Not Re-Litigate)
- Exact visual target is the latest `/home/stambeto/Downloads/wx_mk3_v3.jpg`, not the old `docs/screenshots/widgets/03_weather.jpg`.
- Required content: live temperature, condition, feels-like, large weather emblem, hourly temp/POP graph, daily low/high slider with sunset, humidity, wind, visibility.
- Shared CyberStyle tokens and exact dimension adaptation are mandatory.
- The last QA report is FAIL because device visual, battery, and Android 17 memory gates could not be run; no source defect was identified in that round. This does not invalidate the Founder’s current implementation order.

## 4. WHAT IS STILL OPEN / YOUR EXACT DELIVERABLES
1. Compare each visual region in the actual image with the current renderer and implement the full reference layout, including the missing temperature range slider.
2. Verify visual proportions and content placement directly against the reference image; state source-based limits without pretending a device screenshot was taken.
3. Keep all six mode treatments and all existing weather actions/data/safety behavior.
4. Run build and signature verification, calculate final byte budgets, and write the handoff and Founder return prompt.

## 5. NEON4 ANTI-GUESSING STOP CONDITION
If the exact source image is inaccessible, any displayed content cannot be mapped to existing weather data, or matching proportions conflicts with the provider’s declared size bounds, stop and write exact evidence to `BLOCKER.md`. Do not replace the target with a prose approximation or another existing screenshot.

STATUS: READY_FOR_DELIVERY
