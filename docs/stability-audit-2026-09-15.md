# Stability Audit — 2026-09-15

Full-codebase read-only audit (six parallel review passes: repository/state, network/protocol,
ViewModel+UI, Android platform, desktop+build, cross-cutting smells+tests; `jvmTest` gate run).
Every finding below has file:line evidence verified in source. This is the input for a
stabilization plan; nothing has been changed yet.

## Verdict

The codebase is not in "shambles" structurally: coroutine discipline, the exception scaffold,
DI wiring, token theming, and the repository decomposition are genuinely solid (zero
`runBlocking`/`GlobalScope`/`Thread.sleep`/`while(true)`, consistent `CancellationException`
rethrow, bounded retries, semaphore hygiene). What makes the app *feel* unstable is a small
set of root causes with wide symptom reach:

1. **The persistence layer silently loses and destroys user data** (hidden flags, renames,
   whole bulb lists).
2. **Unlocked read-modify-write races on settings** drop edits randomly.
3. **The real network stack has zero test coverage and the mock-bulb E2E harness is broken**,
   so nothing catches regressions before users do.
4. **A handful of UI-state bugs** (stacked dialogs, undebounced color drag + rollback thrash,
   error swallowing) that erode trust.

Fixing Phase 1-2 below (about a dozen targeted diffs) removes the data-loss and race classes.

---

## Phase 1 — Data loss (fix first; small, high-value diffs)

| # | Finding | Evidence | Consequence |
|---|---------|----------|-------------|
| 1.1 | `isHidden` never persisted: `StoredBulbData` has no field; both platform mappings drop it | `repository/core/BulbStorage.kt:44-61`, `BulbStorage.android.kt:70-88`, `FileBulbStorage.kt:85-103` | Every hidden bulb reappears after restart, both platforms |
| 1.2 | Desktop writes non-atomic; load errors return `emptyList()` silently, then debounced save overwrites the file | `FileBulbStorage.kt:105,140` (`writeText` in place), `:77-80` (swallow), `:106-109` ("Ignore write errors") | Crash/power-loss mid-write → corrupt JSON → app presents fresh-install state → **permanent wipe of aliases/homes/groups** with zero signal |
| 1.3 | Adapter reports failed init as `Result.success(empty)`; repo replaces state and marks initialized | `BulbStoragePersistenceAdapter.kt:44-59,79-82`, `BulbCrudOperations.kt:47-71`, `BulbRepository.kt:348-352` | Transient read failure behaves like fresh install; next save destroys good file |
| 1.4 | Two stacked 1000 ms debounce stages, no flush on close (adapter `close()` = `scope.cancel()`) | `BulbRepository.kt:547-559`, `BulbStoragePersistenceAdapter.kt:26-41,152-154` | Rename/move/hide + quit within ~2 s = change lost; explicit `saveBulbs()` calls do NOT force a write (they only update the still-debounced cache) |
| 1.5 | Desktop Exit never runs cleanup: tray Exit → `exitApplication()` = `exitProcess(0)`; the `onDispose { repository.close() }` is unreachable; no shutdown hook anywhere | `BulbousTray.kt:111-114`, `main.kt:63-74`, grep confirms no `addShutdownHook` | `repository.close()` is dead code on the only exit path; compounds 1.4 |
| 1.6 | Widget Refresh forces `forceRefresh=true` which wipes the bulb list before merge, losing metadata for bulbs that miss one broadcast, then persists immediately | `DiscoveryCoordinator.kt:47` (`if (forceRefresh) bulbs.value = emptyList()`), sole caller `widget/RefreshAction.kt:30` | Tapping widget refresh can permanently reset names/homes/hidden for offline or slow bulbs |

**Fix sketch**: add `isHidden` to `StoredBulbData` (default keeps schema compatible); temp-file +
atomic rename writes; on decode failure rename the file to `.bak`, log loudly, and return
`Result.failure` (repository must not replace state nor mark initialized on failed load);
synchronous flush in `adapter.close()`; collapse the two debounce stages into one; graceful
Exit (close server + repository, then `exitApplication`) plus a shutdown-hook backstop; make
`forceRefresh` merge instead of wipe.

## Phase 2 — Races and state correctness

| # | Finding | Evidence | Consequence |
|---|---------|----------|-------------|
| 2.1 | Settings RMW races: every `HomeGroupController` method, `ThemeViewModel`, `App.kt`, and the `HomeAutoSwitcher` callback do unlocked `settings.value.copy(...)` → last-writer-wins on the whole `AppSettings` | `HomeGroupController.kt:31-32,64-70,83-89,100-106,173-177`, `ThemeViewModel.kt:72-81`, `App.kt:108-112`, `BulbRepository.kt:49`; trigger: `ManageDialogs.kt:190-194` fires three concurrent RMWs (rename + BSSID + SSID) | 2 of 3 edits randomly lost; theme toggle can resurrect stale `activeHomeId` |
| 2.2 | `withOptimisticUpdate` rollback restores unconditionally (stale snapshot clobbers newer writes); `setTemperature`/`setColor` compute `targetDimming` outside the lock | `BulbRepository.kt:483,488`, `:247-248,264-265`; `BulbRefresher.kt:55-74` can also write pre-command state over fresh optimistic writes | Fast consecutive commands: UI/persisted state reverts to older value while bulb has newer state |
| 2.3 | Global actions write optimistic state with no rollback, no responsive poll, and flip offline bulbs too | `GlobalActionExecutor.kt:34-49,80-96,98-128` | "All off" with network down shows everything off (wrong up to 30 s), never reconciled |
| 2.4 | `updateBulbInternal`'s `_bulbs.update` lambda ignores its input and uses a captured index (safe today only because all callers hold the mutex — contract exists only as a KDoc note) | `BulbRepository.kt:143-158`, `BulbCrudOperations.kt:38` | Latent lost-update landmine for any future unlocked caller |
| 2.5 | `responsivePollJobs` map never pruned (removed bulbs' entries stay forever) | `BulbRepository.kt:375-388` | Minor unbounded growth |
| 2.6 | Widget/Controls paths skip `awaitReady()`: `provideGlance` + `ToggleBulbAction` + `performControlAction` act on the empty pre-init state | `BulbousWidget.kt:84`, `ToggleBulbAction.kt:31-38`, `BulbousControlsService.kt:132-153` | Widget tap right after process death silently does nothing; Controls action returns FAIL during init window |
| 2.7 | `WidgetUpdater.isListening` guard is not atomic (plain var, mutated from Main and IO) | `WidgetUpdater.kt:33-34,51-76` | Double subscription → every state change re-renders widgets twice |

**Fix sketch**: one atomic `updateSettings(transform)` under the repository mutex, route all
writers; CAS rollback (`if (cur == optimistic) snapshot else cur`); rollback per failed bulb in
global actions + schedule responsive polls; `awaitReady()` at the top of the three Android
surfaces; `AtomicBoolean.compareAndSet` in WidgetUpdater.

## Phase 3 — Network robustness and the broken test harness

| # | Finding | Evidence | Consequence |
|---|---------|----------|-------------|
| 3.1 | `parseBulbState` uses `jsonPrimitive.int/.boolean` which throw on JSON null / wrong types (`JsonNull` IS a `JsonPrimitive`); no clamping of ranges | `WizMessageCodec.kt:126-134,145` | One null field from quirky firmware → bulb lost in discovery or permanently shown offline; LAN is unauthenticated so any device can trigger this; `"mac":null` becomes literal bulb keyed `"null"` |
| 3.2 | **Mock bulb never echoes request `id`** — the app's id validation (correctly) discards every mock response | `tools/mock-wiz/main.go:42-47` (`wizResponse` has no ID), vs `WizMessageCodec.kt:109,151-154` and its own unit test | The documented E2E harness (`go run tools/mock-wiz/main.go`) finds 0 bulbs and times out every command — zero coverage, invites misdiagnosis |
| 3.3 | Discovery breaks on first 1.5 s quiet window (not the documented 10 s budget) and treats receive errors as clean success | `BulbousProtocol.kt:254-260` | Slow/busy bulbs silently missed; partial discovery reported as full success |
| 3.4 | JVM broadcast NIC cache stale up to 60 s after VPN/Wi-Fi switch | `UdpSocket.jvm.kt:35,46-49` | Discovery fails on the new network right when users retry |
| 3.5 | Heartbeat architecture doesn't exist: `HEARTBEAT_PORT` never bound, registration functions dead code, `registerForHeartbeats` ignores its `ip` param | `BulbousConstants.kt:9` (sole reference), `BulbousProtocol.kt:474-502` | Docs/design drift; dead code confuses maintenance |
| 3.6 | Android `getCurrentBSSID` accepts the anonymization sentinel `02:00:00:00:00:00` as a real BSSID | `WifiManager.android.kt:16-27` | BSSID home auto-switch dead on Android 8.1+; if the sentinel ever got stored as a home BSSID it matches every network |
| 3.7 | Smaller items: `isClosed` not `@Volatile` (both socket actuals); socket pool unbounded + create/close race; dead `poolScope`/`protocolScope`; `netsh` process leak + monitor held across I/O (`WifiManager.jvm.kt:61-69`); receive not interruptible by cancellation (bounded); `sendCommandSingleShot`/`DISCOVERY_ATTEMPTS` dead | `UdpSocket.android.kt:26`, `UdpSocket.jvm.kt:28`, `BaseUdpSocketPool.kt:31-52`, `BulbousProtocol.kt:355,143-207` | Noise/hangs under edge conditions; latent bugs |

## Phase 4 — UI correctness

| # | Finding | Evidence | Consequence |
|---|---------|----------|-------------|
| 4.1 | `RenameDialog` rendered by up to three simultaneously-composed tabs (TabHost keeps hidden tabs composed) | `App.kt:218-264`, `BulbListScreen.kt:138-153`, `BulbControlScreen.kt:287-300`, `ManageDialogs.kt:100-116` | Stacked duplicate dialog windows (double scrim on Android, duplicate OS windows on desktop) |
| 4.2 | ColorWheel drag calls `setColor` per pointer-move (~60-120/s) — bypasses the 100 ms debounce that brightness/temp use; rate-limiter rejects → per-command snapshot rollback thrash | `ColorWheel.kt:78-95`, `BulbViewModel.kt:283-287` | Visible color flicker/regression during drags; failures never surfaced |
| 4.3 | Slider local state keyed on the remote value (`remember(bulbDimming)`) defeats the drag guard | `BulbCard.kt:473`, `BulbListScreen.kt:390` (contrast correct pattern `BulbControlScreen.kt:91-97`) | Thumb snaps mid-drag when the debounced command lands |
| 4.4 | Errors only surfaced on the Lights tab; `setColor`/`setScene`/global setters/`refreshBulb` drop `Result` entirely; `as? WizError` maps non-typed failures to `null` error (invisible) | `BulbListScreen.kt:90-101`, `BulbViewModel.kt:283-293,246-258,361-365`, `:203,270,301,312,340,356`, `DiscoveryController.kt:75,128,148,170` | Failures invisible or stale; users see "nothing happened" |
| 4.5 | Dialogs/segmented tabs theme via `isSystemInDarkTheme()` instead of the app's effective theme, plus literal divider colors | `OneUiDialog.kt:66,114,121,141`, `OneUiSegmentedTabRow.kt:41,83` | Forced-light + dark system = unreadable dialog text |
| 4.6 | Onboarding completion flashes back to Onboarding screen (step flips before `isOnboardingCompleted` persists) | `App.kt:157-169`, `DiscoveryController.kt:226-249` | Visible wrong-screen flash on finish |
| 4.7 | Scroll-linked pill offset read in composition → whole-scaffold recomposition per scroll frame; `isAnimating` toggles blur layer on/off without hysteresis | `App.kt:203-204`, `FloatingPillNav.kt:91-107,134,177` | Scroll jank + blur flicker |
| 4.8 | `pointerInput(Unit)` captures `enabled` once in ColorWheel | `ColorWheel.kt:61-95` | Gestures stay active/inactive after enabled toggles |
| 4.9 | `flashBulb` cancellation between flash and restore leaves bulb stuck dimmed/on | `BulbRepository.kt:526-537` | Bulb left in wrong state (restore not in `NonCancellable`) |
| 4.10 | Localization gaps: scene names + scan log lines + "My Home" + version "1.0.0" hardcoded; widget/manifest strings EN-only; 2 unreferenced ES-only keys | `WizMessages.kt:73-114`, `DiscoveryController.kt:189-214`, `WizHome.kt:23`, `SettingsScreen.kt:160`, `BulbousWidget.kt` multiple | Mixed-language UI in ES |
| 4.11 | Desktop `AppBackHandler` is an empty no-op; nav state in plain `remember` lost on Android recreation | `AppBackHandler.jvm.kt:5-9`, `App.kt:103,194` | Esc does nothing on desktop; rotation resets onboarding/manage state |
| 4.12 | Haptics fire per drag frame on sliders | `BulbousSlider.kt:65-67`, `BulbCard.kt:500-502` | Vibration spam at frame rate |
| 4.13 | Log export writes to SAF on the main thread; payload cached in an Activity field (empty file restored after process death, still toasts success) | `MainActivity.kt:46-60` | Jank/ANR; silent empty export |
| 4.14 | Tile `showDialog` after suspend work can hit `BadTokenException` when the shade collapses mid-await | `BulbousTileService.kt:64-104,153-154` | Rare crash |
| 4.15 | Log file sink does synchronous I/O on the calling thread; shared `SimpleDateFormat` not thread-safe | `AppLogger.android.kt:60-76`, `AppLogger.jvm.kt:38-53` | Main-thread disk writes; interleaved lines |

## Phase 5 — Build/release confidence

- **5.1** Desktop ProGuard lacks the serialization keeps Android has (`desktop-proguard-rules.pro:1-5` vs `proguard-rules.pro:13-18`) — release-only JSON decode crash risk. Mirror the keep blocks; verify with a real `packagePortableRelease` launch.
- **5.2** jlink module list hardcoded (`build.gradle.kts:138-140`) — re-run `:composeApp:suggestRuntimeModules` after dependency changes (checklist/CI note).
- **5.3** Android release unsigned (`build.gradle.kts:88-98`) — `assembleRelease` produces an uninstallable artifact for anyone but the builder.
- **5.4** No desktop single-instance guard: two instances coexist (ephemeral ports) and clobber `bulbs.json` last-writer-wins (`main.kt`, `FileBulbStorage.kt:23-24`). Add a lock file.
- **5.5** `HttpLogServer` binds `0.0.0.0` when opted in (`HttpLogServer.jvm.kt:34`) — loopback default would be safer.
- **5.6** Desktop logs split across `~/WiZController/` and data in `~/.wiz_controller/` (not APPDATA); `mkdirs()` result ignored (`FileBulbStorage.kt:35-45`).

## Phase 6 — Test coverage that locks the fixes in

Current: 70 tests across 5 classes, 0 failures (verified via `:composeApp:jvmTest`, 2026-09-15:
codec 28, repository, facade, HomeAutoSwitcher, logs) —
but the entire real network stack, ViewModel layer, `HomeGroupManager`, `GlobalActionExecutor`
(beyond indirect toggleAll), and both storage actuals are untested; the mock bulb (the intended
E2E harness) is broken (3.2).

Priority additions, each of which would have caught a Phase 1-3 bug:
1. `FileBulbStorage` round-trip + corrupted-file test (fails today: proves 1.2) + `isHidden` round-trip (fails today: 1.1).
2. Persistence flush-on-close test: mutate → close → reopen (fails today: 1.4).
3. Settings concurrency test: interleaved `renameHome`/`updateHomeBssid`/`updateSsid` under a single-threaded dispatcher (fails today: 2.1).
4. Codec hardening tests: null/wrong-typed fields, out-of-range clamps, `"mac":null` (fails today: 3.1).
5. Discovery merge test with a bulb that misses the broadcast (fails today under forceRefresh: 1.6).
6. Fix mock bulb id echo → scripted E2E smoke on desktop (discovery → toggle → brightness) run via `:composeApp:jvmTest`-adjacent harness or a Gradle-connected smoke task.
7. Optimistic CAS rollback test: two overlapping `setBrightness`, first fails slowly (fails today: 2.2).

## What is actually solid — do not churn

Verified healthy (keep as-is): `withOptimisticUpdate` single-lock TOCTOU closure and
`applyToGroupOrBulb` fanout; lock discipline (no network I/O under the mutex, no reentrancy);
`close()` propagation design; responsive-poll per-MAC debounce; request/response id validation
(collision-free counter); rate-limit-before-encode; semaphore hygiene (`withPermit` everywhere);
socket checkout/return in `finally`; receive-buffer copy-out (no overwrite race); cancellation
rethrow discipline; ColorWheel rasterization; CollapsingHeader draw-phase reads; duplicate-key
crash fix; token theming + OneUiDialog adoption; manifest permission minimalism; Controls
publisher via `asPublisher` on serviceScope; widget lifecycle gating; Koin single-repository
wiring; Android proguard rules reasoning.

## Suggested execution order

1. Phase 1 entirely (one PR-sized batch; user-visible trust restored: nothing disappears anymore).
2. Phase 2.1 + 2.2 + 2.6 (the races users notice) — with the Phase 6 tests written alongside.
3. Phase 3.1 + 3.2 (codec hardening + mock bulb) — unlocks everything else verifiable.
4. Phases 2.3-2.7, 3.3-3.7 as a second network/state batch.
5. Phase 4 in two batches (dialog/error/debounce cluster first, polish second).
6. Phase 5 + remaining Phase 6 as release hardening.

On-device items (flagged, no device attached): Controls panel timing, widget transient states,
sentinel-BSSID behavior per OEM, tile dialog crash repro, release APK 8-surface matrix,
`generateBaselineProfile` — all previously tracked as pending in TODO.md.
