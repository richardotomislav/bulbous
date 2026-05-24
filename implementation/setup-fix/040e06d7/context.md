# Context: Setup Fix - Prevent Auto-Discovery During Onboarding

## Problem

When users rename bulbs during the setup/onboarding flow, those renamed bulbs don't persist because auto-discovery runs before setup and causes MAC conflicts. The auto-discovery process discovers bulbs with their default names and adds them to the repository, then when the user renames a bulb during setup and tries to save it, there's already a bulb with that MAC address in the repository with the old name.

## Root Cause

The `BulbousApplication` and `BulbViewModel` both automatically trigger bulb discovery on startup, which populates the repository with discovered bulbs using their default names (typically MAC addresses or generic names). When the user then goes through the onboarding flow and renames bulbs, the `completeOnboarding()` function tries to add these renamed bulbs, but they conflict with the already-discovered bulbs that have the same MAC addresses.

## Solution Overview

Introduce an `isInOnboarding` flag in `AppSettings` that:
1. Prevents auto-discovery when the app is in onboarding mode
2. Allows the setup flow to discover bulbs without conflicts
3. Properly merges setup bulbs with existing ones when onboarding completes
4. Preserves user-set properties (alias, iconType, etc.) during merges

## Key Changes

### 1. AppSettings Model
- Added `isInOnboarding: Boolean = false` field

### 2. Discovery Prevention
- `BulbousApplication`: Check `isInOnboarding` before calling `discoverBulbs()`
- `BulbViewModel.init`: Check `isInOnboarding` before auto-discovering

### 3. Onboarding Flow Control
- `App.kt`: Set `isInOnboarding = true` when entering onboarding
- `BulbViewModel.completeOnboarding()`: Clear `isInOnboarding` and `isOnboardingCompleted` flags

### 4. Bulb Merging
- `BulbRepository.addOrUpdateBulb()`: New function to merge bulbs, preserving user-set fields
- `BulbViewModel.completeOnboarding()`: Use `addOrUpdateBulb()` instead of `addBulb()`

### 5. Field Preservation
- `refreshBulb()`: Preserve `iconType` in addition to other fields
- `discoverBulbs()`: Preserve `iconType` in addition to other fields

## Expected Behavior After Fix

1. User starts app for first time (isOnboardingCompleted = false)
2. App detects onboarding mode, sets isInOnboarding = true
3. Auto-discovery is skipped
4. User goes through onboarding, discovers and renames bulbs
5. User completes onboarding
6. `completeOnboarding()` merges setup bulbs using `addOrUpdateBulb()`
7. isInOnboarding flag is cleared
8. isOnboardingCompleted flag is set
9. Subsequent app starts will auto-discover normally
10. Renamed bulbs persist correctly
