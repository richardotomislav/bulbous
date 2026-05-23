# Implementation Plan - Run run-wiz-v3-jetpackcompose-013

## Work Item: implement-new-android-icons

### Approach
Copy new icon assets from `new_icons/android/` into `composeApp/src/androidMain/res/`. Update adaptive icon XML to reference mipmap PNGs (foreground + monochrome) and a `@color` resource for background. Replace existing vector-based launcher icons.

### Files to Create
- `composeApp/src/androidMain/res/values/ic_launcher_background.xml` (color resource)

### Files to Modify
- `composeApp/src/androidMain/res/mipmap-anydpi-v26/ic_launcher.xml`
- `composeApp/src/androidMain/res/mipmap-anydpi-v26/ic_launcher_round.xml`
- Copy PNGs into all mipmap density buckets (hdpi, mdpi, xhdpi, xxhdpi, xxxhdpi, ldpi)

---

## Work Item: add-missing-wiz-scenes

### Approach
Expand `WizScene` enum in `BulbousMessages.kt` to include all 35 scenes from the WiZ API spec (plus Dim to Warm = 40). Add a `displayName` property so the UI can show scene labels. Update `BulbousConstants.kt` DEFAULT_SCENES to cover all entries.

### Files to Modify
- `commonMain/model/BulbousMessages.kt` — expand WizScene enum
- `commonMain/model/BulbousConstants.kt` — update DEFAULT_SCENES map

---

## Work Item: refactor-sliders-and-haptics (confirm mode)

### Approach
1. Clamp temperature slider to 100K steps (round to nearest 100).
2. Use `VibrationEffect.createPredefined(EFFECT_TICK)` on API 29+ for smoother per-tick slider haptics instead of `createOneShot`. Add a `tickFeedback()` method to HapticFeedback.
3. Refactor brightness and temperature sliders into a single reusable composable.

### Files to Modify
- `commonMain/util/HapticFeedback.kt` — add `tickFeedback()` expect
- `androidMain/util/HapticFeedback.android.kt` — add `tickFeedback()` actual with EFFECT_TICK
- `jvmMain` HapticFeedback — add `tickFeedback()` actual (no-op)
- `commonMain/ui/screens/BulbControlScreen.kt` — clamp temp to 100 steps, use tickFeedback, refactor slider composable

---

## Work Item: add-bulb-grouping (validate mode)

Based on the approved design document: [.specs-fire/intents/fix-android-native-layer/work-items/add-bulb-grouping-design.md](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/.specs-fire/intents/fix-android-native-layer/work-items/add-bulb-grouping-design.md).

### Approach
1. **Create BulbGroup Model**: Create `com.rtapps.bulbous.model.BulbGroup` data class.
2. **Update AppSettings**: Add `groups: List<BulbGroup>` to `AppSettings` to persist group data.
3. **Repository Virtualization**:
   - Update `BulbRepository.bulbs` to dynamically merge virtual group bulbs computed from current real bulbs and group settings.
   - Intercept control functions (`toggleBulb`, `setBrightness`, `setTemperature`, `setColor`, `setScene`, `turnOn`, `turnOff`, `refreshBulb`) to propagate commands to all online member bulbs when a `group_` MAC address is targeted.
   - Add `createGroup` and `deleteGroup` CRUD methods.
4. **ViewModel Integration**: Expose `createGroup` and `deleteGroup` in `BulbViewModel`.
5. **ManageBulbsScreen UI**:
   - Add a new **Groups** section with list of current groups (name, member count, and delete button).
   - Add a "New Group" button opening a `GroupDialog` to select home bulbs via checkboxes and input group name.
6. **Localization**: Add strings for the group management UI in both commonMain and androidMain resources.

### Files to Create
- [NEW] [BulbGroup.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/commonMain/kotlin/com/rtapps/bulbous/model/BulbGroup.kt)

### Files to Modify
- [MODIFY] [AppSettings.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/commonMain/kotlin/com/rtapps/bulbous/model/AppSettings.kt)
- [MODIFY] [BulbRepository.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt)
- [MODIFY] [BulbViewModel.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt)
- [MODIFY] [ManageBulbsScreen.kt](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/screens/ManageBulbsScreen.kt)
- [MODIFY] [strings.xml](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/commonMain/composeResources/values/strings.xml)
- [MODIFY] [strings.xml (Android)](file:///c:/REPOSITORIOS/wiz_v3_jetpackcompose/composeApp/src/androidMain/res/values/strings.xml)
