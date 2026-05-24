# Setup Screen Rename Bug - Validation and Risks

## Bug Description
Setup screen bulb rename does not persist. After user renames bulbs during onboarding and completes setup, bulb names revert to default ESPXXXXXXXX (moduleName from bulb's system config).

## Root Cause Analysis

### Primary Issue: Race Condition in Bulb Addition
1. **Initial Discovery on App Start**: `BulbousApplication.onCreate()` automatically calls `repository.discoverBulbs()` which adds all discovered bulbs to the repository with default names (empty alias, moduleName from bulb)
2. **Setup Flow**: User discovers bulbs via `setupDiscovery()` which populates `_discoveredSetupBulbs` (filtered to exclude bulbs already in main list)
3. **Rename**: User renames bulbs in `_discoveredSetupBulbs`
4. **Onboarding Completion**: `completeOnboarding()` calls `repository.addBulb(bulb)` for each renamed bulb
5. **Add Failure**: `addBulb()` checks if bulb already exists by MAC and **fails silently** if it does (returns `Result.failure`)
6. **Result**: Renamed bulbs are never added; only the original auto-discovered bulbs (with default names) persist

### Secondary Issue: Missing Field Preservation
Even if bulbs were added successfully, two functions fail to preserve `iconType` during state updates:
- `BulbRepository.refreshBulb()` (line ~275-282): Preserves alias, homeId, hasRgb, hasTemp, cctRange, moduleName but **NOT iconType**
- `BulbRepository.discoverBulbs()` (line ~715-721): Same preservation list, **missing iconType**

This causes iconType to reset to default `BulbIconType.STANDARD` on any refresh/discovery.

## Likely Failure Modes

| Failure Mode | Probability | Impact | Detection |
|--------------|-------------|--------|-----------|
| Bulb already exists, addBulb fails | HIGH | User's rename is completely lost | Log: "Bulb with MAC X already exists" |
| Race condition between add and auto-save | MEDIUM | Inconsistent state | Check persistence after onboarding |
| iconType not preserved on refresh | HIGH | Icon resets to default | Visual regression |
| moduleName overwrites alias | LOW | Only if alias preservation fails | Name displays as ESPXXXXXXXX |
| Persistence write failure | LOW | All changes lost | Check file permissions |

## Edge Cases

### 1. First-Time User Flow
- **Scenario**: Fresh install, no persisted bulbs
- **Expected**: Initial discovery adds bulbs; setup allows rename; onboarding completion updates existing bulbs
- **Actual**: addBulb fails because bulbs already exist from initial discovery
- **Impact**: Renames lost

### 2. Re-running Onboarding
- **Scenario**: User clears data and re-runs onboarding
- **Expected**: Same as first-time user
- **Actual**: Same failure
- **Impact**: Renames lost

### 3. Bulb IP Changes Between Discovery and Setup
- **Scenario**: Bulb's IP changes between initial discovery and setup completion
- **Expected**: Bulb should be updated with new IP
- **Actual**: addBulb fails on MAC conflict; refreshBulb may fail on old IP
- **Impact**: Bulb becomes unreachable, rename lost

### 4. Multiple Bulbs with Same MAC (Impossible but defensive)
- **Scenario**: Duplicate MAC in discovery results
- **Expected**: Handle gracefully
- **Actual**: Last one wins in map, potential data loss
- **Impact**: Inconsistent state

### 5. Concurrent Discovery Operations
- **Scenario**: Initial discovery still running when setup discovery starts
- **Expected**: Both complete, setup discovery uses freshest data
- **Actual**: Race condition on `_bulbs` state
- **Impact**: Undefined behavior

### 6. Network Errors During Onboarding
- **Scenario**: Network fails during addBulb or saveBulbs
- **Expected**: Error shown to user, retry option
- **Actual**: Silent failure (exception caught but not surfaced)
- **Impact**: User thinks setup succeeded but changes not saved

### 7. App Restart After Onboarding
- **Scenario**: User completes onboarding, restarts app
- **Expected**: Renamed bulbs persist
- **Actual**: If addBulb failed, original names persist; if addBulb succeeded but iconType not preserved, icons reset
- **Impact**: Partial data loss

## Test Strategy

### Unit Tests
```bash
# Test addBulb with existing MAC
ktlint test addBulbExistingMacTest
# Test iconType preservation in refreshBulb
ktlint test refreshBulbPreservesIconType
# Test iconType preservation in discoverBulbs
ktlint test discoverBulbsPreservesIconType
```

### Integration Tests
```bash
# Simulate first-time onboarding flow
./gradlew :composeApp:test -P test=onboardingFlowTest

# Verify persistence after onboarding
./gradlew :composeApp:test -P test=onboardingPersistenceTest
```

### Manual Test Commands
```bash
# 1. Clean install
adb uninstall com.rtapps.bulbous
adb install -r -d composeApp/build/outputs/apk/debug/composeApp-debug.apk

# 2. Start app, verify onboarding starts
adb shell am start -n com.rtapps.bulbous/.MainActivity

# 3. Complete discovery in setup screen
# 4. Rename all discovered bulbs
# 5. Click "Continue to App"
# 6. Verify bulb names in main list match renamed values

# 7. Restart app
adb shell am force-stop com.rtapps.bulbous
adb shell am start -n com.rtapps.bulbous/.MainActivity
# 8. Verify names persist after restart

# 9. Check logs for addBulb failures
adb logcat | grep -i "already exists"
```

### Validation Commands
```bash
# Check persisted bulb data (Android)
adb shell run-as com.rtapps.bulbous cat /data/data/com.rtapps.bulbous/files/bulbs.json

# Check persisted bulb data (Desktop)
cat ~/.wiz_controller/bulbs.json

# Verify alias and iconType fields are present
jq '.[] | {mac, alias, iconType}' ~/.wiz_controller/bulbs.json
```

## Dependency/API Concerns

### Kotlin Coroutines
- **Issue**: Silent exception handling in `completeOnboarding()` catches all exceptions including `addBulb` failures
- **Risk**: User not notified of failures
- **Mitigation**: Check Result return values, surface errors to UI

### Serialization (kotlinx.serialization)
- **Issue**: `WizBulb` data class uses `@Serializable`; new fields must be handled carefully
- **Risk**: Adding `iconType` preservation might break backward compatibility
- **Mitigation**: Use `ignoreUnknownKeys = true` in Json configuration (already done)

### Platform-Specific Storage
- **Android**: `BulbStorage.android.kt` uses SharedPreferences via `BulbStoragePersistenceAdapter`
- **Desktop**: `FileBulbStorage.kt` uses JSON files in `~/.wiz_controller/`
- **Risk**: Different persistence mechanisms might have different failure modes
- **Mitigation**: Test on both platforms

### Network Operations
- **Issue**: UDP discovery is unreliable; retries and timeouts are implemented
- **Risk**: Bulb state might be stale if refresh fails
- **Mitigation**: Already handled with fallback discovery in `refreshBulb`

## Escalation Rules

### Stop and Escalate Immediately
- **Condition**: Data loss affecting user's existing bulb configurations (not just onboarding)
- **Action**: Stop all changes, notify team, investigate backup/restore options

### Escalate After Investigation
- **Condition**: Bug affects multiple users AND requires infrastructure changes
- **Action**: Document findings, create ticket, propose solution

### Continue with Caution
- **Condition**: Bug is isolated to onboarding flow, fix is localized to `completeOnboarding()` and preservation logic
- **Action**: Implement fix, test thoroughly, monitor

### Escalation Contacts
- Primary: Backend team (if persistence layer changes needed)
- Secondary: QA team (for test coverage validation)
- Tertiary: Product team (for UX impact assessment)

## Risk Assessment

### Severity: HIGH
- **User Impact**: Complete loss of user customization (names, icons) during first use
- **Frequency**: Affects ALL first-time users and users who re-run onboarding
- **Persistence**: Data loss persists until user manually renames bulbs again

### Risk Matrix
| Likelihood | Impact | Risk Level |
|-----------|--------|------------|
| High | High | Critical |
| High | Medium | High |
| Medium | High | High |
| Medium | Medium | Medium |
| Low | High | Medium |

**Overall Risk**: HIGH - Critical for onboarding flow, affects core user experience

## Proposed Fix Priority
1. **P0 (Critical)**: Fix `completeOnboarding()` to handle existing bulbs (update instead of add)
2. **P0 (Critical)**: Add `iconType` to preservation list in `refreshBulb()` and `discoverBulbs()`
3. **P1 (High)**: Surface errors from `completeOnboarding()` to UI
4. **P2 (Medium)**: Consider disabling auto-discovery on app start or making it conditional on onboarding state

## Validation Checklist
- [ ] `addBulb` returns success for all bulbs during onboarding
- [ ] Renamed bulbs appear with correct names in main list
- [ ] Renamed bulbs persist after app restart
- [ ] IconType is preserved after refresh/discovery
- [ ] No "already exists" errors in logs during onboarding
- [ ] Network errors during onboarding are surfaced to user
- [ ] Both Android and Desktop platforms work correctly
