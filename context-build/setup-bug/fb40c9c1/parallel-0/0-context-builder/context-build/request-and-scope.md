# Setup Screen Bug: Rename Step Doesn't Conserve Settings

## 1. Expected vs Actual Behavior

**Expected Behavior:**
- User discovers bulbs during setup (ScanningScreen)
- User renames bulbs via RenameDialog (sets custom alias)
- After completing onboarding, bulbs retain their custom names permanently
- Bulb display name shows user-provided alias

**Actual Behavior:**
- User renames bulbs successfully during setup
- After completing onboarding, bulb names revert to default format (ESPXXXXXXXX)
- Display name falls back to `moduleName` or `mac` address, indicating alias is blank/empty

## 2. User Intent and Constraints

**User Intent:**
- Permanently assign human-readable names to discovered bulbs during initial setup
- Have these names persist across app restarts and sessions
- Identify bulbs by custom names rather than technical identifiers (MAC/moduleName)

**Constraints:**
- Setup flow uses separate `_discoveredSetupBulbs` state in BulbViewModel
- Bulbs must be added to main repository via `completeOnboarding()`
- Bulb discovery creates WizBulb instances with default `alias = ""`
- `displayName` property uses `alias.ifBlank { moduleName ?: mac }` fallback chain
- ESPXXXXXXXX is the bulb's `moduleName` from system config

## 3. Non-Goals

- Fixing general bulb renaming outside setup flow
- Addressing discovery failures or network issues
- Modifying the WiZ protocol communication
- Changing the persistence storage format
- Fixing unrelated UI/UX issues in setup screens

## 4. Open Questions Requiring Clarification

1. **Timing of name loss**: Does the name revert immediately after completing setup (while app remains open), or only after app restart?
   - *Impact*: Determines if issue is in-memory state management vs. persistence

2. **Scope of issue**: Does this affect all renamed bulbs, or only specific ones?
   - *Impact*: Could indicate race condition vs. systematic data loss

3. **Setup flow variations**: Does this occur with both `setupDiscovery()` (regular discovery) and `startDeepScan()` (subnet scan)?
   - *Impact*: Narrows down which discovery path has the bug

4. **Refresh behavior**: Are the background `refreshBulb()` calls (triggered in `addBulbInternal`) completing successfully?
   - *Impact*: Confirms if refresh is overwriting alias values

5. **Persistence verification**: After setup, does the persisted data contain the correct aliases, or are they already lost in memory?
   - *Impact*: Distinguishes between persistence bug vs. in-memory state bug

## 5. Decisions Affecting Handoff

### Confirmed Facts (from codebase analysis):

1. **Bulb creation**: `parseBulbState()` in `BulbousProtocol.kt:55-69` creates WizBulb instances **without setting the `alias` parameter**, resulting in default `alias = ""`

2. **Rename flow**: `renameSetupBulb()` in `BulbViewModel.kt:454-459` correctly updates `_discoveredSetupBulbs` with new alias via immutable update

3. **Onboarding completion**: `completeOnboarding()` in `BulbViewModel.kt:427-443` adds all `_discoveredSetupBulbs` to repository via `repository.addBulb(bulb)`

4. **Background refresh race**: `addBulbInternal()` in `BulbRepository.kt:124-130` launches `refreshBulb()` in background coroutine **after** adding bulb to state

5. **Refresh preservation logic**: `refreshBulb()` in `BulbRepository.kt:267-289` attempts to preserve alias via `refreshedBulb.copy(alias = oldBulb.alias, ...)`

6. **Display fallback**: `displayName` in `BulbousBulb.kt:36-37` uses `alias.ifBlank { moduleName ?: mac }`, so blank alias shows moduleName (ESPXXXXXXXX)

### Suspected Root Cause:

**Primary hypothesis**: Race condition in `addBulbInternal()` where background `refreshBulb()` coroutine may execute before or during bulb state synchronization, causing `oldBulb` lookup in `refreshBulb()` to potentially retrieve a bulb without the user's alias.

**Secondary hypothesis**: The `parseBulbState()` function doesn't include `alias` parameter, so any bulb refresh from network always returns `alias = ""`, and if the `oldBulb.alias` is somehow blank during the copy operation, the alias is lost.

**Tertiary hypothesis**: Mutex usage inconsistency - `addBulb()` uses mutex, but `addBulbInternal()` does not, while `refreshBulb()` uses mutex for lookup, potentially creating deadlock or stale read scenarios.

### Key Files for Investigation:

- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt` (lines 427-443, 454-459)
- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt` (lines 124-130, 267-289)
- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/protocol/BulbousProtocol.kt` (lines 55-69)
- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/model/BulbousBulb.kt` (lines 36-37)
- `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/ui/screens/ScanningScreen.kt` (lines 218-222)

### Validation Path:

1. Add logging to `renameSetupBulb()` to confirm alias is being set in `_discoveredSetupBulbs`
2. Add logging to `addBulbInternal()` to confirm bulb with alias is added to repository
3. Add logging to `refreshBulb()` to verify `oldBulb.alias` value during copy operation
4. Check persisted storage after setup to see if aliases are saved correctly
5. Verify if issue occurs when `startDeepScan()` vs `setupDiscovery()` is used

### Risk Assessment:

- **High**: Data loss (user customizations)
- **Medium**: User confusion and frustration
- **Low**: No security or safety implications

### Implementation Complexity:

- **Low**: If fix is simply ensuring alias is preserved during refresh
- **Medium**: If requires refactoring discovery/refresh flow
- **High**: If requires changing serialization or state management architecture
