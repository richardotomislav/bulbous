---
run: run-wiz-v3-jetpackcompose-024
work_item: protocol-test-harness, introduce-koin-single-repository, bulb-entity-model-cleanup, repository-decomposition, viewmodel-slimdown, android-integration-facade
intent: architecture-detox
generated: 2026-07-06T00:05:00Z
mode: batch (2× validate, 3× confirm, 1× — full-auto policy; design docs = checkpoint 1)
---

# Implementation Walkthrough: Run 024 — Architecture Detox

## Summary

The structural tech-debt intent, complete. Repo went from zero tests to a 61-test harness; from three independently-wired `BulbRepository` instances to one Koin-managed singleton; from a 1102-line repository god class and 808-line ViewModel to a 548-line orchestrator + focused collaborators and a 429-line delegating ViewModel; from triple-maintained tile/controls/widget toggle logic to one tested facade. Review passes caught and fixed one guaranteed deadlock and pinned it with a regression test.

## Structure Overview

Six dependency-ordered items, each implemented by a Sonnet agent, gated on `jvmTest` + both compile targets, reviewed (agent reviewers for the 3 risky items, orchestrator review for mechanical ones).

## Files Changed

### Created
| File | Purpose |
|------|---------|
| `commonTest/` (5 files, 61 tests) | WizMessageCodecTest 27, BulbRepositoryTest 20, HomeAutoSwitcherTest 8, BulbActionsFacadeTest 6; hand-rolled fakes |
| `protocol/WizMessageCodec.kt` | Pure request/response codec (verbatim extraction, reviewer-verified) |
| `di/AppModule.kt` + platform modules | Koin 4.1.1 graph + shared `initializeApp()` bootstrap |
| `repository/HomeAutoSwitcher.kt` | Wi-Fi polling loop w/ exponential backoff (20s→5min), start/stop lifecycle |
| `repository/BulbActionsFacade.kt` | ONE place for visible-entity filtering + toggles (tile/controls/widget) |
| `repository/` 6 collaborators | GlobalActionExecutor, HomeGroupManager, DiscoveryCoordinator, BulbCrudOperations, BulbRefresher, GroupVirtualBulb |
| `viewmodel/DiscoveryController.kt`, `HomeGroupController.kt` | ViewModel decomposition (delegation, zero screen changes) |
| `androidMain/res/values-es/strings.xml` | Spanish service strings (15 keys, new file) |

### Modified (highlights)
| File | Changes |
|------|---------|
| `BulbRepository.kt` | 1102→548 lines; `withOptimisticUpdate` single-lock snapshot/rollback (TOCTOU fix); `applyToGroupOrBulb` fanout (7 copies→1); `runCatchingCancellable`; typed `flashBulb` |
| `BulbViewModel.kt` | 808→429; duplicate 1500ms post-control refresh + unsynchronized job map DELETED (repo's 300ms poll sole owner) |
| `BulbousApplication.kt`, `main.kt` | startKoin; `instance` global DELETED; shared bootstrap (desktop now runs full persist→refresh→discover) |
| tile/controls/widget | Koin injection; facade; localized; FlowAdapters→`asPublisher` (subscription-scope leak fixed) |
| model | `WizBulb.isGroup` + `physical()`/`groups()` replace 24 `"group_"` magic sites; file/class names aligned (git mv) |

## Key Implementation Details

### 1. Deadlock found and fixed in review
`DiscoveryCoordinator.discoverByMac` held the repository mutex while invoking the `addBulb` callback — which locks the same non-reentrant mutex. Every successful by-MAC discovery would have hung the repository. Lock removed (network I/O never needs it; addBulb locks internally); regression test added that hangs loudly if the pattern returns.

### 2. Reviewer triage discipline
Agent reviewers produced 10 findings across the run; orchestrator verified each against code before acting: 3 fixed (deadlock, ThemeViewModel wiring asymmetry, and in run 023 the XSS), 4 disproven with evidence (debounced persistence ≠ disk I/O under lock; `repositoryScope.cancel()` covers spawned jobs; Koin `by inject()` is lazy; Application.onCreate ordering is a framework guarantee), 3 accepted as documented tradeoffs.

### 3. Test-first refactor ordering paid off
Harness landed before the refactors; every decomposition step gated on green. The harness itself surfaced the Wi-Fi-loop scheduler hang that shaped `HomeAutoSwitcher`'s start/stop design.

## Decisions Made

| Decision | Choice | Rationale |
|----------|--------|-----------|
| Koin binding style | 3 explicit typed singles for protocol interfaces | Koin 4.1.1 DSL wouldn't chain multi-bind cleanly; same semantics |
| ViewModel controllers | Constructed inline, not Koin factories | They need viewModelScope + ViewModel-owned state; DI would add indirection |
| Facade scope | Narrow (filter+toggle only) | Repository stays direct for isInitialized/discover/setBrightness — no facade bloat |
| optimistic-rollback race window | Accepted, documented | Needs per-bulb versioning to eliminate; self-corrects via 300ms poll |

## Deviations from Plan

6 extra repository collaborators beyond design doc's 2 (needed for ≤550-line budget; documented in design doc). `GroupCommandFanout` kept as inline helper. All other deviations noted per-item in test-report.md.

## Dependencies Added

| Package | Why |
|---------|-----|
| `io.insert-koin:koin-core` / `koin-android` 4.1.1 | DI |
| `kotlinx-coroutines-test` 1.10.2 | Test harness |
| `kotlinx-coroutines-jdk9` 1.10.2 | Flow→Publisher for Device Controls |

## How to Verify

1. **Full gate**
   ```bash
   ./gradlew.bat :composeApp:jvmTest :composeApp:compileDebugKotlin :composeApp:compileKotlinJvm
   ```
   Expected: BUILD SUCCESSFUL, 61/61 tests

2. **On-device smoke (DEFERRED — needs your device)**: Quick Settings tile toggle, Device Controls panel (groups + bulbs listed, toggles work), home-screen widget toggle, Spanish locale shows translated tile dialog, desktop tray works, app startup discovers bulbs.

## Test Coverage

- Tests: 0 → 61 (all green)
- Status: compile + unit verified; device smoke pending user hardware

## Ready for Review

- [x] All acceptance criteria met (device smoke flagged as deferred)
- [x] Tests passing
- [x] No critical issues (deadlock fixed pre-merge)
- [x] Documentation updated (standards intact, TODO.md current, design docs annotated)
- [x] Developer notes captured

## Developer Notes

Run on real hardware before trusting tile/controls/widget behavior — everything is unit-verified but the Android services path had the most churn (Koin + facade + asPublisher). Known accepted gap: BulbousWidget row strings still hardcoded EN — covered by complete-spanish-localization in Run 4.

---
*Generated by specs.md - fabriqa.ai FIRE Flow Run run-wiz-v3-jetpackcompose-024*
