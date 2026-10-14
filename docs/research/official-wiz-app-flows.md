# Official WiZ app — flow and feature reference

Captured 2026-10-14 from a device (`R3GL300NTMH`, 1080x2340) running `com.wizconnected.wiz2`
(UI in Spanish). Screenshots + UI dumps: `.scratch/official-wiz/` (local, not committed).
Purpose: ground the Bulbous redesign in what users of the official app already see.

## Bottom navigation

`Inicio` | `Biblioteca` | [center W = quick-action folder] | `Automatizar` | `Descubrir`

- **Inicio**: greeting header ("Hola Richardos / PuertoCasa"), top-right `+` (add device) and gear
  (house settings). Section "Habitaciones" with room cards; each card has a master toggle.
- **W (center)**: bottom sheet "Carpeta de acción rápida" — quick actions: Encender todo /
  Apagar todo / Añadir acción rápida. (Screenshot 10)
- **Automatizar**: pills `Programaciones` (schedules, empty state + "+") / `Ritmos` (rhythms). (08)
- **Descubrir**: product promo (EXPLORAR), "Consejos y novedades" articles, Matter/integrations
  pages. (09; 11-16 mixed article pages — mapping uncertain)

## Room screen (screens 02 / 18 / 29)

- Header: back, room avatar, name, master toggle, gear; a banner card showing the room's
  current light mode ("Dim-to-warm") when fresh.
- Pills: `Habitación` (list icon) | `Modos de luz` (color-wheel icon) | `Escenas` (clapper icon).
- **Habitación (devices)**: device cards — icon, name, toggle, and an **inline gradient
  brightness bar** under each row; "..." overflow.
- **Modos de luz** (06): sections **Blanco** (Blanco cálido, Luz de día, Blanco frío,
  Dim-to-warm) + **Funcional** (Luz nocturna, Acogedor, Relax, Concentración, Hora de la tele);
  bottom segmented tabs `Diario | Dinámica | Color` (Diario active here).
- **Escenas** (04/05): *user-captured* scenes — "Captura tu configuración de iluminación actual
  (colores, efectos y brillo) para activarla más tarde mediante la aplicación, la voz o los
  accesorios." Empty state + "+".

## Device screen (screens 03 / 21 / 31; 22 / 23)

- Header: back, bulb avatar, name, toggle, "..." overflow, ∞ icon.
- Body is a bottom-tabbed control surface: **Diario | Dinámica | Color**.
  - **Diario** (22): Blanco + Funcional preset lists (same vocabulary as room modes).
  - **Dinámica** (13?/23): effect scenes — Diwali, Luz de vela, Pulso, Blanco dorado,
    Steampunk, Alarma de luz.
  - **Color** (31): CCT slider (warm→cool gradient), swatch row (favorite + 3 presets + `CCT`
    pill selector), brightness bar with small/big sun icons at the ends.
- Brightness bar is persistent above the tab row on all device tabs.

## Biblioteca (07)

- "Sincronización de luz": cards Música / Televisión / Deportes (sync modes).
- "Creación del modo de luz": Crear / Mis creaciones.
- "Categorías": Escenas (save a room configuration as a scene) and more below the fold.

## House settings (25) and its leaves

- Account card (signed in), current house + timezone; Members (+ invite).
- Grid: Habitaciones, Luces, Accesorios, Actualización de firmware, Seguridad, Cronología.
- **Seguridad** (27/28): "Configuración de comunicación local" — the **"Permitir local"** toggle
  that enables local UDP control (our app's prerequisite). Copy notes: turning it off disables
  SpaceSense, TV sync, music sync and monitoring routines — i.e. those features ride local UDP.
- **Cronología** (26): light-event history per date/room (empty state captured).
- **Add device** (24): "Buscando dispositivos por Bluetooth…" + product-type grid. Official
  onboarding is **Bluetooth-based**, account-bound.

## Deltas vs Bulbous (current)

| Aspect | Official | Bulbous today |
|---|---|---|
| Onboarding | Bluetooth search + account | UDP broadcast + manual IP, no account |
| Scene names | Diwali, Steampunk, Pulso, Blanco dorado… | Scenes 1-35 table (Ocean, Romance…) |
| Device rows | Inline brightness bars | Plain cards |
| Room modes | One-tap whites/functional presets | Scenes grid only |
| Captured scenes | First-class ("Escenas") | None |
| Quick actions | Center W folder (all on/off) | Global toggle button |
| History | Cronología (cloud) | None (local logs only) |
| A11y | Many nodes without content-desc (gap) | Publish-grade bar should beat this |

## Workshop notes

- Official "Escenas" = capture/restore current config; locally viable by storing the applied
  `setPilot` params per room/group and re-applying (no cloud needed).
- "Pulso" maps to the protocol `pulse` method; dynamic list maps onto protocol scenes + speed.
- Sync features (SpaceSense/TV/música/deportes) appear account/cloud-assisted; out of the
  strict-controller scope unless re-scoped.
