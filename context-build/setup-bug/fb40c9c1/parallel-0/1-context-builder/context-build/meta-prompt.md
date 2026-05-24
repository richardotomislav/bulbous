# Meta-Prompt: Fix Setup Screen Rename Persistence Bug

## Goal
Fix the bug where bulb names renamed during setup do not persist and revert to "ESPXXXXXXXX" or MAC address.

## Context/Evidence

### Root Cause
The `completeOnboarding()` function in `BulbViewModel.kt` (lines 429-443) attempts to add renamed setup bulbs to the main repository, but `BulbRepository.addBulb()` (lines 127-137) silently fails with `Result.failure` when a bulb with the same MAC already exists.

### The Race Condition
1. **Auto-discovery on startup**: `BulbViewModel.init` (lines 171-193) calls `discover()` if no bulbs exist, populating `repository._bulbs` with bulbs that have empty aliases and moduleName="ESPXXXXXXXX"
2. **Setup flow**: User renames bulbs in `_discoveredSetupBulbs` (separate list)
3. **Completion**: `completeOnboarding()` tries to `addBulb()` for each renamed bulb, but they already exist from step 1, so the operation fails silently
4. **Result**: Renamed bulbs are never added to `_bulbs`; original bulbs with empty aliases persist

### Display Behavior
`WizBulb.displayName` (line 37) returns `alias.ifBlank { moduleName ?: mac }`. Since alias is empty, it displays moduleName ("ESPXXXXXXXX") or MAC.

### Key Files
- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt` (lines 429-443, 171-193)
- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt` (lines 127-137)
- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/model/BulbousBulb.kt` (line 37)
- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/screens/ScanningScreen.kt` (lines 145-227)

## Success Criteria
1. Bulbs renamed during setup retain their new names after setup completion
2. Names persist across app restarts
3. UI displays the user-assigned alias, not moduleName or MAC
4. No duplicate bulbs are created
5. Existing bulbs (not renamed) are not affected

## Hard Constraints
1. MAC address is the unique identifier - cannot change
2. `alias` field must be preserved through all operations
3. `displayName` computed property must return alias when set
4. No breaking changes to existing persistence format
5. Must handle both new and existing bulbs correctly

## Suggested Approach
Modify `completeOnboarding()` to update existing bulbs instead of trying to add them:

```kotlin
fun completeOnboarding() {
    viewModelScope.launch {
        try {
            _discoveredSetupBulbs.value.forEach { setupBulb ->
                val exists = repository.bulbs.value.any { it.mac == setupBulb.mac }
                if (exists) {
                    // Update existing bulb with new alias and iconType
                    repository.updateBulb(setupBulb.mac) { existing ->
                        existing.copy(
                            alias = setupBulb.alias,
                            iconType = setupBulb.iconType
                        )
                    }
                } else {
                    // Add new bulb
                    repository.addBulb(setupBulb)
                }
            }
            repository.saveBulbs()
            val currentSettings = repository.settings.value
            val newSettings = currentSettings.copy(isOnboardingCompleted = true)
            repository.saveSettings(newSettings)
            _discoveredSetupBulbs.value = emptyList()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log.e("BulbViewModel", "Failed to complete onboarding", null, e)
        }
    }
}
```

## Validation
1. **Unit test**: Create test that simulates the race condition (bulbs exist before setup)
2. **Manual test**: 
   - Start fresh app (no persisted bulbs)
   - Go through setup
   - Rename bulbs
   - Complete setup
   - Verify names persist in UI
   - Restart app, verify names still correct
3. **Check storage**: Verify `alias` field in saved JSON contains the new name
4. **Check logs**: No "already exists" errors during setup completion

## Stop/Escalation Rules
- **Stop**: If all success criteria are met and validation passes
- **Escalate**: If the fix introduces duplicate bulbs or breaks existing functionality
- **Escalate**: If persistence format needs to change (requires migration)
- **Escalate**: If the fix requires changes to multiple modules beyond viewmodel/repository

## Resolved Questions
- Q: Why does the name revert to "ESPXXXXXXXX"?
  - A: Because alias is empty, so displayName falls back to moduleName which is "ESPXXXXXXXX"
- Q: Why is alias empty after setup?
  - A: Because renamed bulbs from `_discoveredSetupBulbs` are never added to `_bulbs` due to addBulb() failing for existing MACs
- Q: Why do bulbs exist before setup completes?
  - A: Auto-discovery in ViewModel.init populates _bulbs before user starts setup

## Assumptions
- The `moduleName` field "ESPXXXXXXXX" comes from the bulb's response (not modifiable by app)
- Users expect their custom names to persist across app restarts
- Setup flow should handle both new installations and re-onboarding scenarios
