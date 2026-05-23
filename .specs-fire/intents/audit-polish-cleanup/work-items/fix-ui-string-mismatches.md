# Work Item: fix-ui-string-mismatches

## Description
Correct mismatched string resources in the UI, specifically the top bar power toggle in `BulbControlScreen` which currently uses `toggle_all` instead of a bulb-specific toggle string.

## Acceptance Criteria
- [ ] `BulbControlScreen.kt` top bar toggle `contentDescription` is fixed.
- [ ] Audit of other screens for similar string mismatches is completed.

## Complexity
Low

## Mode
autopilot
