---
run: run-wiz-v3-jetpackcompose-021
work_item: redesign-dialogs-glassmorphism
intent: one-ui-redesign
mode: confirm
checkpoint: awaiting_approval
approved_at: null
---

# Implementation Plan: Redesign Dialogs with Frosted Glassmorphism

## Approach

1.  **Glassmorphism Settings Toggle:** Extend `BulbStorage` interface and platform implementations (Android `SharedPreferences`, Desktop `java.util.prefs.Preferences`) to store a user-configurable boolean `isGlassmorphismEnabled` (default: true).
2.  **Shared Repository Updates:** Provide a `Flow<Boolean>` from `BulbStorage` through `BulbRepository` up to the ViewModels, so that any UI element can reactively read whether glassmorphism is enabled.
3.  **OneUiDialog Component:** Create a reusable `OneUiDialog` composable that applies:
    *   24dp (`MaterialTheme.shapes.extraLarge`) rounded corners.
    *   A 1dp border (white/black depending on theme).
    *   A background that checks `isGlassmorphismEnabled`. If enabled, it applies a semi-transparent overlay and a `blur(20.dp)` modifier (with proper compatibility fallback handling for Android versioning/performance if needed, though basic Compose `Modifier.blur` should suffice for the content behind it in the dialog tree).
    *   Horizontal button arrangement with a vertical divider.
4.  **Refactor Existing Dialogs:** Update `RenameDialog` (and any other alert dialogs) to use `OneUiDialog`.

## Files to Create

| File | Purpose |
|------|---------|
| `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/components/OneUiDialog.kt` | Reusable One UI 8.5 dialog container. |

## Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbStorage.kt` | Add `isGlassmorphismEnabled` flow/property. |
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/platform/BulbStorageAndroid.kt` | Implement setting in SharedPreferences. |
| `composeApp/src/desktopMain/kotlin/com/rtapps/bulbous/platform/BulbStorageDesktop.kt` | Implement setting in Preferences. |
| `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt` | Expose glassmorphism flow from storage. |
| `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/components/RenameDialog.kt` | Migrate to use `OneUiDialog`. |

## Tests

| Test File | Coverage |
|-----------|----------|
| (none) | Visual styling changes. Compile test required across platforms. |

---
*Plan awaiting approval.*
