---
id: redesign-dialogs-glassmorphism
title: Redesign Dialogs with Frosted Glassmorphism
intent: one-ui-redesign
complexity: medium
mode: confirm
status: completed
depends_on:
  - redesign-theme-foundations
created: 2026-05-28T16:17:00Z
run_id: run-wiz-v3-jetpackcompose-021
completed_at: 2026-05-29T00:49:16.725Z
---

# Work Item: Redesign Dialogs with Frosted Glassmorphism

## Description

Refactor RenameDialog and any alert dialog builders to use a semi-transparent surface background overlay, a 24dp corner radius, a subtle border, and frosted-glass backdrop blur (One UI 8+ style).

## Acceptance Criteria

- [ ] RenameDialog shape has 24dp (`radius-lg`) rounded corners.
- [ ] Dialog background uses a semi-transparent glass token (`rgba(28,28,28,0.80)` in dark, `rgba(240,235,245,0.75)` in light) with a backdrop blur of 20px (or Compose equivalent blur wrapper).
- [ ] Dialog has a 1dp border (`rgba(255,255,255,0.12)` in dark, `rgba(0,0,0,0.08)` in light).
- [ ] Action buttons are arranged in a horizontal row at the bottom with a 56dp height and a vertical divider.

## Technical Notes

- Target files: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/components/RenameDialog.kt` and dialog usages in screens.
- Use Compose's `blur` modifier or standard Dialog overlays to approximate frosted glass blur, ensuring it builds and runs smoothly on both Android and JVM.

## Dependencies

- redesign-theme-foundations
