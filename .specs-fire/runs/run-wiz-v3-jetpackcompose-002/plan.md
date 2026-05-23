# Implementation Plan - Implement Official App Icon

This plan covers the wide run for intent `implement-app-icon`.

## Work Items in this Run
1. `prepare-icon-assets` (confirm)
2. `android-icon-implementation` (autopilot)
3. `desktop-icon-implementation` (autopilot)

---

## 1. Prepare Icon Assets
**Goal**: Create high-quality, transparent, and layered assets from the mockup.

### Proposed Changes
#### [NEW] Assets in `composeApp/src/commonMain/composeResources/drawable/`
- `ic_launcher_foreground.png`: Transparent bulb and waves.
- `ic_launcher_background.png`: Gradient background.
- `app_icon_master.png`: Full combined icon (for Desktop and legacy uses).

### Methodology
- Use `generate_image` tool with the user-provided mockup as reference to create a "cleaned up" version with transparency.
- Ensure the foreground design fits within the 66% "safe zone" of the standard icon area to allow for parallax and scaling in adaptive icons.

---

## 2. Android Icon Implementation
**Goal**: Set up Android Adaptive Icon system.

### Proposed Changes
#### [MODIFY] [AndroidManifest.xml](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/androidMain/AndroidManifest.xml)
- Update `android:icon` and `android:roundIcon` references.

#### [NEW] Android Resources
- `composeApp/src/androidMain/res/mipmap-anydpi-v26/ic_launcher.xml`
- `composeApp/src/androidMain/res/mipmap-anydpi-v26/ic_launcher_round.xml`
- `composeApp/src/androidMain/res/drawable/ic_launcher_foreground.xml` (referencing PNG or vector)
- `composeApp/src/androidMain/res/values/colors.xml` (adding `launcher_background` color if needed)

---

## 3. Desktop Icon Implementation
**Goal**: Update the Desktop application window and tray icon.

### Proposed Changes
#### [MODIFY] [Main.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/desktopMain/kotlin/com/rtapps/bulbous/Main.kt)
- Update `painterResource("icon.png")` to use the new official icon asset.

#### [MODIFY] [BulbousTray.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/desktopMain/kotlin/com/rtapps/bulbous/ui/tray/BulbousTray.kt)
- Ensure the tray icon uses the updated asset.

---

## Verification Plan
### Manual Verification
1. **Android**: Run the app and verify the icon on the home screen (ensure it scales/crops correctly if the launcher supports adaptive icons).
2. **Desktop**: Verify the window taskbar icon and the system tray icon.
3. **Visual Audit**: Ensure the transparency is clean and no white edges remain from the original mockup.
