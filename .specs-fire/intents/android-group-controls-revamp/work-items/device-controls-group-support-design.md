# Design Document: Add Group Support to Device Controls

This design document outlines the integration of bulb groups into the Android Quick Access Device Controls (`ControlsProviderService`) layer.

## State Aggregation

The state of a bulb group is aggregated reactively in `BulbRepository` and exposed via the `bulbs` StateFlow:
- **State (On/Off)**: The group is ON if any member bulb is ON.
- **Brightness**: The group's brightness is the mathematical average of all member bulbs.
- **Online Status**: The group is online if any member bulb is online.

## Visual Distinctions

To ensure groups and individual bulbs are clearly distinguishable on system-level control surfaces:

### Stateless Controls (Enumerate All)
- **Individual Bulbs**: 
  - Title: Bulb Alias / Display Name
  - Subtitle: Bulb IP address (e.g. `192.168.1.50`)
- **Groups**:
  - Title: Group Name
  - Subtitle: `"Bulb Group"` (clearly indicating it controls multiple bulbs)

### Stateful Controls (Subscribed)
- **Individual Bulbs**:
  - Title: Bulb Alias / Display Name
  - Subtitle: `"On | <Dimming>%"` or `"Off"`
- **Groups**:
  - Title: Group Name
  - Subtitle: `"Group | On (<Dimming>%)"` or `"Group | Off"`

## Control Templates & Action Handling

Both individual bulbs and groups will utilize the standard `ToggleRangeTemplate` (a toggle switch combined with a brightness slider):
- **On/Off Toggle (`BooleanAction`)**: Handled via `repository.toggleBulb(controlId)`. If `controlId` starts with `"group_"`, the repository propagates the toggle action to all online member bulbs simultaneously.
- **Brightness Change (`FloatAction`)**: Handled via `repository.setBrightness(controlId, dimming)`. If `controlId` starts with `"group_"`, the repository sets the brightness on all online member bulbs.

## Acceptance Checklist
- [x] Stateless builder emits groups with `"Bulb Group"` subtitle.
- [x] Stateful builder updates groups with `"Group | On (<Dimming>%)"` or `"Group | Off"`.
- [x] Stateful builder updates bulbs with `"On | <Dimming>%"` or `"Off"`.
- [x] Actions route correctly via `repository.toggleBulb` and `repository.setBrightness`.
