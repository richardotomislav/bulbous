# One UI Design Spec — Coding Agent Reference
> Extracted from the One UI Design Kit (Community), covering One UI 7, 8.0, and 8.5 components.
> Use this document as the ground truth when implementing any One UI–compatible Android screen.

---

## 1. Design Tokens

### 1.1 Color Palette

One UI uses a strict **dark / light** dual-theme system. Never mix tokens across themes.

#### Dark Theme
| Token | Hex | Usage |
|---|---|---|
| `background` | `#0D0D0D` | Screen/page background |
| `surface` | `#1C1C1C` | Cards, containers, dialogs |
| `surface-elevated` | `#2A2A2A` | Menus, sheets, elevated cards |
| `surface-glass` | `rgba(30,30,30,0.80)` | Blurred dialogs (One UI 8+) |
| `on-surface` | `#FFFFFF` | Primary text |
| `on-surface-secondary` | `rgba(255,255,255,0.55)` | Subtitles, muted text |
| `separator` | `rgba(255,255,255,0.08)` | Dividers between list items |
| `separator-dotted` | `rgba(255,255,255,0.20)` | Dotted dividers in menus |

#### Light Theme
| Token | Hex | Usage |
|---|---|---|
| `background` | `#F2F2F7` | Screen/page background |
| `surface` | `#FFFFFF` | Cards, containers, dialogs |
| `surface-elevated` | `#F0F0F0` | Menus, sheets |
| `surface-glass` | `rgba(220,215,230,0.75)` | Blurred dialogs (One UI 8+) |
| `on-surface` | `#000000` | Primary text |
| `on-surface-secondary` | `rgba(0,0,0,0.45)` | Subtitles, muted text |
| `separator` | `rgba(0,0,0,0.08)` | Dividers |
| `separator-dotted` | `rgba(0,0,0,0.18)` | Dotted dividers |

#### Brand / Accent
| Token | Hex | Usage |
|---|---|---|
| `accent-blue` | `#3478F6` | Switches (on), sliders, active indicators, solid buttons |
| `accent-blue-alt` | `#2196F3` | Alternative blue seen in some active states |
| `accent-teal` | `#00BCD4` | Gradient button end, search gradient highlight |
| `accent-green` | `#1DB954` | Outlined button stroke (Connected) |
| `accent-red` | `#E8534B` | FAB, error states |
| `accent-orange` | `#FF6D00` | "New" badge chip |
| `gradient-blue-teal` | `linear-gradient(90deg, #3478F6, #00BCD4)` | Gradient buttons, gradient search |

---

### 1.2 Typography

One UI uses the **Samsung Sans** typeface (fall back to `sans-serif` / system font on non-Samsung devices).

| Role | Weight | Size (sp) | Line Height | Usage |
|---|---|---|---|---|
| `display` | Bold (700) | 32 | 1.2 | Page hero titles (Enlarged Headers) |
| `title-large` | Bold (700) | 24–28 | 1.25 | Section/component header in the kit |
| `title-medium` | SemiBold (600) | 20 | 1.3 | App bar title, dialog title |
| `title-small` | SemiBold (600) | 16 | 1.35 | Card primary label |
| `body-large` | Regular (400) | 16 | 1.5 | Body copy in dialogs/containers |
| `body-medium` | Regular (400) | 14 | 1.5 | Default list item text |
| `body-small` | Regular (400) | 12 | 1.4 | Supporting/subtitle text |
| `label` | Medium (500) | 12 | 1.2 | Nav bar labels, chip labels |
| `button` | Bold (700) | 14–16 | 1.0 | Button text, dialog action text |

---

### 1.3 Spacing

One UI uses an **8dp base grid**.

| Token | Value | Common usage |
|---|---|---|
| `space-xs` | 4dp | Icon-to-label gaps |
| `space-sm` | 8dp | Inner padding tight |
| `space-md` | 16dp | Standard horizontal padding in containers |
| `space-lg` | 24dp | Section spacing, dialog padding |
| `space-xl` | 32dp | Hero section padding |
| `list-item-height` | 56dp | Standard list row |
| `list-item-height-double` | 72dp | List row with supporting text |
| `nav-bar-height` | 56dp | Bottom navigation bar |
| `app-bar-height` | 56dp | Top app bar (collapsed) |
| `app-bar-height-expanded` | 112dp | Top app bar (expanded with subtitle) |

---

### 1.4 Corner Radius

One UI is characterized by **heavy rounding** — especially pill shapes and squircles.

| Token | Value | Usage |
|---|---|---|
| `radius-xs` | 8dp | Small internal elements |
| `radius-sm` | 12dp | Chips, small cards |
| `radius-md` | 16dp | Standard cards, containers |
| `radius-lg` | 24dp | Dialogs, sheets, menus |
| `radius-xl` | 28dp | Navigation rail items, large panels |
| `radius-pill` | 50% (9999dp) | Buttons, switches, search bars, FAB |
| `radius-squircle` | Superellipse (28dp) | App icon shapes, album thumbnails, large chip icons |

> **Squircle note:** One UI app icon shapes use a superellipse (not a standard rounded rect). In Android XML: use `ShapeAppearance` with `cornerFamily="rounded"` and `cornerSize="28%"`. For CSS approximation: `border-radius: 22.5%`.

---

### 1.5 Elevation & Shadow

One UI avoids heavy drop shadows. Elevation is conveyed primarily through **background color contrast**.

| Level | dp | Dark bg color | Light bg color |
|---|---|---|---|
| 0 (flat) | 0 | `#0D0D0D` | `#F2F2F7` |
| 1 (card) | 1 | `#1C1C1C` | `#FFFFFF` |
| 2 (menu/sheet) | 4 | `#2A2A2A` | `#F0F0F0` |
| 3 (dialog) | 8 | `#2A2A2A` | `#FFFFFF` |

Dialogs in One UI 8+ additionally use `backdrop-filter: blur(20px)` with a semi-transparent surface color.

---

## 2. Component Catalog

Each component entry follows this structure:
- **Variants** — list of design variants shown in the kit
- **Anatomy** — named sub-elements
- **Specs** — dimensions, colors, radius, typography
- **States** — interactive states
- **Notes** — implementation hints

---

### 2.1 Top App Bar

**One UI version:** 6+  
**Page:** 2

#### Variants
| ID | Name | Description |
|---|---|---|
| `expanded` | Expanded | Large title + subtitle visible; used at top of scroll |
| `collapsed` | Collapsed/Scrolled | Compact; title moves into bar; used when scrolled down |
| `dark` | Dark | Dark background variant |
| `light` | Light | Light background variant |

#### Anatomy
```
[ ≡ icon ]  [ Title (bold) ]       [ 🔍 icon ] [ ⋮ icon ]
            [ Subtitle (muted) ]
```

#### Specs
| Property | Value |
|---|---|
| Height (collapsed) | 56dp |
| Height (expanded) | 112dp |
| Horizontal padding | 16dp |
| Title typography | `title-medium` (bold 20sp) |
| Subtitle typography | `body-small` (12sp, `on-surface-secondary`) |
| Leading icon | 24dp, hamburger `≡` |
| Trailing icons | 24dp each, spaced 8dp apart |
| Background (dark) | `#0D0D0D`, fades to transparent gradient on scroll |
| Background (light) | `#F2F2F7` |

#### States
- **Default:** Full height, all elements visible
- **Scrolled:** Title-only row; subtitle hidden; height collapses to 56dp

---

### 2.2 Floating Navigation

**One UI version:** 8+ (new in 8.5)  
**Page:** 2

#### Variants
| ID | Description |
|---|---|
| `labeled-light` | Pill container, white bg, icons + labels, active item highlighted |
| `labeled-dark` | Same but dark bg |
| `icon-only-light` | Compact, icons only, no labels |
| `icon-only-dark` | Compact dark |

#### Anatomy
```
[ ●  Images ] [ Album ] [ Stories ] [ Search ] [ Menu ]
   (active)
```

#### Specs
| Property | Value |
|---|---|
| Container shape | Pill (`radius-pill`), full-width |
| Container height | 56dp (labeled), 44dp (icon-only) |
| Background (light) | `#FFFFFF` with slight shadow |
| Background (dark) | `#2A2A2A` |
| Active item bg | Light gray pill (`#E8E8E8` light / `#3A3A3A` dark) |
| Active item text | Bold, `accent-blue` or black/white |
| Inactive item | Regular, `on-surface-secondary` |
| Icon size | 22dp |
| Label typography | `label` 12sp |
| Padding horizontal | 4dp (between items) |

---

### 2.3 Nav Buttons

**One UI version:** 8+  
**Page:** 2

A horizontal row of tappable icon buttons, used as a secondary toolbar (e.g., in media or file apps).

#### Variants
- Default (icon only, muted)
- With label below icon
- Selected (filled pill background around icon)
- Active (bold icon + label)

#### Specs
| Property | Value |
|---|---|
| Button size | 48dp × 48dp (touch target) |
| Icon size | 24dp |
| Label typography | `label` 12sp |
| Selected bg | `#E8E8E8` (light) / `#3A3A3A` (dark), `radius-pill` |
| Container | No explicit container; items float in a row |

---

### 2.4 Floating Toolbar

**One UI version:** 8+  
**Page:** 2

Contextual action bar that floats above content (e.g., after selecting items).

#### Anatomy
```
[ ✦ Videos ] [ + Add to ] [ 📋 Copy ] [ ↗ Share ] [ 🗑 Delete ] [ … More ]
```

#### Specs
| Property | Value |
|---|---|
| Container shape | Pill |
| Height | 48dp |
| Background (dark) | `#2A2A2A` |
| Background (light) | `#FFFFFF` |
| Icon size | 20dp |
| Label typography | `label` 11sp |
| Item spacing | 8dp |
| Horizontal padding | 12dp |

---

### 2.5 Container (List Container)

**One UI version:** All  
**Page:** 3

The **most fundamental layout component** in One UI. Used to group all content into structured, rounded panels.

#### Anatomy
```
┌─────────────────────────────────────┐
│  [ Icon placeholder ]               │
│  Header Title (bold)                │
│  Subtitle text                      │
│  [ Button ]                         │
│─────────────────────────────────────│
│  ▪  List item with icon      [ ⟩ ]  │
│─────────────────────────────────────│
│  ▪  Toggle item              [🔵●]  │
│─────────────────────────────────────│
│  Body text paragraph                │
└─────────────────────────────────────┘
```

#### Specs
| Property | Value |
|---|---|
| Corner radius | `radius-md` (16dp) |
| Background (dark) | `#1C1C1C` |
| Background (light) | `#FFFFFF` |
| Horizontal padding | 16dp |
| List item height | 56dp (single line), 72dp (with supporting text) |
| Separator | 1dp, `separator` token |
| Header icon size | 64dp squircle placeholder |
| Header title | `title-medium` |
| Header subtitle | `body-medium`, `on-surface-secondary` |
| Inline button | Small pill button (see §2.17) |
| List item icon | 24dp, `accent-blue` tint |

#### Item sub-elements
| Sub-element | Description |
|---|---|
| Leading icon | 24dp, left-aligned, optional |
| Primary text | `body-medium`, bold or regular |
| Supporting text | `body-small`, `on-surface-secondary` |
| Trailing: toggle | Switch component (§2.12) |
| Trailing: chevron | `>` icon, muted |
| Trailing: radio | Radio component |
| Separator | Full-width 1dp divider between items |

#### Layout direction
Containers expand **top-to-bottom**. Sub-elements stack vertically with auto-layout.

---

### 2.6 Navigation Rail

**One UI version:** 8.5 (new)  
**Page:** 4

A vertical sidebar navigation component used on larger phone screens or split views.

#### Variants
- Full: icon + label, expandable
- Condensed: icon only (narrow width)

#### Anatomy
```
[ ≡ ]               [ ⚙ notification dot ]
─────────────────────────────────────────
[ 🏠  Home        ]  ← active (filled row)
[ ↓  Downloads   ]
· · · · · · · · · · · · (dotted separator)
[ ↓  Downloads   ]
```

#### Specs
| Property | Value |
|---|---|
| Full width | 280dp |
| Condensed width | 72dp |
| Item height | 56dp |
| Corner radius (item) | `radius-xl` (28dp) |
| Active bg (dark) | `#2A2A2A` |
| Active bg (light) | `#E8E8E8` |
| Icon size | 24dp |
| Label typography | `body-medium` |
| Header icon size | 24dp (`≡` and `⚙`) |
| Notification dot | 8dp orange circle, top-right of header icon |
| Group separator | Dotted line (`separator-dotted`) |

---

### 2.7 Dialog (Classic)

**One UI version:** ≤7  
**Page:** 5

#### Anatomy
```
┌─────────────────────────────┐
│  This is a title            │
│                             │
│  Body content here.         │
│                             │
│  Cancel    │    Apply       │
└─────────────────────────────┘
```

#### Specs
| Property | Value |
|---|---|
| Corner radius | `radius-lg` (24dp) |
| Width | ~80% of screen, max 320dp |
| Background (dark) | `#1C1C1C` |
| Background (light) | `#FFFFFF` |
| Padding (content) | 24dp |
| Title typography | `title-medium` (bold 20sp) |
| Body typography | `body-large` (16sp) |
| Button row height | 56dp |
| Button divider | 1dp vertical, `separator` |
| Button typography | `button` (bold 16sp) |
| Button color (primary) | `on-surface` (black/white) |
| Button layout | Two equal columns, centered text |

---

### 2.8 Dialog Blurred (Glassmorphism)

**One UI version:** 8.0+  
**Page:** 6

Same structure as §2.7 but with frosted glass effect.

#### Additional Specs (delta from §2.7)
| Property | Value |
|---|---|
| Background (dark) | `rgba(28,28,28,0.80)` + `backdrop-filter: blur(20px)` |
| Background (light) | `rgba(240,235,245,0.75)` + `backdrop-filter: blur(20px)` |
| Border | 1dp, `rgba(255,255,255,0.12)` (dark) / `rgba(0,0,0,0.08)` (light) |

---

### 2.9 Internet Menu

**One UI version:** 8.0  
**Page:** 7

Floating context card that appears over a blurred background (e.g., long-press on browser tab).

#### Anatomy
```
┌───────────────────────────────────────────┐
│  [  favicon  ]  Page Title    [↗ Share]  │
│               https://url...              │
│───────────────────────────────────────────│
│  [●] History  [↓] Downloads  [✦] AI  [+] [⚙] │
│───────────────────────────────────────────│
│  [▢][▢][▢][▢]   (4×2 icon grid)          │
│  [▢][▢][▢][▢]                             │
│              ● ○  (pagination dots)       │
└───────────────────────────────────────────┘
```

#### Specs
| Property | Value |
|---|---|
| Corner radius | `radius-lg` (24dp) |
| Background (dark) | `#1C1C1C` |
| Background (light) | `rgba(240,235,245,0.75)` + blur |
| Header padding | 16dp |
| Favicon size | 48dp squircle |
| Title typography | `title-small` (bold 16sp) |
| URL typography | `body-small` (12sp, `on-surface-secondary`) |
| Share button | Circular 40dp, `surface-elevated` bg |
| Action row icon size | 40dp circular buttons |
| Action label typography | `label` 11sp |
| Grid item size | 56dp × 56dp (icon: 28dp) |
| Grid item bg | Circular `surface-elevated` |
| Pagination dot | 6dp, active = filled, inactive = muted |

---

### 2.10 Gallery Menu

**One UI version:** 8.0 + 8.5  
**Page:** 8

#### Variants
**8.0 style:** Header icon row (4 items) + 2×2 rectangular buttons + full-width CTA  
**8.5 style:** Header icon row (4 items) + 2×2 icon grid (smaller, circular icons)

#### Specs (shared)
| Property | Value |
|---|---|
| Corner radius | `radius-lg` (24dp) |
| Background (dark) | `#1C1C1C` |
| Background (light) | `rgba(230,225,240,0.75)` + blur |
| Header icon size | 48dp circular |
| Action button height | 52dp |
| Action button radius | `radius-md` (16dp) |
| CTA button | Full-width, `surface-elevated` bg, icon + label + chevron `>` |
| CTA icon | 28dp, branded red (`#FF3B30`) |

---

### 2.11 Selection Menu

**One UI version:** 8.0+  
**Page:** 9

Contextual floating menu (appears on long-press to choose an action).

#### Anatomy
```
┌──────────────────────┐
│  This is a menu title│  ← bold
│──────────────────────│
│  This is a menu slot │
│  Put whatever...     │
│  Literally whatever  │
└──────────────────────┘
```

#### Specs
| Property | Value |
|---|---|
| Corner radius | `radius-lg` (24dp) |
| Background (dark) | `rgba(30,25,35,0.80)` + `blur(20px)` |
| Background (light) | `rgba(230,225,240,0.78)` + `blur(20px)` |
| Width | 240–280dp |
| Padding | 20dp |
| Title typography | `title-small` bold 16sp |
| Item typography | `body-medium` 14sp |
| Item height | 44dp |
| No separator | Items separated by spacing only |

---

### 2.12 Card (Settings-style Row)

**One UI version:** All  
**Page:** 10

The **most customizable** component. Used for settings, feature toggles, and info rows.

#### Variants
| ID | Description |
|---|---|
| `single` | One row: icon + label + trailing element |
| `single-no-info` | One row, no subtitle |
| `grouped` | Multiple rows stacked, shared container (0 vertical gap, `Sides` dividers) |
| `radio-group` | Radio buttons as trailing element |
| `chevron` | Trailing `>` (navigation) |

#### Anatomy (single card)
```
[ ▪ icon ]  Primary label        [ Toggle / Radio / > ]
            Secondary label
```

#### Specs
| Property | Value |
|---|---|
| Height (single line) | 56dp |
| Height (with subtitle) | 72dp |
| Corner radius | `radius-pill` or `radius-md` (16dp for groups) |
| Background (dark) | `#1C1C1C` |
| Background (light) | `#FFFFFF` |
| Leading icon | 24dp, `accent-blue` tint |
| Primary text | `body-medium` bold 14sp |
| Secondary text | `body-small` 12sp, `on-surface-secondary` |
| Trailing switch | See §2.13 |
| Grouped separator | 1dp `separator` between items, no gap |
| Grouped outer radius | `radius-md` (16dp) only on top-most and bottom-most items |

#### Trailing options
- `switch` (§2.13)
- `radio` (§2.20)
- `chevron` `>` 16dp icon, muted
- `text-only` (no control)

---

### 2.13 Switch

**One UI version:** All  
**Page:** 13

#### Variants
| ID | Description |
|---|---|
| `modern-on` | Blue track, white thumb |
| `modern-off` | Gray track, white thumb |
| `legacy-on` | Slightly smaller, blue track |
| `legacy-off` | Slightly smaller, gray track |

#### Specs (modern)
| Property | Value |
|---|---|
| Track width | 51dp |
| Track height | 31dp |
| Track radius | `radius-pill` |
| Track color (on) | `accent-blue` (#3478F6) |
| Track color (off) | `#767577` (dark) / `#C7C7CB` (light) |
| Thumb size | 27dp circle |
| Thumb color | `#FFFFFF` |
| Thumb position (on) | Right-aligned, 2dp inset |
| Thumb position (off) | Left-aligned, 2dp inset |

#### Specs (legacy — slightly smaller)
| Track width | 47dp |
| Track height | 27dp |
| Thumb size | 23dp |

---

### 2.14 Slider

**One UI version:** All  
**Page:** 16

#### Anatomy
```
[🔈 icon]  [━━━━━━━━━━━━●─────────]
           filled track   unfilled track  thumb
```

#### Specs
| Property | Value |
|---|---|
| Track height | 4dp |
| Track radius | `radius-pill` |
| Track (filled) color | `accent-blue` |
| Track (unfilled) color | `#3A3A3A` (dark) / `#C7C7CB` (light) |
| Thumb size | 24dp circle |
| Thumb bg | `#1C1C1C` (dark) / `#FFFFFF` (light) |
| Thumb border | 2dp `accent-blue` ring |
| Leading icon | 22dp, `accent-blue` tint |

---

### 2.15 Segmented Slider

**One UI version:** All  
**Page:** 17

Like a slider but with discrete snap points indicated by dots on the track.

#### Specs (delta from §2.14)
| Property | Value |
|---|---|
| Track (unfilled) color | `#3A3A3A` (dark) / `#C7C7CB` (light) |
| Track (filled) portion | Same gray (no blue fill — position shown by thumb only) |
| Snap dot | 6dp circle, `rgba(255,255,255,0.30)` (dark) |
| Thumb | Circle outline only (not filled), `accent-blue` stroke 2dp |

---

### 2.16 Slide Navigation (Segmented Tab)

**One UI version:** All  
**Page:** 12

A two-segment horizontal control for switching between two primary views (e.g., Receive / Send).

#### Variants
| ID | Description |
|---|---|
| `neutral-light` | White container, light gray active |
| `neutral-dark` | Dark container, darker active |
| `blue-light` | White container, blue active pill |
| `blue-dark` | Dark container, blue active pill |

#### Anatomy
```
┌────────────────────────────────────┐
│  [↓ Receive]        [📍 Send]     │
│  (active, filled)   (inactive)     │
└────────────────────────────────────┘
```

#### Specs
| Property | Value |
|---|---|
| Container height | 52dp |
| Container radius | `radius-pill` |
| Container bg (dark) | `#2A2A2A` |
| Container bg (light) | `#EBEBEB` |
| Active segment bg (neutral dark) | `#3A3A3A` |
| Active segment bg (neutral light) | `#D1D1D1` |
| Active segment bg (blue) | `accent-blue` |
| Segment radius | `radius-pill` (inset ~4dp) |
| Icon size | 18dp |
| Label typography | `button` bold 14sp |
| Active label color | White (blue variant) / black (neutral light) / white (neutral dark) |

---

### 2.17 Buttons

**One UI version:** All  
**Page:** 23

All buttons use a **full-width pill shape** by default.

#### Variants
| ID | Bg color | Text color | Usage |
|---|---|---|---|
| `dark` | `#1C1C1C` | `#FFFFFF` | Dark mode primary or secondary |
| `white` | `#FFFFFF` | `#000000` | Light mode primary or on dark bg |
| `blue` | `accent-blue` `#3478F6` | `#FFFFFF` | CTA / primary action |
| `gradient` | `gradient-blue-teal` | `#FFFFFF` | Hero CTA / AI action |

#### Specs
| Property | Value |
|---|---|
| Height | 52dp |
| Radius | `radius-pill` |
| Horizontal padding | 24dp |
| Leading icon | 20dp (optional, centered with label) |
| Typography | `button` bold 16sp |
| Min width | Full container width (or 160dp standalone) |

---

### 2.18 Outlined Button

**One UI version:** All  
**Page:** 24

#### Variants
- Full pill with icon + label (e.g., "+ Connected")
- Icon-only circular outlined button

#### Specs
| Property | Value |
|---|---|
| Height (pill) | 44dp |
| Radius | `radius-pill` |
| Border | 2dp `accent-green` (`#1DB954`) |
| Background | Transparent |
| Text color | `accent-green` |
| Typography | `button` bold 14sp |
| Icon-only size | 36dp circle, same border |

---

### 2.19 Toast

**One UI version:** All  
**Page:** 25

Brief feedback message that appears at the bottom of the screen.

#### Anatomy
```
[ ▪ icon ]  Toast text belongs here   [ Button ]
```

#### Specs
| Property | Value |
|---|---|
| Container height | 52dp |
| Container radius | `radius-pill` |
| Background (dark) | `#2A2A2A` |
| Background (light) | `#FFFFFF` |
| Leading icon | 20dp |
| Text typography | `body-medium` 14sp |
| Action button | Pill, 36dp height, filled (`#1C1C1C` dark / `#000000` light) |
| Action typography | `button` bold 13sp |
| Position | Bottom of screen, centered, 16dp from bottom nav |

---

### 2.20 Shape Primitives

**Page:** 26

Reusable visual elements used across many components.

| Element | Description | Size | Color |
|---|---|---|---|
| `squircle` | Superellipse icon container | 56dp | `#2A2A2A` (dark) / `#E0E0E0` (light) |
| `radio-unselected` | Circle outline | 22dp | `on-surface-secondary` border |
| `radio-selected` | Filled blue circle with white dot | 22dp | `accent-blue` |
| `chevron` | `>` arrow | 16dp | `on-surface-secondary` |
| `check-filled` | Checkmark in filled blue circle | 22dp | `accent-blue` bg, white icon |
| `badge-count` | Numbered circle badge | 20dp | `accent-blue` bg, white text |

---

### 2.21 Search Bar

**One UI version:** All  
**Page:** 27

#### Variants
| ID | Description |
|---|---|
| `standard-dark` | Dark pill, white placeholder text |
| `standard-light` | White pill, dark placeholder text |
| `gradient-dark` | Dark pill, blue/teal tinted text + icon |
| `gradient-light` | Light pill, blue/teal gradient tinted text + icon |

#### Specs
| Property | Value |
|---|---|
| Height | 52dp |
| Radius | `radius-pill` |
| Background (dark) | `#2A2A2A` |
| Background (light) | `#FFFFFF` |
| Placeholder typography | `body-medium` 14sp, `on-surface-secondary` |
| Trailing icon | 22dp microphone icon |
| Gradient text color | `linear-gradient(90deg, accent-blue, accent-teal)` applied as text/icon fill |
| Horizontal padding | 20dp |

---

### 2.22 Large Chips

**One UI version:** All  
**Page:** 28

Grid-arranged square tiles used for quick-access categories or modes.

#### Anatomy
```
┌────────────────┐
│ ▪▪             │  ← icon (top-left, 24dp)
│                │
│  Scheduled  1  │  ← label (bottom-left) + badge (bottom-right)
└────────────────┘
```

#### Specs
| Property | Value |
|---|---|
| Tile size | 80dp × 80dp |
| Corner radius | `radius-md` (16dp) |
| Background (dark) | `#1A1A1A` |
| Background (light) | `#EBEBEB` |
| Icon | 24dp, top-left, white / black |
| Label typography | `label` 12sp bold |
| Badge | 18dp circle, `accent-blue`, white number |
| Grid columns | 3 |
| Grid gap | 8dp |

---

### 2.23 Floating Action Button (FAB)

**One UI version:** All  
**Page:** 29

#### Specs
| Property | Value |
|---|---|
| Size | 56dp circle |
| Background | `accent-red` (`#E8534B`) |
| Icon | 24dp `+`, `#FFFFFF` |
| Position | Bottom-right, 16dp margin from bottom nav and right edge |
| Shadow | `elevation: 6dp` |

---

### 2.24 Bottom Container / Bottom Sheet

**One UI version:** All  
**Page:** 30

A full-screen or partial sheet that slides up from the bottom, containing list items.

#### Anatomy
```
┌─────────────────────────────────────┐
│ ──── (drag handle)                  │
│ Title                    [🔍] [⋮] │
│─────────────────────────────────────│
│ [icon] Primary item title           │
│        Subtitle / address           │
│─────────────────────────────────────│
│ [icon] Second item                  │
│        Subtitle                     │
│─────────────────────────────────────│
│ [ Nav ] [ Nav (active) ] [ Nav ]    │
└─────────────────────────────────────┘
```

#### Specs
| Property | Value |
|---|---|
| Top corner radius | `radius-lg` (24dp) |
| Background (dark) | `#0D0D0D` |
| Background (light) | `#F2F2F7` |
| Drag handle | 40dp × 4dp, `rgba(255,255,255,0.20)` (dark) |
| Header typography | `title-medium` bold |
| List item height | 72dp (with subtitle) |
| List icon size | 24dp |
| Bottom nav embedded | See §2.25 |

---

### 2.25 Navigation Bar (Bottom Nav)

**One UI version:** All  
**Page:** 31

Standard Android bottom navigation bar. Supports 1–5 tabs.

#### Specs
| Property | Value |
|---|---|
| Height | 56dp |
| Background (dark) | `#0D0D0D` |
| Background (light) | `#FFFFFF` |
| Top separator | 1dp `separator` |
| Icon size | 24dp |
| Active icon | Full opacity, **bold label** |
| Inactive icon | `on-surface-secondary` (muted) |
| Active item | Icon + bold label, no background fill |
| Label typography | `label` 11–12sp |
| Icon-to-label gap | 2dp |

---

### 2.26 Enlarged Header

**One UI version:** All  
**Page:** 19

A hero section used at the top of a scrollable content screen.

#### Anatomy
```
[   squircle icon (64dp)   ]
Big Bold Title
Subtitle text here.
[ Small Button ]
```

#### Specs
| Property | Value |
|---|---|
| Icon size | 64dp squircle |
| Title typography | `display` bold 32sp |
| Subtitle typography | `body-large` 16sp, `on-surface-secondary` |
| Button | Small pill button 36dp height, outlined or surface-elevated |
| Background | Matches screen `background` token |
| Padding | `space-xl` (32dp) top and sides |

---

### 2.27 Top Slide Nav (Horizontal Tab Scroller)

**One UI version:** All (Samsung Music)  
**Page:** 18

Scrollable horizontal tab bar, no underline indicator — selection shown by **bold text only**.

#### Specs
| Property | Value |
|---|---|
| Height | 40dp |
| Background (dark) | `#0D0D0D` |
| Background (light) | `#F2F2F7` |
| Item padding | 12dp horizontal |
| Active label | `button` bold, `on-surface` |
| Inactive label | `body-medium`, `on-surface-secondary` |
| No scroll indicator | True (scrollable, no bar) |
| Separator | 1dp bottom border, `separator` |

---

### 2.28 Corner Menu

**One UI version:** All  
**Page:** 20

A compact contextual menu anchored to a corner/edge of the screen.

#### Anatomy
```
[ ▪▪  Example Text ]
[ ▪▪  Example Text ]
[ ▪▪  Example Text ]
· · · · · · · · · · ·  (dotted separator)
[ ▪▪  Example Text ]
· · · · · · · · · · ·
[ ▪▪  ▪▪  ▪▪  ▪▪  ▪▪ ]  ← icon row
```

#### Specs
| Property | Value |
|---|---|
| Width | 200–240dp |
| Corner radius | `radius-lg` (24dp) |
| Background (dark) | Deep purple-gray `#1A1520` |
| Background (light) | Muted lavender `#E8E4EF` |
| Item height | 44dp |
| Item icon | 20dp |
| Item typography | `body-medium` 14sp |
| Bottom icon row | 5 icons × 20dp, equal spacing |
| Dotted separator | 1dp dashed, `separator-dotted` |

---

### 2.29 Note / Album Thumbnail

**Page:** 14, 15

Small preview tiles used in gallery-style views.

#### Note Thumbnail
| Property | Value |
|---|---|
| Size | 100dp × 130dp |
| Corner radius | `radius-md` (16dp) |
| Background | White (ruled notebook lines) |
| Label typography | `body-medium` bold |
| Date typography | `body-small`, `on-surface-secondary` |

#### Album Thumbnail
| Property | Value |
|---|---|
| Image size | 120dp × 120dp |
| Corner radius | `radius-squircle` (superellipse) |
| Label typography | `body-medium` |
| Subtitle typography | `body-small`, `on-surface-secondary` |

---

### 2.30 Bottom Bar (Gaming Hub)

**Page:** 21

A floating horizontal dock for app shortcuts at the bottom of the screen.

#### Specs
| Property | Value |
|---|---|
| Container | Pill shape |
| Height | 72dp |
| Padding | 8dp vertical |
| Background (dark) | `#1C1C1C` |
| Background (light) | `#FFFFFF` |
| App icon size | 56dp, squircle |
| Overflow button | 40dp, `••` icon, `surface-elevated` bg |

---

### 2.31 Simple Lower Bar

**Page:** 22 (Calendar, Reminders)

A minimal action bar docked at the bottom of the screen.

#### Anatomy
```
[ ─── Suggested Action ──────────── ]  [ + ]
```

#### Specs
| Property | Value |
|---|---|
| Input pill height | 48dp |
| Input pill radius | `radius-pill` |
| Input bg (dark) | `#2A2A2A` |
| Input bg (light) | `#FFFFFF` |
| Input text | `body-medium`, `on-surface-secondary` (placeholder) |
| Action button | 48dp circle, `surface` bg |
| Action icon | 24dp `+` |

---

## 3. Layout Patterns

### 3.1 Standard Screen Layout
```
[ Top App Bar (56–112dp) ]
─────────────────────────
[ Scrollable content     ]
[   Container            ]
[   Container            ]
[   ...                  ]
─────────────────────────
[ Bottom Navigation Bar (56dp) ]
```

### 3.2 Screen with Bottom Sheet
Same as §3.1 but the last content container is a bottom sheet (`radius-lg` on top corners, anchored to bottom). Bottom nav is embedded inside the sheet.

### 3.3 Full-Screen Dialog (Blurred)
```
[ Blurred & dimmed background ]
[         Dialog (centered)   ]
[  title / body / actions     ]
```
Background: `rgba(0,0,0,0.40)` scrim + blurred screenshot.

### 3.4 Floating Menu over Content
```
[ Content (blurred, 8px)        ]
[  Floating Menu (above center) ]
```

---

## 4. Theming Rules

1. **Always respect system theme.** Use `UiModeManager` (Android) or `@media (prefers-color-scheme)` (web) to switch tokens.
2. **No mixing.** Never use dark surface tokens on a light background or vice versa.
3. **One UI 8+ blur:** Only apply glassmorphism (`backdrop-filter: blur`) on dialogs and contextual menus — never on main content containers.
4. **Accent blue is the only accent.** Unless using the green outlined button or red FAB, stick to `accent-blue`. One UI does not use multi-color accent schemes.
5. **Squircle everywhere icons are square.** Any icon container that is square should use the squircle shape (superellipse), not a simple rounded rect.
6. **Pill or squircle — never rectangle.** Interactive elements (buttons, inputs, toggles) are always fully rounded pills. Containers and cards use `radius-md`–`radius-lg`.

---

## 5. Component Quick-Reference Table

| Component | Page | Section | Variants |
|---|---|---|---|
| Top App Bar | 2 | §2.1 | Expanded/Collapsed, Dark/Light |
| Floating Navigation | 2 | §2.2 | Labeled/Icon-only, Dark/Light |
| Nav Buttons | 2 | §2.3 | Default/Selected/Active |
| Floating Toolbar | 2 | §2.4 | Dark/Light |
| Container | 3 | §2.5 | Header/List/Body, Dark/Light |
| Navigation Rail | 4 | §2.6 | Full/Condensed, Dark/Light |
| Dialog (Classic) | 5 | §2.7 | Dark/Light |
| Dialog (Blurred) | 6 | §2.8 | Dark/Light |
| Internet Menu | 7 | §2.9 | Dark/Light |
| Gallery Menu | 8 | §2.10 | 8.0/8.5, Dark/Light |
| Selection Menu | 9 | §2.11 | Dark/Light |
| Card | 10 | §2.12 | Single/Grouped/Radio/Chevron, Dark/Light |
| Switch | 13 | §2.13 | Modern/Legacy, On/Off |
| Slider | 16 | §2.14 | Dark/Light, positions |
| Segmented Slider | 17 | §2.15 | Dark/Light, positions |
| Slide Navigation | 12 | §2.16 | Neutral/Blue, Dark/Light |
| Buttons | 23 | §2.17 | Dark/White/Blue/Gradient |
| Outlined Button | 24 | §2.18 | Pill/Circle |
| Toast | 25 | §2.19 | Dark/Light |
| Shape Primitives | 26 | §2.20 | Multiple |
| Search Bar | 27 | §2.21 | Standard/Gradient, Dark/Light |
| Large Chips | 28 | §2.22 | Dark/Light |
| FAB | 29 | §2.23 | Single size |
| Bottom Container | 30 | §2.24 | Dark/Light |
| Navigation Bar | 31 | §2.25 | 1–5 tabs, Dark/Light |
| Enlarged Header | 19 | §2.26 | Dark/Light |
| Top Slide Nav | 18 | §2.27 | Dark/Light |
| Corner Menu | 20 | §2.28 | Dark/Light |
| Note Thumbnail | 14 | §2.29 | — |
| Album Thumbnail | 15 | §2.29 | — |
| Bottom Bar (Gaming) | 21 | §2.30 | Dark/Light |
| Simple Lower Bar | 22 | §2.31 | Dark/Light |
