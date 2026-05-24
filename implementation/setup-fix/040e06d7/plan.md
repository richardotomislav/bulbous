# Implementation Plan - Setup Fix (040e06d7)

## Goal
Fix the bug where renamed bulbs during setup don't persist because auto-discovery runs before setup and causes MAC conflicts.

## Tasks (in order)

### 1. Add isInOnboarding field to AppSettings
- **File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/model/AppSettings.kt`
- **Action**: Add `val isInOnboarding: Boolean = false` to the data class
- **Purpose**: Track when app is in onboarding mode to prevent auto-discovery

### 2. Prevent auto-discovery in BulbousApplication
- **File**: `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/BulbousApplication.kt`
- **Action**: 
  - Load settings before calling `discoverBulbs()`
  - Only call `discoverBulbs()` if `!settings.isInOnboarding`
- **Purpose**: Prevent auto-discovery at app startup when in onboarding mode

### 3. Prevent auto-discovery in BulbViewModel.init
- **File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt`
- **Action**: 
  - Check `repository.settings.value.isInOnboarding` before calling `discover()` in init block
  - Only auto-discover if not in onboarding mode
- **Purpose**: Prevent auto-discovery in ViewModel initialization when in onboarding mode

### 4. Set onboarding flag when entering setup flow
- **File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/App.kt`
- **Action**: In the onboarding state case, set `isInOnboarding = true` in settings before showing OnboardingScreen
- **Purpose**: Activate the onboarding mode flag when user enters setup

### 5. Add addOrUpdateBulb to BulbRepository
- **File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt`
- **Action**: Add new function that:
  - Updates existing bulb if MAC exists
  - Adds new bulb if MAC doesn't exist
  - Preserves all existing fields (alias, homeId, iconType, hasRgb, hasTemp, cctRange, moduleName) when updating
- **Purpose**: Allow merging of setup bulbs without losing user-set properties

### 6. Modify completeOnboarding to merge setup bulbs
- **File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/viewmodel/BulbViewModel.kt`
- **Action**: 
  - Use `addOrUpdateBulb()` for each bulb in `_discoveredSetupBulbs`
  - Clear `isInOnboarding` flag in settings
  - Clear setup state after completion
- **Purpose**: Properly merge setup bulbs while preserving user customizations

### 7. Ensure iconType preservation in refreshBulb and discoverBulbs
- **File**: `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt`
- **Action**: Add `iconType` to the preservation list in both functions
- **Purpose**: Ensure user-selected icons persist across refreshes and discoveries

## Constraints

- Use existing patterns (StateFlow, mutex, repository methods)
- Maintain backward compatibility
- Don't break existing discovery for non-onboarding flows
- Preserve all bulb state during merge operations

## Validation

- Build must succeed
- No compilation errors
- Follow existing code style and patterns
- Test onboarding flow to ensure no MAC conflicts
- Verify renamed bulbs persist correctly after onboarding

## Dependencies

- All tasks must be completed in order
- Task 5 (addOrUpdateBulb) must be complete before Task 6
- Tasks 1-4 can be done in parallel but Task 5-7 depend on earlier tasks
