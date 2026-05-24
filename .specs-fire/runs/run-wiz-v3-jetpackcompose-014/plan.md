---
run: run-wiz-v3-jetpackcompose-014
work_item: filter-hidden-bulbs
intent: fix-hidden-bulb-leaks
mode: confirm
checkpoint: plan
approved_at: null
---

# Implementation Plan: Filter hidden bulbs across all platform integrations and global actions

## Approach

Filter hidden bulbs out of all platform integration menus, widgets, tiles, and device controls, and exclude them from global actions in the repository.

## Files to Create

| File | Purpose |
|------|---------|
| (none) | |

## Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt` | Exclude hidden bulbs from `toggleAll` and global setters (`setGlobalBrightness`, etc.). |
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/widget/BulbousWidget.kt` | Filter the bulbs list to only include non-hidden bulbs in `provideGlance()`. |
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/controls/BulbousControlsService.kt` | Exclude hidden bulbs when building stateless controls in `createPublisherForAllAvailable()`. |
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/tile/BulbousTileService.kt` | Exclude hidden bulbs and focus on the active home in `updateTileState()`. |
| `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/BulbousTray.kt` | Collect `viewModel.homeFilteredBulbs` instead of `viewModel.bulbs` for the system tray menu. |

## Tests

| Test File | Coverage |
|-----------|----------|
| (none) | We will use manual verification and compilation checks since the project doesn't have an active automated testing suite. |

## Technical Details

We will verify correct filtering by checking compilation, running the desktop app tray, and performing manual reviews of the changed code parts.

---
*Plan approved at checkpoint. Execution follows.*
