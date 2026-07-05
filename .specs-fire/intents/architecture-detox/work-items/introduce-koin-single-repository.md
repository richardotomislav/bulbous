---
id: introduce-koin-single-repository
title: Introduce Koin DI and single BulbRepository instance
intent: architecture-detox
complexity: high
mode: validate
status: completed
depends_on:
  - protocol-test-harness
created: 2026-07-05T12:00:00Z
run_id: run-wiz-v3-jetpackcompose-024
completed_at: 2026-07-05T17:55:49.565Z
---

# Work Item: Introduce Koin DI and single BulbRepository instance

## Description

Three separate `BulbRepository` instances exist per platform combination (Android Application, ViewModel silent fallback, Desktop main) — each spinning its own Wi-Fi polling loop and persistence collector. Introduce Koin, define one shared module providing protocol/storage/repository singletons, and make every consumer (ViewModel, TileService, ControlsService, widget actions, desktop tray/main) resolve the SAME instance. Delete the ViewModel's fallback-constructing default parameter and BulbRepository's legacy secondary constructor.

See design doc: `introduce-koin-single-repository-design.md` (same folder).

## Acceptance Criteria

- [x] Koin (latest stable koin-core; koin-android for androidMain) added to `gradle/libs.versions.toml` + `composeApp/build.gradle.kts`. (Koin 4.1.1)
- [x] `commonMain di/AppModule.kt`: singles for `BulbousProtocol` (bound to its 3 interfaces), `BulbStorage` (platform module), `BulbStoragePersistenceAdapter`, `BulbRepository`, `AppSettings` access, `BulbViewModel` factory.
- [x] `BulbousApplication.onCreate` calls `startKoin`; `BulbousApplication.instance.repository` global REMOVED; `BulbousTileService.kt`, `BulbousControlsService.kt`, `widget/ToggleBulbAction.kt`, `widget/WidgetUpdater.kt`, `widget/RefreshAction.kt`, `widget/BulbousWidget.kt` resolve repository via Koin (`KoinComponent`/`inject()`).
- [x] `jvmMain/main.kt` calls `startKoin` before UI; tray + window use the injected repository (no local construction).
- [x] `BulbViewModel.kt` optional `initialRepository: BulbRepository? = null` fallback DELETED — repository is a required constructor param resolved via Koin.
- [x] `BulbRepository.kt` legacy secondary constructor DELETED; single primary constructor remains.
- [x] Runtime assertion or logged warning if a second repository is ever constructed (constructor counter in debug builds) — guards regression. Log-only, never throws.
- [x] Tests from protocol-test-harness still green (40/40); both platforms compile (`compileDebugKotlin`, `compileKotlinJvm`); manual smoke deferred to human/device testing (no emulator/device available in this environment).

## Technical Notes

Bootstrap duplication (audit finding 57): extract shared `initializeApp()` in commonMain that runs loadPersistedBulbs + initial discovery, called by both entry points, so orchestration can't drift. Android extras (Tile/Controls/Glance) run in processes/entry points where Application.onCreate has already executed — Koin is initialized; ControlsService still must `awaitInitialization()` (existing mechanism, keep). ThemeViewModel: also provide via Koin for consistency.

## Dependencies

- protocol-test-harness
