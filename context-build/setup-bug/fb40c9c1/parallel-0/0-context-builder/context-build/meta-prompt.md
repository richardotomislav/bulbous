# Meta-Prompt: Setup Screen Rename Bug Fix

## Goal
Fix the bug where bulb names (aliases) set during setup screen rename step are not conserved, causing bulb names to revert to ESPXXXXXXXX (moduleName) after setup completion.

## Context/Evidence

### Confirmed Facts
1. **Discovery creates bulbs without alias**: `parseBulbState()` in `BulbousProtocol.kt:55-69` does NOT set the `alias` parameter, defaulting to `""`
2. **Rename updates setup state**: `renameSetupBulb()` in `BulbViewModel.kt:454-459` correctly updates `_discoveredSetupBulbs` StateFlow
3. **Onboarding adds to repository**: `completeOnboarding()` in `BulbViewModel.kt:427-443` calls `repository.addBulb(bulb)` for each renamed bulb
4. **Background refresh race**: `addBulbInternal()` in `BulbRepository.kt:124-130` launches `refreshBulb()` in background coroutine **without awaiting**
5. **Refresh attempts preservation**: `refreshBulb()` in `BulbRepository.kt:267-289` uses `refreshedBulb.copy(alias = oldBulb.alias)` to preserve alias
6. **Display fallback**: `displayName` in `BulbousBulb.kt:36-37` uses `alias.ifBlank { moduleName ?: mac }`
7. **ESPXXXXXXXX source**: This is the bulb's `moduleName` from system config

### Code Flow
```
User renames bulb in ScanningScreen
    ↓
renameSetupBulb() updates _discoveredSetupBulbs with new alias
    ↓
User completes setup
    ↓
completeOnboarding() calls repository.addBulb(bulb) for each bulb
    ↓
addBulb() → addBulbInternal() adds bulb to _bulbs with alias
    ↓
addBulbInternal() launches repositoryScope.launch { refreshBulb(mac) }
    ↓ (background, unawaited)
refreshBulb() looks up oldBulb from _bulbs.value
    ↓
refreshBulb() calls protocolCore.refreshBulb() → returns bulb with alias=""
    ↓
refreshBulb() creates finalBulb.copy(alias = oldBulb.alias)
    ↓
If oldBulb.alias is blank, final bulb has blank alias
    ↓
displayName shows moduleName (ESPXXXXXXXX)
```

## Success Criteria

Before the next agent can finish, ALL of the following must be true:

1. ✅ **Alias preserved through add**: When a bulb with a custom alias is added via `addBulb()`, the alias is retained in the repository state
2. ✅ **Alias preserved through refresh**: Background `refreshBulb()` calls do NOT overwrite the alias with empty string
3. ✅ **Alias persisted correctly**: After `completeOnboarding()`, persisted bulb data contains the custom alias
4. ✅ **Alias displayed correctly**: UI shows custom alias, not moduleName or MAC
5. ✅ **No regression in discovery**: Regular discovery and setup discovery continue to work
6. ✅ **No race conditions**: Concurrent add/refresh operations don't cause data corruption

## Hard Constraints

- ❌ Do NOT modify the WiZ protocol communication (UDP/JSON format)
- ❌ Do NOT change the serialization format of WizBulb
- ❌ Do NOT remove the background refresh for capabilities (moduleName, cctRange)
- ❌ Maintain backward compatibility with existing persisted data
- ❌ Do NOT block the main thread with network operations

## Suggested Approach

### Primary Fix (High Confidence)
Modify `addBulbInternal()` to ensure alias is preserved by awaiting the refresh completion or by ensuring the refresh uses the correct oldBulb with alias:

**Option A: Await refresh in addBulbInternal**
```kotlin
private suspend fun addBulbInternal(bulb: WizBulb) {
    val onlineBulb = bulb.copy(isOnline = true)
    updateInternal { it + onlineBulb }
    _bulbUpdates.emit(onlineBulb)
    
    // Await refresh to ensure alias is preserved
    refreshBulb(onlineBulb.mac)
}
```
*Note: This changes the suspension behavior of addBulbInternal*

**Option B: Ensure refreshBulb preserves alias from correct source**
Add explicit check in `refreshBulb()` to always preserve existing alias:
```kotlin
if (result.isSuccess) {
    val refreshedBulb = result.getOrThrow()
    // Get current bulb state (which has the user's alias)
    val currentBulb = mutex.withLock { _bulbs.value.find { it.mac == mac } }
    val finalBulb = refreshedBulb.copy(
        alias = currentBulb?.alias ?: oldBulb.alias,  // Double-check
        // ... rest of fields
    )
    // ...
}
```

**Option C: Separate capability refresh from state refresh**
Only refresh capabilities (moduleName, cctRange) without touching alias:
```kotlin
// In refreshBulb, only update capability fields, never alias
val finalBulb = oldBulb.copy(
    state = refreshedBulb.state,
    dimming = refreshedBulb.dimming,
    // ... other state fields
    moduleName = refreshedBulb.moduleName ?: oldBulb.moduleName,
    cctRange = refreshedBulb.cctRange ?: oldBulb.cctRange,
    // NOT alias - preserve from oldBulb
    hasRgb = refreshedBulb.hasRgb ?: oldBulb.hasRgb,
    hasTemp = refreshedBulb.hasTemp ?: oldBulb.hasTemp,
    isOnline = true
)
```

### Secondary Fix (Defensive)
Ensure `parseBulbState()` accepts and preserves alias parameter:
```kotlin
private fun parseBulbState(
    ip: String, 
    mac: String, 
    result: JsonObject, 
    systemConfig: JsonObject? = null,
    existingAlias: String? = null  // NEW PARAMETER
): WizBulb {
    // ... existing logic ...
    return WizBulb(
        // ... existing fields ...
        alias = existingAlias ?: "",  // Use existing alias if provided
        // ...
    )
}
```
Then update callers to pass existing alias when available.

## Validation

### Targeted Checks
1. **Unit test**: Add bulb with custom alias, verify alias is preserved after addBulb()
2. **Integration test**: Complete setup flow with renamed bulbs, verify aliases persist after app restart
3. **Manual test**: 
   - Discover bulbs in setup
   - Rename all bulbs
   - Complete setup
   - Verify names in main screen
   - Restart app
   - Verify names still correct

### Next-Best Check (if full validation unavailable)
1. Add logging to `refreshBulb()` to log `oldBulb.alias` and `finalBulb.alias`
2. Verify logs show alias is preserved through refresh
3. Check persisted storage file to confirm aliases are saved

## Stop/Escalation Rules

### Ask via intercom when:
- The fix requires changes to serialization format
- The fix requires architectural changes to state management
- Multiple reasonable solutions exist and need design decision
- Testing reveals the issue is in a different component than expected

### Enough evidence is enough when:
- All success criteria are met
- No hard constraints are violated
- Validation tests pass
- Code review confirms no regressions introduced

### Stop when:
- Fix introduces new bugs in discovery or bulb control
- Fix causes performance degradation (blocking, deadlocks)
- Fix breaks existing functionality
- All reasonable approaches have been exhausted without success

## Resolved Questions and Assumptions

### Resolved Questions
1. **Where does ESPXXXXXXXX come from?** → It's the bulb's `moduleName` from system config
2. **How is displayName calculated?** → `alias.ifBlank { moduleName ?: mac }`
3. **Where are bulbs renamed during setup?** → `renameSetupBulb()` updates `_discoveredSetupBulbs`
4. **How are setup bulbs added to main list?** → `completeOnboarding()` calls `repository.addBulb(bulb)`

### Assumptions
1. The user-provided alias is non-blank when rename is confirmed (dialog prevents blank)
2. The `_discoveredSetupBulbs` state is correctly updated by `renameSetupBulb()`
3. The issue is specifically with alias preservation, not other bulb properties
4. The persistence layer correctly serializes/deserializes the alias field

### Open Questions (for next agent to investigate)
1. Does the issue occur with both `setupDiscovery()` and `startDeepScan()`?
2. Is the alias lost immediately after setup, or only after app restart?
3. What does the persisted data look like after setup?
4. Are the background refresh coroutines completing before or after persistence?
