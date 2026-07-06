---
id: fix-manage-screen-overflow-split
title: Fix Manage screen overflow bug and split the 1611-line file
intent: screen-redesign-calm-glow
complexity: medium
mode: confirm
status: completed
depends_on: []
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-026
completed_at: 2026-07-06T22:20:31.288Z
---

# Work Item: Fix Manage screen overflow bug and split the 1611-line file

## Description

Two jobs. (1) Fix the reproducible layout bug: in All Bulbs rows, home-name text renders vertically one character per line because `ManagedBulbCardContent` (ManageBulbsScreen.kt ~846-950) crams IP + separator + home icon + home name + 4×36dp icon buttons into one unweighted Row. (2) Split the 1611-line file into focused files.

## Acceptance Criteria

- [ ] Bulb row layout redesigned per Calm mock: two-line text block (name; IP • home-name subtitle with `weight(1f)`, `maxLines=1`, `TextOverflow.Ellipsis`) + status dot + ONE trailing overflow (kebab) menu replacing the 4 inline icon buttons (edit / hide / move / delete become menu entries). No text wrapping at any name/home length (test with 30-char names).
- [ ] Home name input in HomeDialog gets `maxLength` 24 enforcement (screenshot showed "Hommmm" — validation absent).
- [ ] File split: `ManageBulbsScreen.kt` (scaffold + tabs, <300 lines), `manage/HomesSection.kt`, `manage/GroupsSection.kt`, `manage/BulbsSection.kt`, `manage/ManageDialogs.kt`. Three near-identical Card/Content pairs (HomeCard/GroupCard/ManagedBulbCard, lines ~702-1118) unified into one generic `EntityCard(icon, title, subtitle, trailing)` used by all sections.
- [ ] `OneUiSegmentedTabRow` moved to `ui/components/` (it will be reused; already de-hardcoded by shape-spacing-token-sweep).
- [ ] Add-bulbs tab functionality unchanged; group create/delete, home CRUD, hide/unhide, move-to-home, delete, reorder all still work (manual smoke on Android).
- [ ] Both platforms compile; before/after screenshots (ES locale, the bug's original repro conditions).

## Technical Notes

Kebab menu = `DropdownMenu` themed with dialog glass surface. Keep LazyColumn keys stable (the previous duplicate-key crash fix in this file — physicalBulbs filtering — must survive the split intact, see TODO.md 2026-05-23 note).

## Dependencies

(cross-intent: design-system-foundation complete)
