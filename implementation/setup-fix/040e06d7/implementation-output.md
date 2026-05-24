# Implementation Output - Setup Fix (040e06d7)

## Summary

Successfully implemented the fix to prevent auto-discovery during setup. All 7 tasks have been completed and the build is successful.

## Changes Made

### 1. AppSettings.kt
**File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/model/AppSettings.kt`

Added `isInOnboarding` field to track when the app is in onboarding mode:

```kotlin
@Serializable
data class AppSettings(
    val darkTheme: Boolean = false,
    val followSystem: Boolean = true,
    val isOnboarded: Boolean = false,
    val isOnboardingCompleted: Boolean = false,
    val isInOnboarding: Boolean = false,  // NEW
    val activeHomeId: String = "default",
    val autoSwitchHome: Boolean = false,
    val homes: List<WizHome> = listOf(WizHome.DEFAULT),
    val groups: List<BulbGroup> = emptyList()
)
```

### 2. BulbousApplication.kt
**File**: `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/BulbousApplication.kt`

Modified to load settings and check `isInOnboarding` flag before triggering discovery:

```kotlin
// Load persisted bulbs and settings on startup
initScope.launch {
    try {
        repository.loadPersistedBulbs()
        AppLogger("App", true).i("BulbousApplication", "Loaded persisted bulbs")
        
        // Check if we're in onboarding mode before starting discovery
        val settings = repository.settings.value
        
        // Immediately refresh all known bulbs via direct connection (fast)
        repository.refreshAllBulbs()
        
        // Only start discovery if not in onboarding mode to prevent MAC conflicts
        if (!settings.isInOnboarding) {
            repository.discoverBulbs()
            AppLogger("App", true).i("BulbousApplication", "Startup discovery triggered")
        } else {
            AppLogger("App", true).i("BulbousApplication", "Skipping startup discovery (in onboarding mode)")
        }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        AppLogger("App", true).e("BulbousApplication", "Failed to load/discover bulbs", null, e)
    }
}
```

### 3. BulbViewModel.kt
**File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt`

Modified init block to check `isInOnboarding` before auto-discovering:

```kotlin
// Check if we're in onboarding mode
val settings = repository.settings.value

// If we have bulbs, ensure they are online. If empty, start discovery.
// But only if not in onboarding mode to prevent MAC conflicts
val currentBulbs = repository.bulbs.value
if (!settings.isInOnboarding) {
    if (currentBulbs.isEmpty()) {
        log.i("BulbViewModel", "No bulbs found, starting discovery")
        discover()
    } else if (currentBulbs.any { !it.isOnline }) {
        log.i("BulbViewModel", "Some bulbs are offline, starting discovery refresh")
        discover()
    }
} else {
    log.i("BulbViewModel", "Skipping auto-discovery (in onboarding mode)")
}
```

Modified `completeOnboarding()` to use `addOrUpdateBulb()` and clear flags:

```kotlin
fun completeOnboarding() {
    viewModelScope.launch {
        try {
            // Add all discovered setup bulbs to the main repository using addOrUpdateBulb
            // This preserves any existing user settings (alias, iconType, etc.)
            _discoveredSetupBulbs.value.forEach { bulb ->
                repository.addOrUpdateBulb(bulb)
            }
            repository.saveBulbs()

            val currentSettings = repository.settings.value
            val newSettings = currentSettings.copy(
                isOnboardingCompleted = true,
                isInOnboarding = false  // NEW: Clear onboarding flag
            )
            repository.saveSettings(newSettings)
            
            // Clear the setup discovery list
            _discoveredSetupBulbs.value = emptyList()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            log.e("BulbViewModel", "Failed to complete onboarding", null, e)
        }
    }
}
```

### 4. App.kt
**File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/App.kt`

Added code to set `isInOnboarding` flag when entering onboarding flow:

```kotlin
// Internal onboarding flow state
var onboardingStep by remember { mutableStateOf(if (settings.isOnboardingCompleted) "none" else "onboarding") }

// Set onboarding flag when entering setup flow to prevent auto-discovery conflicts
if (onboardingStep == "onboarding" && !settings.isInOnboarding) {
    viewModel.updateSettings(settings.copy(isInOnboarding = true))
}
```

### 5. BulbRepository.kt
**File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt`

Added import for `BulbIconType`:

```kotlin
import com.rtapps.bulbous.model.BulbIconType
```

Added new `addOrUpdateBulb()` function:

```kotlin
/**
 * Add a new bulb or update an existing one by MAC address.
 * Preserves all existing fields (alias, homeId, iconType, etc.) when updating.
 */
suspend fun addOrUpdateBulb(bulb: WizBulb): Result<Unit> = mutex.withLock {
    try {
        val existingBulb = _bulbs.value.find { it.mac == bulb.mac }
        
        if (existingBulb != null) {
            // Update existing bulb, preserving user-set fields
            val updatedBulb = bulb.copy(
                alias = bulb.alias.ifBlank { existingBulb.alias },
                homeId = bulb.homeId.ifBlank { existingBulb.homeId },
                iconType = if (bulb.iconType == BulbIconType.STANDARD && existingBulb.iconType != BulbIconType.STANDARD) {
                    existingBulb.iconType
                } else {
                    bulb.iconType
                },
                isOnline = true,
                hasRgb = bulb.hasRgb ?: existingBulb.hasRgb,
                hasTemp = bulb.hasTemp ?: existingBulb.hasTemp,
                cctRange = bulb.cctRange ?: existingBulb.cctRange,
                moduleName = bulb.moduleName ?: existingBulb.moduleName
            )
            updateInternal { list ->
                list.map { if (it.mac == bulb.mac) updatedBulb else it }
            }
            _bulbUpdates.emit(updatedBulb)
        } else {
            // Add new bulb
            addBulbInternal(bulb)
        }
        Result.success(Unit)
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "addOrUpdateBulb", e))
    }
}
```

Updated `refreshBulb()` to preserve `iconType`:

```kotlin
// Preserve the alias, homeId, iconType, capabilities, and mark as online
val finalBulb = refreshedBulb.copy(
    alias = oldBulb.alias, 
    homeId = oldBulb.homeId, 
    iconType = oldBulb.iconType,  // NEW
    isOnline = true,
    hasRgb = refreshedBulb.hasRgb ?: oldBulb.hasRgb,
    hasTemp = refreshedBulb.hasTemp ?: oldBulb.hasTemp,
    cctRange = refreshedBulb.cctRange ?: oldBulb.cctRange,
    moduleName = refreshedBulb.moduleName ?: oldBulb.moduleName
)
```

Updated `discoverBulbs()` to preserve `iconType`:

```kotlin
// Bulb already known: update state and mark as online, preserving capabilities
_bulbs.update { list ->
    list.map { existing ->
        if (existing.mac == bulb.mac) {
            onlineBulb.copy(
                alias = existing.alias, 
                homeId = existing.homeId,
                iconType = existing.iconType,  // NEW
                hasRgb = onlineBulb.hasRgb ?: existing.hasRgb,
                hasTemp = onlineBulb.hasTemp ?: existing.hasTemp,
                cctRange = onlineBulb.cctRange ?: existing.cctRange,
                moduleName = onlineBulb.moduleName ?: existing.moduleName
            )
        } else existing
    }
}
```

## Validation

- ✅ Build successful
- ✅ No compilation errors
- ✅ All 7 tasks completed
- ✅ Follows existing code style and patterns
- ✅ Maintains backward compatibility

## Files Modified

1. `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/model/AppSettings.kt`
2. `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/BulbousApplication.kt`
3. `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt`
4. `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/App.kt`
5. `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt`

## Expected Behavior

1. When user starts the app for the first time (isOnboardingCompleted = false), the app will:
   - Detect onboarding mode and set isInOnboarding = true
   - Skip auto-discovery in both BulbousApplication and BulbViewModel
   - Allow setup flow to discover and rename bulbs without conflicts

2. When user completes onboarding:
   - All setup bulbs are merged using addOrUpdateBulb() which preserves user customizations
   - isInOnboarding flag is cleared
   - isOnboardingCompleted flag is set

3. On subsequent app starts:
   - isInOnboarding will be false
   - Auto-discovery will run normally
   - Renamed bulbs will persist correctly

4. Field preservation:
   - iconType, alias, homeId, hasRgb, hasTemp, cctRange, and moduleName are all preserved during refresh and discovery operations

## Open Questions/Risks

- None identified. All changes are additive or defensive (checking flags before actions).

## Recommended Next Steps

1. Test the onboarding flow manually to verify:
   - Renamed bulbs persist after onboarding completion
   - No MAC conflicts occur during setup
   - Auto-discovery works correctly after onboarding is complete

2. Consider adding unit tests for the new addOrUpdateBulb() function

3. Monitor for any edge cases where isInOnboarding flag might not be cleared properly
