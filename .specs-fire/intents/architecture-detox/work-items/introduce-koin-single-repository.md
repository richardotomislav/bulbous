---
id: introduce-koin-single-repository
title: Introduce Koin DI and single BulbRepository instance
intent: architecture-detox
complexity: high
mode: validate
status: pending
depends_on: [protocol-test-harness]
created: 2026-07-05T12:00:00Z
---

# Work Item: Introduce Koin DI and single BulbRepository instance

## Description

Three separate `BulbRepository` instances exist per platform combination (Android Application, ViewModel silent fallback, Desktop main) — each spinning its own Wi-Fi polling loop and persistence collector. Introduce Koin, define one shared module providing protocol/storage/repository singletons, and make every consumer (ViewModel, TileService, ControlsService, widget actions, desktop tray/main) resolve the SAME instance. Delete the ViewModel's fallback-constructing default parameter and BulbRepository's legacy secondary constructor.

See design doc: `introduce-koin-single-repository-design.md` (same folder).

## Acceptance Criteria

- [ ] Koin (latest stable koin-core; koin-android for androidMain) added to `gradle/libs.versions.toml` + `composeApp/build.gradle.kts`.
- [ ] `commonMain di/AppModule.kt`: singles for `BulbousProtocol` (bound to its 3 interfaces), `BulbStorage` (platform module), `BulbStoragePersistenceAdapter`, `BulbRepository`, `AppSettings` access, `BulbViewModel` factory.
- [ ] `BulbousApplication.onCreate` calls `startKoin`; `BulbousApplication.instance.repository` global REMOVED; `BulbousTileService.kt:27`, `BulbousControlsService.kt:45`, `widget/ToggleBulbAction.kt:27`, `widget/WidgetUpdater.kt:42` resolve repository via Koin (`KoinComponent`/`inject()`).
- [ ] `jvmMain/main.kt` calls `startKoin` before UI; tray + window use the injected repository (no local construction at main.kt:35).
- [ ] `BulbViewModel.kt:37` optional `initialRepository: BulbRepository? = null` fallback DELETED — repository is a required constructor param resolved via Koin.
- [ ] `BulbRepository.kt:60` legacy secondary constructor DELETED; single primary constructor remains.
- [ ] Runtime assertion or logged warning if a second repository is ever constructed (constructor counter in debug builds) — guards regression.
- [ ] Tests from protocol-test-harness still green; both platforms compile; manual smoke: Android tile toggles bulb, desktop tray works.

## Technical Notes

Bootstrap duplication (audit finding 57): extract shared `initializeApp()` in commonMain that runs loadPersistedBulbs + initial discovery, called by both entry points, so orchestration can't drift. Android extras (Tile/Controls/Glance) run in processes/entry points where Application.onCreate has already executed — Koin is initialized; ControlsService still must `awaitInitialization()` (existing mechanism, keep). ThemeViewModel: also provide via Koin for consistency.

## Dependencies

- protocol-test-harness
