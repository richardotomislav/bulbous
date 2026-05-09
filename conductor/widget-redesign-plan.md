# Widget Redesign Implementation Plan

## Objective
Upgrade the existing `BulbousWidget` to be fully resizable, adaptive, and visually aligned with modern Android 12+ styling. The widget will seamlessly transition between a scrollable list and a grid layout depending on how the user resizes it on their home screen.

## Scope & Impact
- **`bulbous_widget_info.xml`**: Add properties to enable free resizing (`minResizeWidth`, `minResizeHeight`, `targetCellWidth`, `targetCellHeight`).
- **`BulbousWidget.kt`**: 
  - Update to use Glance's `SizeMode.Responsive` or `SizeMode.Exact` to react to size changes.
  - Implement `LazyColumn` for scrollable list views (removing the hardcoded 5-bulb limit).
  - Implement `LazyVerticalGrid` (or equivalent adaptive layout) for wide widget sizes to display bulbs as compact tiles.
  - Enhance styling with Android 12+ dynamic theming, better rounded corners, and spacing.

## Proposed Solution & Implementation Steps

### Phase 1: Widget Configuration & Manifest Update
1. Update `composeApp/src/androidMain/res/xml/bulbous_widget_info.xml` to include:
   - `android:minResizeWidth="50dp"`
   - `android:minResizeHeight="50dp"`
   - `android:targetCellWidth="3"`
   - `android:targetCellHeight="2"`
   - `android:widgetCategory="home_screen"`

### Phase 2: Adaptive Layout Implementation (`BulbousWidget.kt`)
1. **Define Size Modes**: Set `override val sizeMode = SizeMode.Exact` (or `Responsive` with predefined breakpoints) in the `BulbousWidget` class.
2. **Layout Routing**: In the `provideContent` block, read `LocalSize.current`.
   - If `size.width > 250.dp` AND `size.width > size.height`: Route to `BulbGridLayout`.
   - Otherwise: Route to `BulbListLayout`.
3. **BulbListLayout**: A `LazyColumn` displaying full rows (Status indicator, Name, Brightness, Toggle Button). Allows infinite scrolling for users with many bulbs.
4. **BulbGridLayout**: A `LazyVerticalGrid` (or nested `Column`/`Row` if `LazyVerticalGrid` has constraints) displaying compact tiles. Each tile shows the bulb name, state, and acts as a clickable toggle.
5. **Modern Styling**: Utilize `GlanceTheme` to inherit dynamic colors and ensure cards use consistent rounded corners (e.g., `cornerRadius(16.dp)`).

### Phase 3: Validation & Edge Cases
1. Ensure the "Empty State" (No bulbs discovered) centers properly regardless of the widget's dimensions.
2. Verify that interacting with a bulb in either layout properly invokes the `ToggleBulbAction` and triggers a localized widget refresh.

## Verification
- Deploy the app to the Android emulator/device.
- Add the widget to the home screen.
- Resize the widget horizontally and vertically, confirming the UI gracefully switches between List and Grid layouts.
- Scroll the list to ensure all discovered bulbs are accessible.
- Tap a bulb in both layout modes to verify the action fires correctly.
