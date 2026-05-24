# Implementation Plan: Prevent Auto-Discovery During Setup

## Goal
Prevent auto-discovery from running during the onboarding/setup flow, and properly merge renamed setup bulbs into the main repository.

## Problem Analysis

**Root Cause:**
1. `BulbousApplication.onCreate()` (Android) calls `repository.discoverBulbs()` on startup (line 48)
2. `BulbViewModel.init` (when `initialRepository == null`) also calls `discover()` if no bulbs exist
3. This auto-discovery adds bulbs to the main repository **before** the user enters setup
4. During setup, `setupDiscovery()` populates `_discoveredSetupBulbs` but filters out bulbs already in main list (line 304: `found.filter { it.mac !in currentMacs }`)
5. When `completeOnboarding()` is called, it tries to add bulbs from `_discoveredSetupBulbs` via `repository.addBulb(bulb)`, but `addBulb()` fails with "Bulb with MAC already exists" because they were added by auto-discovery

**Impact:**
- Users cannot complete onboarding if bulbs were discovered before entering setup
- Renamed bulbs during setup are not saved to the main repository
- The setup flow appears broken

## Solution Overview

1. **Add onboarding state tracking** to AppSettings to identify when we're in setup flow
2. **Prevent auto-discovery** during onboarding by checking this state
3. **Modify completeOnboarding()** to update existing bulbs with renamed info instead of trying to add them
4. **Ensure proper cleanup** of setup discovery state after onboarding completes

## Tasks

### 1. Add Onboarding State to AppSettings
- **File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/model/AppSettings.kt`
- **Changes**: Add `isInOnboarding: Boolean = false` field to track active onboarding session
- **Acceptance**: AppSettings can track whether onboarding is currently active

### 2. Prevent Auto-Discovery in BulbousApplication
- **File**: `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/BulbousApplication.kt`
- **Changes**: 
  - Load settings before calling `discoverBulbs()`
  - Only call `discoverBulbs()` if `!settings.isInOnboarding`
- **Acceptance**: Auto-discovery is skipped when onboarding is active

### 3. Prevent Auto-Discovery in BulbViewModel.init
- **File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt`
- **Changes**: 
  - Check `repository.settings.value.isInOnboarding` before calling `discover()` in init block
  - Only auto-discover if not in onboarding mode
- **Acceptance**: BulbViewModel init does not trigger discovery during onboarding

### 4. Set Onboarding Flag When Entering Setup Flow
- **File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/App.kt`
- **Changes**: 
  - In the `onboarding` state case, set `isInOnboarding = true` in settings before showing OnboardingScreen
  - Pass a callback to OnboardingScreen to update settings when starting discovery
- **Acceptance**: `isInOnboarding` flag is set to true when user enters setup flow

### 5. Modify completeOnboarding() to Merge Setup Bulbs
- **File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt`
- **Changes**: 
  - Replace the loop that calls `repository.addBulb(bulb)` with logic that:
    1. For each bulb in `_discoveredSetupBulbs.value`:
       - If bulb exists in main repository: update it with the new alias/iconType from setup
       - If bulb doesn't exist: add it normally
  - Clear `isInOnboarding` flag after completion
- **Acceptance**: Renamed setup bulbs are properly merged into main repository

### 6. Update BulbRepository.addBulb to Support Upsert
- **File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt`
- **Changes**: 
  - Add `forceUpdate: Boolean = false` parameter to `addBulb()`
  - When `forceUpdate = true`, update existing bulb instead of returning error
  - Or create a new `addOrUpdateBulb()` function
- **Acceptance**: Repository can upsert bulbs without failing on duplicates

### 7. Clear Setup State After Onboarding
- **File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt`
- **Changes**: 
  - In `completeOnboarding()`, ensure `_discoveredSetupBulbs.value = emptyList()` is called
  - Clear `isInOnboarding` flag in settings
- **Acceptance**: Setup state is properly cleaned up after onboarding completes

### 8. Handle Desktop Entry Point
- **File**: `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/main.kt`
- **Changes**: 
  - Load settings before creating repository
  - Check `isInOnboarding` before any auto-discovery (if added in the future)
- **Acceptance**: Desktop entry point respects onboarding state

## Files to Modify

- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/model/AppSettings.kt` - Add `isInOnboarding` field
- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt` - Prevent auto-discovery during onboarding, modify completeOnboarding()
- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt` - Add upsert capability
- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/App.kt` - Set onboarding flag when entering setup
- `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/BulbousApplication.kt` - Prevent auto-discovery during onboarding
- `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/main.kt` - Future-proof for onboarding state

## New Files

None required for this fix.

## Dependencies

1. Task 1 (AppSettings) must be completed before Tasks 2, 3, 4, 5
2. Task 6 (Repository upsert) should be completed before Task 5 (completeOnboarding modification)
3. Tasks 2, 3, 4 can be done in parallel after Task 1
4. Task 5 depends on Tasks 1 and 6
5. Task 7 depends on Task 5

## Risks

1. **Race condition in settings update**: Multiple components might read/write settings simultaneously. Mitigation: Use mutex in repository for settings updates.

2. **Existing users with incomplete onboarding**: Users who previously started but didn't complete onboarding might have `isOnboardingCompleted = false` but no `isInOnboarding` flag. Mitigation: Default `isInOnboarding` to false, and only set it to true when explicitly entering setup flow.

3. **Discovery might be needed during onboarding**: If user has no bulbs, they need to discover them during setup. Mitigation: `setupDiscovery()` is separate and uses `_discoveredSetupBulbs`, not the main repository. This should continue to work.

4. **BulbViewModel might be created before App sets onboarding flag**: On Android, BulbousApplication creates the repository first, then BulbViewModel is created later. The init block in BulbViewModel might run before App sets the flag. Mitigation: Check settings in both places, and ensure the flag is set early in the App initialization.

5. **Desktop vs Android initialization order**: Desktop uses `remember` which creates ViewModel on first composition, while Android has BulbousApplication. Need to ensure consistent behavior. Mitigation: Make the check in BulbViewModel.init robust by checking settings at the time of initialization.

## Validation Steps

1. **Test fresh install with no bulbs:**
   - Install app with no bulbs configured
   - Verify onboarding screen appears
   - Verify auto-discovery does NOT run
   - Go to scanning screen, perform setup discovery
   - Rename a bulb
   - Complete onboarding
   - Verify renamed bulb appears in main list with correct name

2. **Test fresh install with bulbs present:**
   - Install app with bulbs on network
   - Verify onboarding screen appears
   - Verify auto-discovery does NOT run (bulbs should not appear in main list yet)
   - Go to scanning screen
   - Verify setup discovery finds bulbs
   - Rename bulbs and complete onboarding
   - Verify renamed bulbs appear in main list

3. **Test existing user (onboarding already completed):**
   - Open app with onboarding already completed
   - Verify auto-discovery runs normally
   - Verify normal operation is not affected

4. **Test skip onboarding:**
   - Start app, skip onboarding
   - Verify onboarding is marked complete
   - Verify `isInOnboarding` flag is cleared
   - Verify auto-discovery runs after skip

5. **Test partial onboarding (user goes back):**
   - Start onboarding
   - Go to scanning screen
   - Go back to onboarding
   - Go back to main screen (if possible)
   - Verify state is consistent

## Code Snippets (for reference)

### AppSettings.kt change:
```kotlin
@Serializable
data class AppSettings(
    val darkTheme: Boolean = false,
    val followSystem: Boolean = true,
    val isOnboarded: Boolean = false,
    val isOnboardingCompleted: Boolean = false,
    val isInOnboarding: Boolean = false,  // NEW
    val activeHomeId: String = "default",
    // ... rest of fields
)
```

### BulbViewModel.init change:
```kotlin
init {
    // Load persisted bulbs on startup if using own repository
    if (initialRepository == null) {
        viewModelScope.launch {
            try {
                // Only load if the shared repository is empty
                if (repository.bulbs.value.isEmpty()) {
                    repository.loadPersistedBulbs()
                    log.i("BulbViewModel", "Loaded persisted bulbs on startup")
                } else {
                    log.i("BulbViewModel", "Using already populated repository")
                }

                // Check if we're in onboarding mode
                val settings = repository.settings.value
                val isInOnboarding = settings.isInOnboarding
                
                // If we have bulbs, ensure they are online. If empty, start discovery.
                val currentBulbs = repository.bulbs.value
                if (currentBulbs.isEmpty() && !isInOnboarding) {
                    log.i("BulbViewModel", "No bulbs found, starting discovery")
                    discover()
                } else if (currentBulbs.any { !it.isOnline } && !isInOnboarding) {
                    log.i("BulbViewModel", "Some bulbs are offline, starting discovery refresh")
                    discover()
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to initialize repository", null, e)
            } finally {
                _isInitializing.value = false
            }
        }
    } else {
        _isInitializing.value = false
    }
    // ... rest of init
}
```

### BulbRepository.addOrUpdateBulb:
```kotlin
suspend fun addOrUpdateBulb(bulb: WizBulb): Result<Unit> = mutex.withLock {
    try {
        val existingIndex = _bulbs.value.indexOfFirst { it.mac == bulb.mac }
        if (existingIndex >= 0) {
            // Update existing bulb, preserving some fields
            val existing = _bulbs.value[existingIndex]
            val updatedBulb = bulb.copy(
                // Preserve these from existing if not set in new bulb
                homeId = bulb.homeId ?: existing.homeId,
                isHidden = bulb.isHidden ?: existing.isHidden,
                // Other fields that should be preserved
            )
            updateInternal { list ->
                list.toMutableList().also { it[existingIndex] = updatedBulb }
            }
            _bulbUpdates.emit(updatedBulb)
        } else {
            addBulbInternal(bulb)
        }
        Result.success(Unit)
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "addOrUpdateBulb", e))
    }
}
```

### BulbViewModel.completeOnboarding change:
```kotlin
fun completeOnboarding() {
    viewModelScope.launch {
        try {
            // Add or update all discovered setup bulbs in the main repository
            _discoveredSetupBulbs.value.forEach { bulb ->
                // Try to add first, if fails with "already exists", update instead
                val addResult = repository.addBulb(bulb)
                if (addResult.isFailure) {
                    // Check if it's a duplicate error
                    val error = addResult.exceptionOrNull()
                    if (error?.message?.contains("already exists") == true) {
                        // Update existing bulb with new alias and iconType
                        repository.updateBulb(bulb.mac) { existing ->
                            existing.copy(
                                alias = bulb.alias,
                                iconType = bulb.iconType
                            )
                        }
                    }
                }
            }
            repository.saveBulbs()

            val currentSettings = repository.settings.value
            val newSettings = currentSettings.copy(
                isOnboardingCompleted = true,
                isInOnboarding = false  // Clear onboarding flag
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

## Supervisor Coordination

This plan addresses the specific bug where auto-discovery during app startup prevents proper onboarding completion. The solution involves tracking onboarding state and modifying the completeOnboarding flow to merge bulbs instead of failing on duplicates.
