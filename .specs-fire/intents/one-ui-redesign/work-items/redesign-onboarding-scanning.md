---
id: redesign-onboarding-scanning
title: Redesign Onboarding and Scanning Screens
intent: one-ui-redesign
complexity: low
mode: autopilot
status: completed
depends_on:
  - redesign-theme-foundations
created: 2026-05-28T16:22:00Z
run_id: run-wiz-v3-jetpackcompose-020
completed_at: 2026-05-28T20:21:05.769Z
---

# Work Item: Redesign Onboarding and Scanning Screens

## Description

Refactor OnboardingScreen and ScanningScreen to implement One UI rounded containers, modern button shapes, and a visually clean progress terminal box.

## Acceptance Criteria

- [ ] OnboardingScreen welcome content is aligned with clean spacing and fully rounded pill buttons.
- [ ] ScanningScreen progress icons and logs terminal output are styled as premium One UI container elements.
- [ ] Discovered bulbs cards are formatted with the standard 16dp rounded corner cards.

## Technical Notes

- Target files: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/screens/OnboardingScreen.kt` and `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/screens/ScanningScreen.kt`

## Dependencies

- redesign-theme-foundations
