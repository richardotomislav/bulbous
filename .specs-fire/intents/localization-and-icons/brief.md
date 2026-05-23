# Intent: UI Localization and Feature Polish

## Goal
Complete the transition to a fully localized application and implement per-bulb custom icon support to improve user experience and professional quality.

## Context
Previous efforts migrated some strings, but many remain hardcoded in core UI screens. Additionally, the "Add custom icon support" item from `TODO.md` is a key pending feature for bulb personalization.

## Success Criteria
- [ ] ZERO hardcoded strings remaining in the UI (excluding developer-only logs).
- [ ] Users can select from at least 5 different icon types for each bulb (e.g., Desk Lamp, Ceiling, Bedside, Floor Lamp, Strips).
- [ ] Selected icon persists across app restarts.
- [ ] `TODO.md` items for Localization and Custom Icons are marked as complete.

## Work Items
1. `string-migration-sweep` (medium, autopilot)
2. `bulb-icon-system-implementation` (medium, confirm)
