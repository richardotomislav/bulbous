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

**Schedule** (Programación):
A recurring rule that applies a saved action to a Bulb or Room at a local time on chosen days; runs from the app, never from the bulb.
_Avoid_: Automation, Routine, Rule

**Timer** (Temporizador):
A one-shot countdown that applies an action to a Bulb or Room when it elapses.
_Avoid_: Schedule, Countdown, Alarm

**Rhythm** (Ritmo):
The bulb's own vendor-provisioned daily light preset. The app can re-activate it, never create or edit it.
_Avoid_: Schedule, Circadian, Automation

**Capability**:
What a Bulb actually supports — color, tunable temperature and its range, dimming — as reported by the bulb itself.
_Avoid_: Feature, Profile, Model

**Bulb details** (Detalles de la bombilla):
The read-only facts about a physical Bulb — firmware, module, MAC, IP, signal, last seen — plus its maintenance actions.
_Avoid_: Diagnostics, Debug, Info
