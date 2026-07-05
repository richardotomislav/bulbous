---
id: android-integration-facade
title: Shared BulbActionsFacade for tile, controls, widget
intent: architecture-detox
complexity: medium
mode: confirm
status: pending
depends_on: [introduce-koin-single-repository, bulb-entity-model-cleanup]
created: 2026-07-05T12:00:00Z
---

# Work Item: Shared BulbActionsFacade for tile, controls, widget

## Description

`BulbousTileService.kt`, `BulbousControlsService.kt`, and `widget/ToggleBulbAction.kt` each independently reimplement "toggle bulb/group by mac, filtered by activeHomeId and !isHidden, await repository init". Extract one facade. Also fix the localization violations and reactive-streams hand-rolling in these files.

## Acceptance Criteria

- [ ] New `commonMain repository/BulbActionsFacade.kt` (Koin single): `suspend toggleEntity(mac)`, `suspend toggleAllVisible()`, `visibleEntities(): Flow<List<WizBulb>>` (active home + !isHidden filtering in ONE place), `awaitReady()` wrapping repository initialization.
- [ ] TileService, ControlsService, ToggleBulbAction, WidgetUpdater all consume the facade; their local filtering/toggle logic deleted.
- [ ] Hardcoded English strings in `BulbousTileService.kt:99-119` ("Control WiZ Devices", "All Bulbs (On/Off)", "Cancel", "Action failed") and `BulbousControlsService.kt:59,86` ("Bulb Group", "Group | On (...)", "Group | Off") moved to Android `strings.xml` (+ values-es) — services can't use composeResources, so use Android resource system with matching es translations.
- [ ] `BulbousControlsService.FlowAdapters` (lines 170-212, ~40 lines hand-rolled Flow→java.util.concurrent.Flow.Publisher glue) replaced with `kotlinx-coroutines-jdk9` `Flow.asPublisher()`; verify subscription cancellation still propagates (audit finding 55 — each subscription currently leaks a scope until cancel; asPublisher handles this correctly).
- [ ] Both platforms compile; manual smoke: Quick Settings tile toggle, Device Controls panel shows bulbs + groups, widget toggle works; Spanish locale shows translated tile dialog.

## Technical Notes

Facade lives in commonMain (pure repository composition, no Android APIs) so desktop tray can adopt it later. `kotlinx-coroutines-jdk9` artifact must be added to androidMain deps (minSdk supports java.util.concurrent.Flow from API 30+? — verify minSdk in composeApp/build.gradle.kts; ControlsService already requires API 30 so the Publisher API is safe there).

## Dependencies

- introduce-koin-single-repository
- bulb-entity-model-cleanup
