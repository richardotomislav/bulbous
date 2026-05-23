# Work Item: String Migration Sweep

## Goal
Extract all remaining hardcoded strings into the shared `strings.xml` resource.

## Acceptance Criteria
- [ ] No raw strings used in `ScanningScreen`, `SetupScreen`, `BulbCard`, or `BulbControlScreen`.
- [ ] All `contentDescription` tags use string resources for accessibility.
- [ ] Enums/Descriptions (like `bulb.modeDescription`) are localized.

## Technical Details
- Source: `composeApp/src/commonMain/composeResources/values/strings.xml`
- Access: `stringResource(Res.string.key_name)`
