---
run: run-wiz-v3-jetpackcompose-016
work_item: device-controls-group-support
intent: android-group-controls-revamp
mode: validate
checkpoint: plan
approved_at: null
---

# Implementation Plan: Add Group Support to Device Controls

Based on approved design document: [.specs-fire/intents/android-group-controls-revamp/work-items/device-controls-group-support-design.md](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/.specs-fire/intents/android-group-controls-revamp/work-items/device-controls-group-support-design.md)

## Approach

Refactor `BulbousControlsService` to support group controls and provide clear visual distinctions on the Android Device Controls panel.

1. **Stateless Control Subtitles (`createPublisherForAllAvailable`)**:
   - For groups (`mac` starting with `"group_"`), set the control subtitle to `"Bulb Group"`.
   - For individual bulbs, keep the subtitle as the bulb's IP address.

2. **Stateful Control Subtitles (`createPublisherFor`)**:
   - For groups:
     - If the group is ON, set the subtitle to `"Group | On (<Dimming>%)"`.
     - If the group is OFF, set the subtitle to `"Group | Off"`.
   - For individual bulbs:
     - If the bulb is ON, set the subtitle to `"On | <Dimming>%"`.
     - If the bulb is OFF, set the subtitle to `"Off"`.

3. **Verify actions**:
   - Ensure `performControlAction` successfully maps:
     - `BooleanAction` to `repository.toggleBulb(controlId)`
     - `FloatAction` to `repository.setBrightness(controlId, dimming)`
   - Verify that these calls correctly update all underlying bulbs simultaneously for groups.

## Files to Create

| File | Purpose |
|------|---------|
| (none) | |

## Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/controls/BulbousControlsService.kt` | Update subtitle logic for stateless and stateful control publishers. |

## Tests

Device Controls service requires Android System UI context. No automated tests exist for this component. Verification will be done via compilation verification and manual testing.

---
*Plan submitted for review.*
