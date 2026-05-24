# Context: Auto-Discovery During Setup Bug

## Problem Statement

The bug occurs because `BulbViewModel.init` runs auto-discovery on app startup, adding bulbs to the repository before the user enters setup. During setup, renamed bulbs are stored in `_discoveredSetupBulbs`, but `completeOnboarding()` fails to add them because they already exist in the main repository.

## Root Cause Analysis

### Initialization Flow

1. **Android (BulbousApplication.kt)**:
   - `onCreate()` creates repository
   - Calls `repository.loadPersistedBulbs()`
   - Calls `repository.discoverBulbs()` - **This adds discovered bulbs to main repository**
   - Creates ViewModel with the repository

2. **Desktop (main.kt)**:
   - Creates repository and ViewModel
   - Currently no auto-discovery on startup, but may be added in future

3. **BulbViewModel.init**:
   - When `initialRepository == null` (not provided), creates its own repository
   - Loads persisted bulbs
   - If bulbs list is empty or some are offline, calls `discover()` - **This also adds bulbs to main repository**

### Setup Flow

1. **App.kt**:
   - Checks `settings.isOnboardingCompleted`
   - If false, starts in "onboarding" state
   - Shows `OnboardingScreen` with option to start discovery

2. **User starts discovery**:
   - Calls `viewModel.setupDiscovery()`
   - This calls `repository.protocolCore.discover()` 
   - Filters results: `found.filter { it.mac !in currentMacs }`
   - **Problem**: If bulbs were already discovered during app startup, `currentMacs` contains them, so they are filtered out
   - Result: `_discoveredSetupBulbs` may be empty even if bulbs exist

3. **User renames bulbs**:
   - Calls `viewModel.renameSetupBulb(mac, newName, iconType)`
   - Updates `_discoveredSetupBulbs` with new names

4. **User completes onboarding**:
   - Calls `viewModel.completeOnboarding()`
   - Loops through `_discoveredSetupBulbs.value` and calls `repository.addBulb(bulb)`
   - **Problem**: If bulbs were added by auto-discovery, `addBulb()` returns error "Bulb with MAC already exists"
   - Result: Renamed bulbs are not added to main repository

## Current Code References

### BulbViewModel.kt (lines 118-145)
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

                // If we have bulbs, ensure they are online. If empty, start discovery.
                val currentBulbs = repository.bulbs.value
                if (currentBulbs.isEmpty()) {
                    log.i("BulbViewModel", "No bulbs found, starting discovery")
                    discover()
                } else if (currentBulbs.any { !it.isOnline }) {
                    log.i("BulbViewModel", "Some bulbs are offline, starting discovery refresh")
                    discover()
                }
            } catch (e: Exception) {
                // ... error handling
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

### BulbViewModel.kt (lines 288-312) - setupDiscovery
```kotlin
fun setupDiscovery() {
    if (_isDiscovering.value) return
    viewModelScope.launch {
        _isDiscovering.value = true
        _lastError.value = null
        _discoveredSetupBulbs.value = emptyList()
        try {
            log.i("BulbViewModel", "Starting setup discovery")
            val result = repository.protocolCore.discover()
            if (result.isSuccess) {
                val found = result.getOrThrow()
                // Filter out bulbs already in the main list
                val currentMacs = bulbs.value.map { it.mac }.toSet()
                _discoveredSetupBulbs.value = found.filter { it.mac !in currentMacs }
            } else {
                _lastError.value = (result.exceptionOrNull() as? WizError) ?: 
                    WizError.UnknownError(result.exceptionOrNull()?.message ?: "Unknown error")
            }
        } catch (e: Exception) {
            // ... error handling
        } finally {
            _isDiscovering.value = false
        }
    }
}
```

### BulbViewModel.kt (lines 429-444) - completeOnboarding
```kotlin
fun completeOnboarding() {
    viewModelScope.launch {
        try {
            // Add all discovered setup bulbs to the main repository
            _discoveredSetupBulbs.value.forEach { bulb ->
                repository.addBulb(bulb)
            }
            repository.saveBulbs()

            val currentSettings = repository.settings.value
            val newSettings = currentSettings.copy(isOnboardingCompleted = true)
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

### BulbRepository.kt (lines 109-120) - addBulb
```kotlin
override suspend fun addBulb(bulb: WizBulb): Result<Unit> = mutex.withLock {
    try {
        if (_bulbs.value.any { it.mac == bulb.mac }) {
            return@withLock Result.failure(WizError.BulbError("Bulb with MAC ${bulb.mac} already exists"))
        }
        
        addBulbInternal(bulb)
        Result.success(Unit)
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "addBulb", e))
    }
}
```

### BulbousApplication.kt (lines 40-53)
```kotlin
initScope.launch {
    try {
        repository.loadPersistedBulbs()
        AppLogger("App", true).i("BulbousApplication", "Loaded persisted bulbs")
        
        // Immediately refresh all known bulbs via direct connection (fast)
        repository.refreshAllBulbs()
        
        // Also start discovery to find new bulbs or handle IP changes
        repository.discoverBulbs()
        AppLogger("App", true).i("BulbousApplication", "Startup discovery triggered")
    } catch (e: Exception) {
        // ... error handling
    }
}
```

## Expected Behavior

1. User opens app for first time (isOnboardingCompleted = false)
2. App should NOT auto-discover bulbs
3. User enters setup flow
4. User performs setup discovery
5. Bulbs are found and can be renamed
6. User completes onboarding
7. Renamed bulbs are added to main repository with their new names
8. Onboarding is marked as completed

## Actual Behavior

1. User opens app for first time
2. **BulbousApplication triggers auto-discovery, adding bulbs to repository**
3. User enters setup flow
4. User performs setup discovery
5. **Bulbs are filtered out because they already exist in main repository**
6. **_discoveredSetupBulbs is empty or incomplete**
7. User renames bulbs (but they may not appear in the list)
8. User completes onboarding
9. **completeOnboarding() tries to add bulbs that already exist, fails silently**
10. **Renamed bulbs are not saved**

## Solution Requirements

1. Prevent auto-discovery during onboarding/setup flow
2. Allow setup discovery to find all bulbs (including those that would be auto-discovered)
3. Properly merge renamed setup bulbs into main repository
4. Maintain backward compatibility with existing users
5. Work on both Android and Desktop platforms
