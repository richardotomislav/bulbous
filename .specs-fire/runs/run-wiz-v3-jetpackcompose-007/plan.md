# Implementation Plan: Deep Audit and Polish Sweep (run-007)

This run aims to resolve technical debt in platform services, improve repository responsiveness through optimistic updates, and ensure persistence reliability.

## User Review Required

> [!IMPORTANT]
> This plan introduces **Optimistic Updates** in `BulbRepository.kt`. This means the UI will reflect state changes (on/off, brightness) immediately, before the network command finishes. If the command fails, the UI will revert. This is a significant behavioral change but improves perceived performance.

## Proposed Changes

### Android Platform Services

#### [MODIFY] [BulbousTileService.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/androidMain/kotlin/com/rtapps/bulbous/tile/BulbousTileService.kt)
- Fix character encoding pollution (broken em-dash).
- Refine discovery logic to avoid redundant calls if a discovery is already in progress.
- Log failures of `toggleAll()` to the tile subtitle if possible.

#### [MODIFY] [BulbousControlsService.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/androidMain/kotlin/com/rtapps/bulbous/controls/BulbousControlsService.kt)
- Improve reactive stream compliance in `toFlowPublisher`.
- Ensure snappy feedback by checking if optimistic updates in the repository are triggered.

---

### Shared Repository (commonMain)

#### [MODIFY] [BulbRepository.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt)
- Refactor `toggleBulb` to be optimistic: update local state first, then send command, revert on failure.
- Refactor `setBrightness` to be optimistic.
- Refactor `setTemperature` and `setColor` to be optimistic.

---

### Persistence Layer

#### [MODIFY] [BulbStorage.android.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/androidMain/kotlin/com/rtapps/bulbous/repository/core/BulbStorage.android.kt)
- Ensure all `prefs.edit` calls are appropriately handled (use `apply()` for non-critical, consider `commit()` for critical if needed, though `apply()` is generally preferred in CMP).
- Add error logging for serialization failures.

## Verification Plan

### Automated Tests
- Verify compilation of `androidMain` and `commonMain`.
- Use `ls` and `grep` to verify character fixes.

### Manual Verification
- User to verify Quick Settings Tile behavior and responsiveness.
- User to verify Device Controls slider snappiness.
