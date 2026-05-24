---
run: run-wiz-v3-jetpackcompose-015
work_item: glance-widget-group-support
intent: android-group-controls-revamp
mode: confirm
checkpoint: plan
approved_at: null
---

# Implementation Plan: Update Quick Settings TileService for Groups

## Approach

Refactor `BulbousTileService` to support group controls and prevent double-counting when rendering the tile's state and subtitle.

1. **State Counts Polish**: 
   - Modify `updateTileState()` to calculate `onCount` and `totalCount` using ONLY physical bulbs (filtering out virtual bulbs whose MAC addresses start with `group_`).
   - This ensures the tile subtitle (e.g., "1/2 on") doesn't double-count devices belonging to groups.

2. **Enumeration Dialog**:
   - In `onClick()`, if the device is unlocked and multiple controllable entities exist (groups and/or bulbs), show a native Android `AlertDialog` to enumerate all options.
   - List options clearly:
     - "All Bulbs" (with action context)
     - "Group: <GroupName> (On/Off)" for each bulb group
     - "Bulb: <BulbName> (On/Off)" for each individual bulb
   - If the user selects an option, invoke the appropriate repository action:
     - "All Bulbs": `repository.toggleAll()`
     - Group/Bulb: `repository.toggleBulb(mac)`
   - Auto-dismiss the dialog after selection and trigger a UI update.

3. **Fallback Actions**:
   - If there is only one group or bulb in total, toggle it directly on tile click without showing a dialog.
   - If the device is locked (checked via `isLocked`), fall back to toggling all devices directly, as dialogs cannot be displayed on the lock screen.

## Files to Create

| File | Purpose |
|------|---------|
| (none) | |

## Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/tile/BulbousTileService.kt` | Implement target counting, show native selection dialog on click, handle toggle actions. |

---

# Implementation Plan: Update Glance Widget to Display Groups

## Approach

Refactor `BulbousWidget` to visually distinguish groups from single bulbs and to prevent double-counting.

1. **Sort List & Grid**:
   - Sort the list/grid of controllable entities in `BulbousWidgetContent` so that all Groups (virtual bulbs whose MAC starts with `group_`) appear at the top of the list, followed by physical bulbs.
   - This makes the home screen widget feel structured and prioritizes group-level control.

2. **Prevent Double-Counting in Header**:
   - Modify the header ON/OFF status text (e.g. "X/Y ON") to count only physical/single bulbs, avoiding double-counting virtual group bulbs.

3. **Differentiate visually**:
   - For `BulbRow`:
     - If the MAC starts with `group_`, display the subtitle as "Group | On" or "Group | Off" instead of dimming/bulb off status.
     - In compact mode, append " (Group)" to the display name (e.g. "Living Room (Group)") to clearly identify it.
   - For `BulbTile`:
     - If the MAC starts with `group_`, display the subtitle as "Group - On" or "Group - Off" instead of dimming/OFF status.
     - Append " (Group)" to the display name or label it clearly.

## Files to Create

| File | Purpose |
|------|---------|
| (none) | |

## Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/widget/BulbousWidget.kt` | Implement sorting of groups first, prevent double-counting in header, add visual suffixes/subtitles for groups in lists and grids. |

## Tests

Glance widget relies on the Android launcher/app widget host. No automated test suite exists for this component. Visual verification will be done manually on an emulator/device.

---
*Plan submitted for review.*
