# Setup Screen Bug: Rename Step Doesn't Persist

## Problem Summary
Bulb names renamed during setup revert to "ESPXXXXXXXX" (or MAC address) after setup completion. The rename operation appears to work in the UI but the new names are not retained.

## Root Cause Analysis

### The Bug
**Location**: `BulbViewModel.kt:completeOnboarding()` (lines 429-443)

When onboarding completes, the function attempts to add all renamed bulbs from `_discoveredSetupBulbs` to the main repository:

```kotlin
fun completeOnboarding() {
    viewModelScope.launch {
        try {
            _discoveredSetupBulbs.value.forEach { bulb ->
                repository.addBulb(bulb)  // <-- FAILS SILENTLY if bulb already exists
            }
            repository.saveBulbs()
            // ... save settings
            _discoveredSetupBulbs.value = emptyList()
        } catch (e: Exception) { ... }
    }
}
```

**The Critical Issue**: `BulbRepository.addBulb()` (lines 127-137) returns `Result.failure` if a bulb with the same MAC already exists:

```kotlin
override suspend fun addBulb(bulb: WizBulb): Result<Unit> = mutex.withLock {
    try {
        if (_bulbs.value.any { it.mac == bulb.mac }) {
            return@withLock Result.failure(WizError.BulbError("Bulb with MAC ${bulb.mac} already exists"))
        }
        addBulbInternal(bulb)
        Result.success(Unit)
    } catch (e: Exception) { ... }
}
```

### Why Bulbs Already Exist

**Location**: `BulbViewModel.kt:init` (lines 171-193)

On app startup, the ViewModel's `init` block automatically runs discovery if no bulbs are loaded:

```kotlin
init {
    if (initialRepository == null) {
        viewModelScope.launch {
            try {
                if (repository.bulbs.value.isEmpty()) {
                    repository.loadPersistedBulbs()
                }
                val currentBulbs = repository.bulbs.value
                if (currentBulbs.isEmpty()) {
                    log.i("BulbViewModel", "No bulbs found, starting discovery")
                    discover()  // <-- ADDS BULBS WITH EMPTY ALIAS
                } else if (currentBulbs.any { !it.isOnline }) {
                    discover()
                }
            } catch (e: Exception) { ... }
        }
    }
}
```

This `discover()` call populates the main `_bulbs` list in `BulbRepository` with bulbs that have:
- Empty `alias` (defaults to `""`)
- `moduleName` from the bulb response (often "ESPXXXXXXXX" for WiZ bulbs)

### The Race Condition Flow

1. **App starts** → `BulbViewModel.init` runs
2. **No persisted bulbs** → `discover()` is called
3. **Discovery completes** → Bulbs added to `repository._bulbs` with empty alias, moduleName="ESPXXXXXXXX"
4. **User navigates to setup** → `ScanningScreen` is shown
5. **User starts deep scan** → `startDeepScan()` populates `_discoveredSetupBulbs` (separate list)
6. **User renames bulbs** → `_discoveredSetupBulbs` updated with new aliases via `renameSetupBulb()`
7. **User completes setup** → `completeOnboarding()` called
8. **Bug occurs**: `repository.addBulb(bulb)` returns `Result.failure` for each bulb (already exists from step 3)
9. **No exception thrown** → Code continues silently
10. **`saveBulbs()` called** → Saves the ORIGINAL bulbs (with empty aliases), not the renamed ones
11. **Result**: Renamed bulbs never added to main list; original bulbs with empty aliases persist

### Display Behavior

**Location**: `BulbousBulb.kt:displayName` (line 37)

```kotlin
val displayName: String
    get() = alias.ifBlank { moduleName ?: mac }
```

Since the alias is empty (""), the display name falls back to `moduleName` ("ESPXXXXXXXX") or `mac`.

## Relevant Files and Line Ranges

### 1. BulbViewModel.kt
- **Lines 429-443**: `completeOnboarding()` - Does not handle existing bulbs
- **Lines 171-193**: `init` block - Auto-discovers bulbs on startup
- **Lines 367-375**: `startDeepScan()` - Populates `_discoveredSetupBulbs`
- **Lines 454-458**: `renameSetupBulb()` - Updates alias in `_discoveredSetupBulbs` only

### 2. BulbRepository.kt
- **Lines 127-137**: `addBulb()` - Returns failure if bulb exists
- **Lines 583-628**: `discoverBulbs()` - Adds discovered bulbs to `_bulbs` with preserved aliases
- **Lines 517-539**: `loadAllBulbs()` - Loads persisted bulbs
- **Lines 667-675**: Debounced persistence via `_bulbUpdates` flow

### 3. BulbousBulb.kt
- **Line 23**: `var alias: String = ""` - Default empty string
- **Line 37**: `displayName` property - Falls back to moduleName if alias blank

### 4. BulbousProtocol.kt
- **Lines 47-67**: `parseBulbState()` - Creates WizBulb from response (no alias, gets moduleName)

### 5. ScanningScreen.kt
- **Lines 145-227**: Rename dialog and flow
- **Line 222**: Calls `viewModel.renameSetupBulb(bulb.mac, newName, iconType)`

## Key Patterns and Conventions

### State Management
- `BulbRepository._bulbs`: Main bulb list (StateFlow)
- `BulbViewModel._discoveredSetupBulbs`: Temporary setup-only list (MutableStateFlow)
- Separation of concerns: Setup bulbs vs. main bulbs

### Persistence
- `BulbRepository.saveBulbs()`: Persists `_bulbs` to storage
- `BulbStoragePersistenceAdapter`: Debounced writes (1000ms) via `_bulbUpdates` flow
- Direct `saveBulbs()` calls in critical paths (e.g., `completeOnboarding`)

### Bulb Identification
- MAC address is the unique key
- `alias` is user-assigned name (defaults to empty)
- `moduleName` is hardware model from bulb (often "ESPXXXXXXXX")
- `displayName` computed property: `alias.ifBlank { moduleName ?: mac }`

## Constraints and Invariants

1. **MAC addresses are unique and stable** - Used as primary key
2. **Alias defaults to empty string** - Not null, but blank
3. **ModuleName comes from bulb** - Cannot be changed by user
4. **Display falls back to moduleName** - When alias is blank, moduleName is shown
5. **addBulb rejects duplicates** - Returns failure if MAC already exists
6. **Setup bulbs are separate** - `_discoveredSetupBulbs` is independent of `_bulbs`

## Likely Solution Space

### Option 1: Update Instead of Add (Recommended)
In `completeOnboarding()`, use `updateBulb` for existing bulbs, `addBulb` for new ones:
```kotlin
_discoveredSetupBulbs.value.forEach { bulb ->
    val exists = repository.bulbs.value.any { it.mac == bulb.mac }
    if (exists) {
        repository.updateBulb(bulb.mac) { bulb }
    } else {
        repository.addBulb(bulb)
    }
}
```

### Option 2: Clear Bulbs Before Setup
Prevent auto-discovery during setup by checking a flag:
```kotlin
// In BulbViewModel
private val _isInSetup = MutableStateFlow(false)

// In init
if (initialRepository == null && !_isInSetup.value) {
    discover()
}

// In setup flow
fun startSetup() { _isInSetup.value = true }
fun completeSetup() { _isInSetup.value = false }
```

### Option 3: Merge Setup Bulbs
In `completeOnboarding()`, merge setup bulbs into main list:
```kotlin
val mergedBulbs = _discoveredSetupBulbs.value.map { setupBulb ->
    val existing = _bulbs.value.find { it.mac == setupBulb.mac }
    if (existing != null) {
        // Preserve existing state but use setup bulb's alias/icon
        existing.copy(alias = setupBulb.alias, iconType = setupBulb.iconType)
    } else {
        setupBulb
    }
}
_bulbs.value = mergedBulbs
```

## Validation Path

1. **Reproduce**: Start app → Go through setup → Rename bulbs → Complete → Verify names persist
2. **Check storage**: Verify `alias` field is saved in `StoredBulbData`
3. **Check display**: Verify `displayName` returns alias, not moduleName
4. **Check logs**: Look for "already exists" errors in `addBulb`

## Risks

- **Data loss**: If setup is interrupted, renamed bulbs might not be saved
- **Duplicate bulbs**: If race condition not handled properly
- **State inconsistency**: If `_discoveredSetupBulbs` and `_bulbs` get out of sync
