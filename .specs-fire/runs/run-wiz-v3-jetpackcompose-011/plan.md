---
run: run-wiz-v3-jetpackcompose-011
work_item: fix-invalid-vector-colors
intent: android-crash-startup-fix
mode: autopilot
checkpoint: none
approved_at: null
---

# Implementation Plan: Fix Invalid Vector Color Values

## Approach

The plan is to systematically replace the invalid `currentColor` attribute value with the standard hex color `#FF000000` (black) in all identified vector drawable resources. This will resolve the `IllegalArgumentException` on Android during the resource parsing phase. Since these icons are tinted dynamically in the Compose UI, the specific hex value used in the XML is immaterial as long as it's a valid hex string.

## Files to Create

| File | Purpose |
|------|---------|
| (none) | |

## Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/commonMain/composeResources/drawable/ic_bulb_standard.xml` | Replace `currentColor` with `#FF000000` |
| `composeApp/src/commonMain/composeResources/drawable/ic_bulb_ceiling.xml` | Replace `currentColor` with `#FF000000` |
| `composeApp/src/commonMain/composeResources/drawable/ic_bulb_floor.xml` | Replace `currentColor` with `#FF000000` |
| `composeApp/src/commonMain/composeResources/drawable/ic_bulb_desk.xml` | Replace `currentColor` with `#FF000000` |
| `composeApp/src/commonMain/composeResources/drawable/ic_bulb_wall.xml` | Replace `currentColor` with `#FF000000` |
| `composeApp/src/commonMain/composeResources/drawable/ic_bulb_strip.xml` | Replace `currentColor` with `#FF000000` |

## Technical Details

We will use `replace_file_content` for each file to ensure precision. The change is simple and low-risk.

---
*Plan approved at checkpoint. Execution follows.*
