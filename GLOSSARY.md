# Bulbous

WiZ-bulb controller (Android + desktop) that talks to bulbs directly over the LAN (reverse-engineered UDP + JSON), with no cloud account.

## Language

**Home**:
A named physical location owning bulbs; the active one switches automatically by Wi-Fi network.
_Avoid_: House, Site, Location

**Room**:
A user-defined multi-bulb control entity inside a Home — commands sent to a Room fan out to its members.
_Avoid_: Group, Zone

**Bulb**:
A physical WiZ device discovered on the LAN; identified by MAC.
_Avoid_: Lamp, Light, Device

**Light mode** (Modo de luz):
A one-tap preset that applies protocol parameters (temp / dimming / scene id) to a Bulb or Room — e.g. Blanco cálido, Relax, Dim-to-warm.
_Avoid_: Scene, Mood, Preset

**Scene**:
A user-captured snapshot of the current settings of a Bulb or Room, re-appliable on demand.
_Avoid_: Snapshot, Preset

**Effect**:
A phone-driven animation streamed to bulbs over UDP (breathing, color cycling, pulse).
_Avoid_: Dynamic scene, Escena dinámica, Animation

**Quick action**:
A saved command reachable from the center-button sheet (e.g. all-off, a Room's Scene).
_Avoid_: Shortcut, Favorite, Automation

**Hidden bulb**:
A discovered bulb excluded from all user-facing surfaces without being deleted.
_Avoid_: Disabled, Ignored
