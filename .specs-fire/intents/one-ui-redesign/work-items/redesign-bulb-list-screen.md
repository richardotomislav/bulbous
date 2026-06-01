---
id: redesign-bulb-list-screen
title: Redesign Bulb List Screen
intent: one-ui-redesign
complexity: medium
mode: confirm
status: completed
depends_on:
  - redesign-theme-foundations
created: 2026-05-28T16:18:00Z
run_id: run-wiz-v3-jetpackcompose-021
completed_at: 2026-05-29T00:54:20.747Z
---

# Work Item: Redesign Bulb List Screen

## Description

Refactor BulbListScreen to incorporate dynamic top app bar scrolling, 16dp rounded card containers, grouped list containers for homes/groups, and a redesigned global controls card.

## Acceptance Criteria

- [ ] Scaffold nestedScroll triggers a dynamic top app bar collapse (112dp expanded to 56dp collapsed).
- [ ] Title sizes adjust from Display 32sp (expanded) to Title Medium 20sp (collapsed) on scroll.
- [ ] Global Controls Card is styled as a 16dp rounded card container with correct margins.
- [ ] Global brightness slider uses a thin 4dp track height, Accent Blue active track, and thin border thumb.
- [ ] Groups grid and My Bulbs list items are grouped inside rounded containers (`radius-md` 16dp) with vertical dividers separating list items.

## Technical Notes

- Target file: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/screens/BulbListScreen.kt`
- Keep all interactive features (refresh, setup, manage, settings clicks, logs export) functioning.

## Dependencies

- redesign-theme-foundations
