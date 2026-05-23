# Work Item: Bulb Icon System Implementation

## Goal
Allow users to select and persist a specific icon for each bulb.

## Acceptance Criteria
- [ ] `WizBulb` model extended with an `iconType` enum or string.
- [ ] Icon picker dialog or bottom sheet implemented.
- [ ] Persistence layer updated to save/load the selected icon.
- [ ] `BulbCard` and `BulbControlScreen` reflect the selected icon.

## Technical Details
- **Source**: [Iconify (MDI Set)](https://iconify.design/)
- **Selected Icons**:
  - `desk_lamp` (mdi:lamp)
  - `ceiling_light` (mdi:ceiling-light)
  - `bedside_lamp` (mdi:lamp-variant)
  - `floor_lamp` (mdi:floor-lamp)
  - `light_strip` (mdi:led-strip-variant)
  - `pendant_light` (mdi:pendant-light)
  - `wall_light` (mdi:wall-sconce)
- Use XML Vector Drawables in `commonMain/composeResources/drawable` for offline support.
