---
run: run-wiz-v3-jetpackcompose-008
work_item: glance-widget-theme-integration
intent: android-native-stack-audit
mode: autopilot
checkpoint: none
approved_at: 2026-05-15T18:51:26Z
---

# Implementation Plan: Widget Theme Integration and Audit

## Approach

Refactor the `BulbousWidget` to use `GlanceTheme` for consistent styling and support for system theme changes (Dark/Light mode). I will also audit the `WidgetUpdater` and widget actions to ensure reliable and efficient updates across all widget instances.

## Files to Create

| File | Purpose |
|------|---------|
| (none) | |

## Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/widget/BulbousWidget.kt` | Refactor to use `GlanceTheme` tokens and audit styling. |
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/widget/ToggleBulbAction.kt` | Ensure it triggers a full widget refresh correctly. |

## Technical Details

- Use `GlanceTheme.colors` to map app colors to the widget.
- Verify that `BulbousWidget().update()` is called on `Dispatchers.Main` or appropriate context if needed, though Glance handles this.
- Audit the `debounce` logic in `WidgetUpdater` to balance responsiveness and battery life.

---
*Plan approved at checkpoint. Execution follows.*
