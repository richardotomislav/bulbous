---
run: run-wiz-v3-jetpackcompose-024
scope: batch
---

# Review Report: Run 024

## Work Item: protocol-test-harness

Reviewer agent on production-code delta (WizMessageCodec.kt new, BulbousProtocol.kt rewired, gradle test deps):
- **No issues.** Extraction verified behavior-preserving: builders/parsers/guards moved verbatim, identical null-handling and defaults, exception behavior unchanged, socket/retry/timeout/logging control flow untouched, no visibility breaks, no leftover duplicate parsing, test deps isolated in commonTest block.
- No fixes required.

---

## Work Item: introduce-koin-single-repository

Reviewer findings (1 "critical", 1 question, 2 risks, 1 nit) and dispositions:
- **[NO CHANGE] Widget inject-before-startKoin "critical"** — rejected: Android framework guarantees Application.onCreate runs before ANY component (receiver/service/provider-except-ContentProvider) in the process; `by inject()` is a lazy delegate resolving at first access inside provideGlance (WorkManager-driven, long after onCreate). No custom ContentProviders touch Koin. Documented instead of guarded.
- **[FIXED] ThemeViewModel wiring asymmetry** — Android used App()'s default `remember{}` construction while desktop resolved via Koin. MainActivity now resolves ThemeViewModel from Koin and passes it — one wiring path both platforms. Gates re-run green.
- **[NO CHANGE] HapticFeedback object `by inject()` "class-load init"** — factually wrong: Koin inject() delegate is Lazy; resolves on first property access, not class load.
- **[NO CHANGE] WifiManager constructed in repository field** — repository itself is Koin-constructed post-startKoin; ordering safe. Accepted as-is; decomposition item restructures this area anyway.
- **[NO CHANGE] Log-only instance guard** — intentional per design (tests construct repositories freely).

---

## Work Item: bulb-entity-model-cleanup

Orchestrator spot-check review (mechanical, test-covered change): grep-verified single remaining prefix literal (the constant), renamed files present, group fanout/toggle paths covered by existing 13 repository tests. No findings.

---

## Work Item: repository-decomposition

Reviewer (concurrency-focused) + orchestrator triage:
- **[FIXED — DEADLOCK] DiscoveryCoordinator.discoverByMac** — reviewer flagged network-call-under-lock; orchestrator follow-up found it worse: the `addBulb` callback locks the SAME non-reentrant mutex → guaranteed deadlock on every successful by-MAC discovery. Lock removed (network needs none; addBulb locks internally); regression test added that hangs if the pattern returns. 55/55 green after fix.
- **[NO CHANGE] "Persistence I/O under lock" (BulbRefresher, HomeGroupManager)** — disproven: BulbStoragePersistenceAdapter is a debounced in-memory cache; saveAllBulbs/saveSettings only set StateFlow values (disk write happens 1s later on adapter's own scope). Not blocking I/O.
- **[NO CHANGE] "Untracked async refresh leaks past close()"** — disproven: refreshes launch in repositoryScope; `close()` cancels that scope.
- **[ACCEPTED] withOptimisticUpdate rollback-clobbers-concurrent-write window** — inherent to optimistic pattern without per-bulb versioning; documented in code comment; UI-driven writes to the same bulb within a failed-command window are rare and self-correct on next 300ms poll.
- Reviewer confirmed safe: mutex discipline in all collaborators, inline runCatchingCancellable, aggregation semantics, HomeAutoSwitcher lifecycle, scheduleResponsivePoll on all success paths, ViewModel deletion clean.

---

## Work Item: viewmodel-slimdown

Orchestrator review (pure-delegation refactor, zero screen-surface changes, green gates): controllers close over viewModelScope + error-callback — acceptable ownership (die with ViewModel); flashBulb path now typed end-to-end with localized error surfacing; inline-construction deviation from Koin registration justified (scope ownership). No findings.

---

## Work Item: android-integration-facade

Orchestrator review (facade covered by 6 new unit tests; asPublisher replacement removes hand-rolled reactive glue previously flagged in audit): facade kept deliberately narrow — repository access for non-toggle concerns remains direct, correct call. Widget hardcoded-string leftovers deferred to localization item. Debris file deleted. No blocking findings.
