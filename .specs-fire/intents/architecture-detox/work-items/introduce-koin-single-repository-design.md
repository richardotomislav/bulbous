---
work_item: introduce-koin-single-repository
intent: architecture-detox
created: 2026-07-05T12:00:00Z
mode: validate
checkpoint_1: pending
---

# Design: Introduce Koin DI and single BulbRepository instance

## Summary

Replace three independently-constructed object graphs (Android Application, ViewModel fallback, Desktop main) with one Koin-managed graph per process. Every consumer resolves the same `BulbRepository` singleton; construction-with-fallback patterns are deleted so a second instance cannot silently appear again.

## Scope

**In Scope:**
- Koin setup for commonMain + androidMain + jvmMain
- Single shared module: protocol, storage, persistence adapter, repository, facades, viewmodels
- Migrating all `BulbousApplication.instance.*` consumers to Koin resolution
- Deleting `BulbViewModel` fallback constructor + `BulbRepository` legacy secondary constructor
- Shared `initializeApp()` bootstrap in commonMain

**Out of Scope:**
- Repository internal decomposition (separate work item)
- Any UI/behavior changes
- Scoped/multi-module Koin features (single flat module suffices)

## Key Decisions

| Decision | Choice | Rationale |
|----------|--------|-----------|
| DI framework | Koin (latest stable, koin-core + koin-android) | User delegated 2026-07-05 with "best long-term" mandate. Koin is the KMP de-facto standard: testable seams, documented patterns cheap agents know, scales to modules later. Manual container = bespoke debt. |
| Injection style | Constructor injection everywhere; `KoinComponent`+`by inject()` ONLY at Android framework entry points (Services, GlanceAppWidget, BroadcastReceiver) where the OS constructs the object | Framework classes can't do constructor injection; everything else stays framework-agnostic. |
| ViewModel provisioning | Koin factory + small `koinViewModel()`-style accessor used in App.kt | Keeps Compose call sites simple; avoids adding koin-compose-viewmodel complexity if plain remember suffices on desktop. |
| Bootstrap | `initializeApp(repository)` suspend fn in commonMain: loadPersistedBulbs → refreshAll → discover | Android/desktop entry points currently drift (Android refreshes before discovery, desktop doesn't). One function, one behavior. |
| Regression guard | Debug-build counter asserting single repository construction | The bug this fixes was silent; make recurrence loud. |

## Data Models Affected

None (wiring only).

## Technical Approach

### Architecture

```
startKoin { modules(platformModule, appModule) }
        │
appModule (commonMain):
  single { BulbousProtocol() } binds ProtocolCore/BulbControl/Discovery
  single { BulbStoragePersistenceAdapter(get()) }
  single { BulbRepository(get(), get(), get(), adapter = get()) }
  single { BulbActionsFacade(get()) }        // added by android-integration-facade item
  factory { BulbViewModel(get()) }
  factory { ThemeViewModel(get()) }

platformModule:
  androidMain: single<BulbStorage> { BulbStorage(androidContext()) }
  jvmMain:     single<BulbStorage> { FileBulbStorage(...) }

Consumers:
  MainActivity/App.kt  → koin viewmodel accessor
  BulbousTileService   → KoinComponent, inject<BulbRepository>()
  BulbousControlsService → KoinComponent
  widget/* actions     → KoinComponent (Glance actions are constructed by framework)
  jvmMain main.kt      → startKoin, get() before Window/tray
```

## Dependencies

- `io.insert-koin:koin-core`, `io.insert-koin:koin-android` in libs.versions.toml (latest stable at implementation time)

## Affected Files

| File | Action | Purpose |
|------|--------|---------|
| `gradle/libs.versions.toml` | modify | Koin coordinates |
| `composeApp/build.gradle.kts` | modify | commonMain/androidMain deps |
| `commonMain di/AppModule.kt` | create | shared module + initializeApp() |
| `androidMain di/PlatformModule.android.kt` | create | storage single, androidContext |
| `jvmMain di/PlatformModule.jvm.kt` | create | FileBulbStorage single |
| `BulbousApplication.kt` | modify | startKoin; DELETE instance global + repository property |
| `jvmMain main.kt` | modify | startKoin; delete local construction (line 35) |
| `viewmodel/BulbViewModel.kt` | modify | delete fallback default param (line 37) |
| `repository/BulbRepository.kt` | modify | delete legacy secondary ctor (line 60) |
| `tile/BulbousTileService.kt`, `controls/BulbousControlsService.kt`, `widget/ToggleBulbAction.kt`, `widget/WidgetUpdater.kt`, `widget/RefreshAction.kt` | modify | resolve via Koin |
| `BulbousTray.kt` | modify | consume injected repository |

## Risks & Mitigations

| Risk | Impact | Mitigation |
|------|--------|------------|
| Glance/Tile process starts before startKoin | Crash on inject | startKoin in Application.onCreate — runs before any component in the process; add `GlobalContext.getOrNull()` defensive check + log in services |
| Behavior change from unified bootstrap | Startup regressions | Keep Android's current order (persist→refresh→discover) as the canonical one; smoke test both platforms |
| Hidden reliance on ViewModel-fallback repo in previews/tests | Compile breaks | Fix call sites to pass repository explicitly; test harness already injects fakes |

## Implementation Checklist

- [x] Add Koin deps (Koin 4.1.1: koin-core commonMain, koin-android androidMain)
- [x] Create appModule + platform modules + initializeApp()
- [x] startKoin both entry points; delete BulbousApplication.instance
- [x] Migrate Android consumers (TileService, ControlsService, ToggleBulbAction, RefreshAction, WidgetUpdater, BulbousWidget, HapticFeedback, WifiManager) + tray (unchanged — consumes ViewModel only, never referenced BulbousApplication directly)
- [x] Delete fallback/legacy constructors
- [x] Debug single-instance guard (log-only AtomicInteger counter in BulbRepository companion object)
- [x] Compile both targets, run tests (40/40 green); manual smoke deferred — no Android device/emulator or desktop display available in this execution environment

---
*Generated by specs.md - fabriqa.ai FIRE Flow | Checkpoint 1 approved: pending*
