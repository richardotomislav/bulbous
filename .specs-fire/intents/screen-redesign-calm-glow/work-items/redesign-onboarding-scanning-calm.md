---
id: redesign-onboarding-scanning-calm
title: Redesign Onboarding and Scanning screens (Calm)
intent: screen-redesign-calm-glow
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-026
completed_at: 2026-07-06T22:31:03.243Z
---

# Work Item: Redesign Onboarding and Scanning screens (Calm)

## Description

OnboardingScreen.kt and ScanningScreen.kt received ZERO redesign work — stock M3 with a raw monospace debug log as the primary scanning UI. Rebuild both per the Calm mock's onboarding: glowing squircle app icon, welcoming copy, gradient CTA pill, discovered-bulb list card during scan.

## Acceptance Criteria

- [ ] Onboarding: centered SquircleIconBox app icon (52dp+, `glow` radial behind), title + subtitle in Hanken Grotesk scale, pill CTA button ("Start discovery", localized) in `primary`, subtle `accentWeak` ambient accent — matches Calm mock composition.
- [ ] Scanning: progress = current-IP indicator + determinate/indeterminate progress in `primary`; discovered bulbs appear as Calm list-card rows (SquircleIconBox + name + IP) animating in as found; "Finish" pill CTA. Layout does not jump when list grows (fixed header, scrolling list region).
- [ ] Raw monospace log (`FontFamily.Monospace`, ScanningScreen.kt ~137-140) REMOVED from primary UI — accessible only via a small "details" toggle or long-press debug affordance; default UX is the styled list.
- [ ] Both screens use theme tokens exclusively; no stock-M3-default look remains (buttons, progress colors).
- [ ] Onboarding→scanning→main flow transitions preserved (App.kt state machine / post-nav integration); first-boot detection unchanged.
- [ ] Both platforms compile; screenshots light+dark ES+EN.

## Technical Notes

`discoveryLogs` / `currentScanningIp` flows already exposed by ViewModel (post viewmodel-slimdown: DiscoveryController) — UI-only work. These screens render BEFORE the floating pill nav exists (pre-onboarding-complete), so no nav dependency.

## Dependencies

(cross-intent: design-system-foundation complete)
