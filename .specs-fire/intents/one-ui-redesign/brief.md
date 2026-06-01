---
id: one-ui-redesign
title: Redesign App with Samsung One UI 8.5 Style
status: completed
created: 2026-05-28T16:15:00Z
completed_at: 2026-05-29T01:09:27.551Z
---

# Intent: Redesign App with Samsung One UI 8.5 Style

## Goal

Redesign all screens of the application to implement a cohesive, modern, and high-quality user interface following the Samsung One UI 8.5 design specifications, ensuring a premium feel and consistent visual language.

## Users

Android and Desktop JVM users of the WiZ bulb controller who want a simple, beautiful, and ergonomically friendly control interface.

## Problem

The current user interface uses standard/generic Material Design 3 elements which lacks:
1. One UI's signature Enlarged Header layout with dynamic collapsing top bars.
2. Premium container cards, custom rounded switches, and specific sliders.
3. Frosted glass dialogs (One UI 8+ glassmorphism).
4. Cohesive and unified color tokens across themes.

## Success Criteria

- Create a theme system defining One UI colors (Dark `#0D0D0D`, Light `#F2F2F7`, Accent Blue `#3478F6`, etc.), typography (Samsung Sans style), and spacing.
- Redesign `BulbListScreen` with an enlarged header, global controls card, grouped home/group/bulb selectors, and refined onboarding buttons.
- Redesign `BulbControlScreen` with a One UI enlarged header, custom power button, precise track/thumb brightness and temperature sliders, and segmented toggle cards.
- Redesign `ManageBulbsScreen` with a tabbed layout conforming to One UI slide navigation/tab specifications and grouped setting cards.
- Redesign `SettingsScreen` with grouped card rows, toggle switches, and dialogs.
- Redesign dialogs (rename, add bulb, delete, etc.) using One UI 8+ glassmorphic blur and rounded borders.
- Redesign onboarding and scanning screens for a fluid guided first-boot experience matching the new aesthetic.
- Verify that both Android and Desktop/JVM builds execute correctly and look visually consistent.

## Constraints

- Build within Compose Multiplatform framework using standard commonMain features.
- Preserve all existing network communication, multi-bulb state, group controls, and background service locks.
- STRICT RULE: NEVER use emojis anywhere in the codebase (UI text, comments, docs).
- Preserve existing haptic feedbacks (click, medium, tick) during interaction.

## Notes

(none)
