---
run: run-wiz-v3-jetpackcompose-009
work_item: string-migration-sweep
intent: localization-and-icons
mode: autopilot
checkpoint: none
approved_at: 2026-05-15T18:59:00.000Z
---

# Implementation Plan: String Migration Sweep

## Approach

1.  **Resource Expansion**: Add all missing string resources identified during the audit to `strings.xml`. This includes error prefixes, desktop tray tooltips, and management status labels.
2.  **ViewModel Refactoring**: Update `BulbViewModel` to avoid hardcoded error strings. Instead of passing pre-formatted strings to errors, we will move towards a system where the UI handles the localization of error messages based on error types or provided resource keys.
3.  **UI Localization Sweep**:
    *   **ManageBulbsScreen**: Fix remaining hardcoded strings ("Unknown", "My Home") and correct a layout bug (duplicate list item).
    *   **Desktop (JVM)**: Localize the main window title and the system tray menu items using `stringResource` and formatted strings.
4.  **Accessibility**: Ensure all icon-only buttons have localized `contentDescription` for screen readers.

## Files to Create

| File | Purpose |
|------|---------|
| (none) | |

## Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/commonMain/composeResources/values/strings.xml` | Add missing resources for errors, desktop UI, and management status. |
| `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt` | Replace hardcoded error strings with resource-based messaging. |
| `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/screens/ManageBulbsScreen.kt` | Fix hardcoded strings, layout bug, and add content descriptions. |
| `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/main.kt` | Localize window title. |
| `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/BulbousTray.kt` | Use formatted strings for tooltip and menu items. |

## Technical Details

- Uses `org.jetbrains.compose.resources` for KMP-compatible localization.
- Formatted strings (e.g., `%1$s`) will be used to handle dynamic content in a localized way.
- Error messages in the ViewModel will now be consistent with the app's localization strategy.

---
*Plan approved at checkpoint. Execution follows.*
