---
run: run-wiz-v3-jetpackcompose-024
work_item: protocol-test-harness (item 1 of 6)
intent: architecture-detox
mode: batch (confirm/validate items, full-auto policy — checkpoints auto-approved per user 2026-07-05)
approved_at: auto
---

# Implementation Plan: Run 024 — Architecture Detox

Execution order (dependency chain): protocol-test-harness → introduce-koin-single-repository → bulb-entity-model-cleanup → repository-decomposition → viewmodel-slimdown → android-integration-facade. Each item implemented by a Sonnet agent, reviewed, gated on both compile targets + `jvmTest` green.

## Work Item: protocol-test-harness

### Approach
Add commonTest source set (kotlin-test + kotlinx-coroutines-test), extract pure `WizMessageCodec` from BulbousProtocol if parsing is socket-entangled, write protocol codec tests + repository state-transition tests against hand-rolled fakes of the existing protocol/storage interfaces. Baseline safety net BEFORE the refactors.

### Files to Create
| File | Purpose |
|------|---------|
| `composeApp/src/commonTest/kotlin/com/rtapps/bulbous/protocol/WizMessageCodecTest.kt` | setPilot serialization, getPilot parsing, malformed JSON, id-mismatch guard |
| `composeApp/src/commonTest/kotlin/com/rtapps/bulbous/repository/BulbRepositoryTest.kt` | load/toggle/rollback/group-fanout/hidden-filtering |
| `composeApp/src/commonTest/kotlin/com/rtapps/bulbous/fakes/*.kt` | Fake protocol interfaces + in-memory storage |
| (maybe) `commonMain .../protocol/WizMessageCodec.kt` | Pure codec extraction if needed |

### Files to Modify
| File | Changes |
|------|---------|
| `composeApp/build.gradle.kts` | commonTest deps (kotlin-test, coroutines-test) |
| `gradle/libs.versions.toml` | coroutines-test coordinate if absent |
| (maybe) `protocol/BulbousProtocol.kt` | Delegate parsing to codec (pure move) |

### Tests
The item IS tests. Gate: `./gradlew.bat :composeApp:jvmTest` green + both compile targets.

---

## Work Item: introduce-koin-single-repository (item 2 of 6)

Based on approved design doc: `.specs-fire/intents/architecture-detox/work-items/introduce-koin-single-repository-design.md` (checkpoint 1 approved via full-auto policy).

### Approach
Per design doc: Koin core+android deps; commonMain appModule (protocol bound to 3 interfaces, persistence adapter, repository single, viewmodel factories) + platform storage modules; startKoin in BulbousApplication.onCreate and jvmMain main(); migrate 5 Android framework consumers via KoinComponent; delete BulbousApplication.instance global, ViewModel fallback ctor param default, repository legacy secondary ctor; shared initializeApp() bootstrap (Android's persist→refresh→discover order canonical); debug single-instance guard.

### Files to Create
di/AppModule.kt (commonMain), di/PlatformModule.android.kt, di/PlatformModule.jvm.kt

### Files to Modify
libs.versions.toml, composeApp/build.gradle.kts, BulbousApplication.kt, jvmMain/main.kt, BulbViewModel.kt, BulbRepository.kt, BulbousTileService.kt, BulbousControlsService.kt, widget/ToggleBulbAction.kt, widget/WidgetUpdater.kt, widget/RefreshAction.kt, BulbousTray.kt (as needed), App.kt (viewmodel wiring)

### Tests
Existing 40 must stay green (fakes inject via ctor — unaffected by Koin). Gate: jvmTest + compileDebugKotlin + compileKotlinJvm.

---

## Work Item: bulb-entity-model-cleanup (item 3 of 6)

### Approach
Add `WizBulb.isGroup` computed property + GROUP_MAC_PREFIX constant + `physical()`/`groups()` list extensions; replace all `startsWith("group_")` magic (15+ sites). Rename model FILES to match classes (git mv). Persisted keys/serialized names untouched. Gate: 40 tests + both compiles.

### Files to Modify
model/BulbousBulb.kt→WizBulb.kt, model/BulbousError.kt→WizError.kt, model/BulbousMessages.kt→WizMessages.kt (renames); BulbRepository.kt, BulbViewModel.kt, BulbousTileService.kt, BulbousControlsService.kt, widget files (call sites); jvmMain FileBulbStorage.kt naming disposition.

---

## Work Item: repository-decomposition (item 4 of 6)

Based on approved design doc: `repository-decomposition-design.md` (checkpoint 1 via full-auto policy).

### Approach
Per design doc: pilot-migrate toggleBulb to new `withOptimisticUpdate` + `runCatchingCancellable` helpers, then migrate remaining 6 control methods + `applyToGroupOrBulb` fanout; extract HomeAutoSwitcher (Wi-Fi loop + backoff, start/stop lifecycle — also fixes the runTest hang the harness works around); delete ViewModel duplicate post-control refresh; collapse CommonErrorHandler; constants for semaphores; stale mesh comments out. Target ≤550 lines. Extend tests for fanout/rollback/auto-switcher.

### Files to Create
repository/HomeAutoSwitcher.kt, repository/GroupCommandFanout.kt (or private helper)

### Files to Modify
BulbRepository.kt (major), BulbViewModel.kt (delete schedulePostControlRefresh + pendingRefreshJobs, while(isActive) fix), util/CommonErrorHandler.kt, model/BulbousConstants.kt, protocol/BulbousProtocol.kt (constant), commonTest extensions

### Tests
Existing 40 green throughout (behavior-preserving gate) + new tests for HomeAutoSwitcher (fake WifiManager) and helper edge cases.

---

## Work Item: viewmodel-slimdown (item 5 of 6)

### Approach
Extract DiscoveryController (discovery/onboarding flows) + HomeGroupManager delegation (home/group CRUD — note: repository now HAS a HomeGroupManager collaborator; ViewModel extraction delegates to repository surface, naming must not collide) from BulbViewModel (879→~450 lines). Facade pattern: same exposed StateFlows/methods so screens compile with mechanical changes at most. Fix flashBulb unsafe cast. Koin factories for new controllers.

### Files to Create
viewmodel/DiscoveryController.kt, viewmodel/HomeGroupController.kt (name avoids repository.HomeGroupManager collision)

### Files to Modify
viewmodel/BulbViewModel.kt (delegation), repository surface if flashBulb capability needs exposing, di/AppModule.kt (factories)

### Tests
55 existing green; both compiles.

---

## Work Item: android-integration-facade (item 6 of 6)

### Approach
commonMain BulbActionsFacade (visible-entity filtering + toggle + awaitReady in ONE place) consumed by tile/controls/widget; hardcoded EN strings in tile/controls → Android string resources + values-es; FlowAdapters (~40 lines hand-rolled) → kotlinx-coroutines-jdk9 asPublisher.

### Files to Create
repository/BulbActionsFacade.kt; androidMain res values-es additions

### Files to Modify
BulbousTileService.kt, BulbousControlsService.kt, widget/ToggleBulbAction.kt, widget/WidgetUpdater.kt, di/AppModule.kt, libs.versions.toml (+jdk9 artifact), androidMain strings.xml
