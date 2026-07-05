---
id: android-integration-facade
title: Shared BulbActionsFacade for tile, controls, widget
intent: architecture-detox
complexity: medium
mode: confirm
status: completed
depends_on:
  - introduce-koin-single-repository
  - bulb-entity-model-cleanup
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-024
completed_at: 2026-07-05T23:03:15.166Z
---

# Work Item: Shared BulbActionsFacade for tile, controls, widget

## Description

`BulbousTileService.kt`, `BulbousControlsService.kt`, and `widget/ToggleBulbAction.kt` each independently reimplement "toggle bulb/group by mac, filtered by activeHomeId and !isHidden, await repository init". Extract one facade. Also fix the localization violations and reactive-streams hand-rolling in these files.

## Acceptance Criteria

- [x] New `commonMain repository/BulbActionsFacade.kt` (Koin single): `suspend toggleEntity(mac)`, `suspend toggleAllVisible()`, `visibleEntities(): Flow<List<WizBulb>>` (active home + !isHidden filtering in ONE place), `awaitReady()` wrapping repository initialization. Also added `visibleEntitiesNow()` (suspend snapshot) since the tile dialog and controls' `createPublisherForAllAvailable` needed a one-shot read rather than a subscription.
- [x] TileService, ControlsService, ToggleBulbAction, and the widget (`BulbousWidget.provideGlance`, which held the actual home/hidden filter — `WidgetUpdater` only merges `bulbs`/`isScanning` as a refresh trigger and never filtered) all consume the facade; their local filtering/toggle logic deleted.
- [x] Hardcoded English strings in `BulbousTileService.kt` dialog (title/all-bulbs/group-item/bulb-item/cancel/action-failed) and `BulbousControlsService.kt` subtitles ("Bulb Group", "Group | On (...)", "Group | Off", "On | %") moved to Android `strings.xml` + new `values-es/strings.xml` sibling (didn't exist before; created with natural Spanish translations matching existing composeResources ES tone).
- [x] `BulbousControlsService.FlowAdapters` (~40 lines hand-rolled Flow→java.util.concurrent.Flow.Publisher glue) replaced with `kotlinx-coroutines-jdk9` `Flow.asPublisher()`, collected on the service's `serviceScope`; cancellation propagates via `asPublisher`'s built-in subscription-to-job binding (no more per-subscription leaked scope).
- [x] Both platforms compile (`:composeApp:compileDebugKotlin`, `:composeApp:compileKotlinJvm` both green) and `:composeApp:jvmTest` is 61/61 green (55 existing + 6 new `BulbActionsFacadeTest`). Manual on-device smoke (Quick Settings tile toggle, Device Controls panel, widget toggle, Spanish locale) was NOT run in this session — no emulator/device attached — code-level completeness only; flagging for a follow-up manual pass before release.

## Technical Notes

Facade lives in commonMain (pure repository composition, no Android APIs) so desktop tray can adopt it later. `kotlinx-coroutines-jdk9` artifact must be added to androidMain deps (minSdk supports java.util.concurrent.Flow from API 30+? — verify minSdk in composeApp/build.gradle.kts; ControlsService already requires API 30 so the Publisher API is safe there).

## Dependencies

- introduce-koin-single-repository
- bulb-entity-model-cleanup
