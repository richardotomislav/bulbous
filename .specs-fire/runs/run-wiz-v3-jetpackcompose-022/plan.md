# Implementation Plan - run-wiz-v3-jetpackcompose-022

This plan details the implementation for:
1. Redesigning `SettingsScreen` to align with Samsung One UI 8.5 (Work Item: `redesign-settings-screen`).
2. Redesigning `BulbControlScreen` to align with Samsung One UI 8.5 (Work Item: `redesign-bulb-control-screen`).
3. Fixing the collapsing top app bar scroll transition "teleporting" jank globally.

---

## 1. Work Item: redesign-settings-screen

### Proposed Changes
- **Smooth App Bar Transition**: Integrate `LocalTextStyle.current.fontSize` check to differentiate collapsed vs. expanded states and eliminate scroll jank:
  ```kotlin
  val isCollapsed = LocalTextStyle.current.fontSize.let { it.isSp && it.value < 24f }
  ```
  Pass the static text with bold weight and padding based on `isCollapsed`.
- **Card Layout Refactoring**:
  - Replace individual Card elements with grouped lists inside a single Card.
  - Set a 16dp rounded corner shape only on the top-most and bottom-most corners of the cards.
  - Use `HorizontalDivider` with the standard theme `outline` color to separate settings rows.

---

## 2. Work Item: redesign-bulb-control-screen

### Proposed Changes
- **Smooth App Bar Transition**: Apply the same `LocalTextStyle` transition logic for the title.
- **Smooth Actions Fade**: In `actions`, instead of a binary switch for the Power settings button, continuously fade the alpha value past 50% scroll fraction:
  ```kotlin
  val collapsedFraction = scrollBehavior.state.collapsedFraction
  val powerAlpha = ((collapsedFraction - 0.5f) * 2f).coerceIn(0f, 1f)
  ```
- **Special Modes Card**: Group the "Night Light" and "Dim to Warm" switches into a single grouped settings Card container with a 1dp divider.
- **Sliders & Custom Colors**:
  - Style `HapticControlSlider` to conform to One UI 8.5 tokens (4dp height track, 24dp circular thumb with 2dp border, custom colors).
- **Scenes Card**: Show the `SceneSelectionList` inside a card container below the temperature/color cards.

---

## 3. Global Collapsing App Bar Smooth Transitions
Apply the same `LocalTextStyle` check inside the `title` Composable slot in:
- `BulbListScreen.kt`
- `ManageBulbsScreen.kt`
- `BulbControlScreen.kt`
- `SettingsScreen.kt`

---

## Verification Plan

### Automated Build Verification
- Compile the Kotlin Compose Multiplatform app: `./gradlew :composeApp:compileKotlinJvm` or equivalent JVM build check.

### Manual Verification
- Deploy to Windows Desktop: `./gradlew :composeApp:run`
- Verify that scrolling up/down on the main list, manage screen, settings screen, and bulb control screen collapses the top bar with a completely smooth crossfade without any sudden jumps or layout changes.
- Verify settings cards layout and toggle styles conform to One UI 8.5.
- Verify bulb control cards and scenes selector are functional and fully styled.
