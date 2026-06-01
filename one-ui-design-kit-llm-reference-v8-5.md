# One UI Design Kit – LLM Reference (v8.5)
*Structured for LLM/Coding Agent Implementation*

---

## **📌 Table of Contents**
1. [Overview](#overview)
2. [Design Tokens](#-design-tokens)
3. [Component Library](#-component-library)
4. [Layout Rules](#-layout-rules)
5. [Interaction Patterns](#-interaction-patterns)
6. [Implementation Guidelines](#-implementation-guidelines)

---

## **📖 Overview**

### **Purpose**
This document provides a **machine-readable** reference for Samsung's One UI Design Kit (v8.5), enabling LLMs and coding agents to generate accurate implementations (React, Flutter, SwiftUI, etc.).

### **Scope**
- **Source**: [One UI Design Kit (Community) Figma File](https://www.figma.com/community/file/1456064697318434560)
- **Target Platforms**: Android (primary), Web, iOS (adaptable)
- **Version**: One UI 8.5 (with 7.0/8.0 fallbacks)

### **Key Principles**
- **Direction**: Components follow **left-to-right, top-to-bottom** (like English text).
- **Containers**: Expand based on content, use **Android Compact (360dp)** for prototyping.
- **Customization**: Use **Design dropdown** (variants), **Icon dropdown** (icons), and **Fill → Image** (images).

---

## **🎨 Design Tokens**

### **🎨 Color Tokens**
*Hex values inferred from visual examples + One UI 8.5 standards*

| Token Name | Light Theme | Dark Theme | Usage | Version |
|------------|--------------|-------------|-------|---------|
| Primary | `#6B46C1` | `#BB86FC` | Buttons, accents | 7.0+ |
| Primary Container | `#EADDFF` | `#3700B3` | Button backgrounds, FAB | 7.0+ |
| On Primary | `#FFFFFF` | `#000000` | Text/icons on primary | 7.0+ |
| Secondary | `#03DAC6` | `#03DAC6` | Secondary actions, links | 7.0+ |
| Surface | `#FFFFFF` | `#121212` | Card/container backgrounds | 7.0+ |
| Surface Variant | `#F5F5F5` | `#1E1E1E` | Elevated surfaces, dividers | 8.0+ |
| Background | `#F5F5F5` | `#000000` | App background | 7.0+ |
| On Surface | `#000000` | `#FFFFFF` | Primary text | 7.0+ |
| On Surface Variant | `#6B7280` | `#CAC4D0` | Secondary text, hints | 7.0+ |
| Error | `#FF0000` | `#FF5555` | Errors, destructive actions | 7.0+ |
| On Error | `#FFFFFF` | `#000000` | Text/icons on error | 7.0+ |
| Outline | `#7C7C7C` | `#7C7C7C` | Borders, dividers | 7.0+ |
| Purple Overlay | `#2D1B69` | `#2D1B69` | Gallery menu background (8.0+) | 8.0+ |
| Pink Accent | `#FF6B9D` | `#FF6B9D` | Highlights in Gallery menu | 8.5+ |

**Notes**:
- Dark Theme: Uses `#121212` (surface) and `#000000` (background).
- Blurred Dialogs (8.0+): Use `Surface Variant` with **20% opacity overlay** (`#1E1E1E80`).
- Gallery Menu (8.5): Light theme uses **white cards on purple overlay** (`#2D1B69` + blur).

---

### **🔤 Typography Tokens**
*Font family: **Samsung Sans** (fallback: **Roboto**)*

| Token Name | Font Size (sp) | Font Weight | Line Height | Letter Spacing | Usage | Version |
|------------|----------------|--------------|-------------|-----------------|-------|---------|
| Display Large | 57 | 400 | 64 | -0.25% | App title, large headers | 8.0+ |
| Display Medium | 45 | 400 | 52 | 0% | Section headers | 8.0+ |
| Display Small | 36 | 400 | 44 | 0% | Subsection headers | 7.0+ |
| Headline Large | 32 | 400 | 40 | 0% | Card titles, dialog titles | 7.0+ |
| Headline Medium | 28 | 400 | 36 | 0% | Menu titles | 7.0+ |
| Headline Small | 24 | 400 | 32 | 0% | Enlarged headers | 7.0+ |
| Title Large | 22 | 400 | 28 | 0% | Card subtitles | 7.0+ |
| Title Medium | 18 | 500 | 24 | 0.15% | Button text | 7.0+ |
| Title Small | 14 | 500 | 20 | 0.1% | Chip labels | 8.0+ |
| Body Large | 16 | 400 | 24 | 0.5% | Body text | 7.0+ |
| Body Medium | 14 | 400 | 20 | 0.25% | Menu items, secondary text | 7.0+ |
| Body Small | 12 | 400 | 16 | 0.4% | Captions, hints | 7.0+ |
| Label Large | 14 | 500 | 20 | 0.1% | Button labels | 7.0+ |
| Label Small | 11 | 500 | 16 | 0.5% | Toast text | 7.0+ |

**Notes**:
- Line Height: Typically **1.5x** font size for body text.
- One UI 8.5: Uses **Samsung Sans** (fallback: Roboto).

---

### **📏 Spacing Tokens**
*Based on **4px grid system***

| Token Name | Value (dp) | Usage | Version |
|------------|------------|-------|---------|
| Spacing None | 0 | No spacing | 7.0+ |
| Spacing XXS | 4 | Tight internal padding | 7.0+ |
| Spacing XS | 8 | Icon padding, small gaps | 7.0+ |
| Spacing SM | 12 | Button padding, card margins | 7.0+ |
| Spacing MD | 16 | **Default padding** (Containers) | 7.0+ |
| Spacing LG | 24 | Dialog padding, large margins | 7.0+ |
| Spacing XL | 32 | Section spacing | 7.0+ |
| Spacing XXL | 48 | Page margins | 7.0+ |

**Notes**:
- Containers: Use **Spacing MD** (`16dp`) as default padding.
- Card Grouping: Vertical spacing set to **`0dp`** (PDF).
- Auto-layout: **`Sides` toggle** enabled for all but last element in groups.

---

### **⭕ Corner Radius Tokens**

| Token Name | Value (dp) | Usage | Version |
|------------|------------|-------|---------|
| Radius None | 0 | Sharp edges (legacy dialogs) | 7.0+ |
| Radius XS | 4 | Subtle rounding | 7.0+ |
| Radius SM | 8 | **Default for cards** | 7.0+ |
| Radius MD | 12 | Buttons, containers | 7.0+ |
| Radius LG | 16 | Dialogs, large surfaces | 8.0+ |
| Radius XL | 24 | Floating action buttons (FAB) | 7.0+ |
| Radius Full | 50% | Circular elements (e.g., FAB) | 7.0+ |

**Notes**:
- Containers: Default radius is **`8dp`** (PDF: "adjust the corner radius").
- FAB: Uses **`Radius Full`** (circular).
- One UI 8.0+: Blurred dialogs use **`16dp`** radius.

---

### **📐 Elevation/Shadow Tokens**

| Token Name | Shadow (dp) | Blur (dp) | Color | Usage | Version |
|------------|-------------|-----------|-------|-------|---------|
| Elevation 0 | 0 | 0 | `#000000` | Flat surfaces (cards) | 7.0+ |
| Elevation 1 | 0 | 2 | `#00000029` | Subtle elevation (buttons) | 7.0+ |
| Elevation 2 | 0 | 4 | `#00000029` | Dialogs, menus | 7.0+ |
| Elevation 3 | 0 | 8 | `#00000029` | Floating toolbar (8.5+) | 8.5+ |
| Elevation 4 | 0 | 16 | `#00000029` | Modals, FAB | 7.0+ |
| Blurred Overlay | N/A | 20 | `#1E1E1E80` | Blurred dialogs (8.0+) | 8.0+ |

**Notes**:
- Shadow Color: `#00000029` = Black at **16% opacity** (One UI standard).
- Blurred Dialogs (8.0+): Use **`#1E1E1E` at 50% opacity** (`#1E1E1E80`) + **`20dp blur`**.
- FAB: Uses **Elevation 4** + circular shape.

---

### **🎭 Opacity Tokens**

| Token Name | Value | Usage | Version |
|------------|-------|-------|---------|
| Opaque | 100% | Solid colors | 7.0+ |
| High Emphasis | 87% | Primary text on surfaces | 7.0+ |
| Medium Emphasis | 60% | Secondary text, icons | 7.0+ |
| Low Emphasis | 38% | Disabled states, hints | 7.0+ |
| Blurred Background | 50% | Blurred dialogs (8.0+) | 8.0+ |

---

## **🧩 Component Library**

### **🗂️ Navigation Components**

| Component | Props | Type | Default | Customizable | Version | Notes |
|-----------|-------|------|---------|--------------|---------|-------|
| **Top app bar** | `title`, `leadingIcon`, `actions`, `backgroundColor` | string, Icon, Icon[], color | `"App Title"`, null, [], `Primary` | Yes | 8.5+ | New in 8.5. `actions` = array of `{icon, label, onPress}`. |
| **Floating Navigation** | `items`, `activeIndex`, `backgroundColor`, `elevation` | Item[], number, color, number | [], 0, `Surface`, 3 | Yes | 8.5+ | `Item` = `{icon, label, badge?}`. |
| **Nav buttons** | `icon`, `label`, `size`, `onPress`, `isActive`, `color` | Icon, string, enum, func, bool, color | null, `""`, `md`, null, false, `Primary` | Yes | 8.5+ | `size`: `sm` (40dp), `md` (48dp), `lg` (56dp). |
| **Floating toolbar** | `actions`, `visible`, `anchorPosition` | Action[], bool, enum | [], false, `bottom-right` | Yes | 8.5+ | `Action` = `{icon, label?, onPress}`. |
| **Navigation rails** | `items`, `activeIndex`, `orientation`, `compact` | Item[], number, enum, bool | [], 0, `vertical`, false | Yes | 7.0+ | `orientation`: `vertical` (tablets), `horizontal` (phones). |
| **Slide navigation** | `items`, `activeIndex`, `onChange`, `variant` | Item[], number, func, enum | [], 0, null, `default` | Yes | 7.0+ | `Item` = `{icon, label}`. `variant`: `default`, `segmented`. |
| **Top slide nav** | `options`, `selectedIndex`, `onSelect`, `scrollable` | string[], number, func, bool | [], 0, null, true | Yes | 8.0+ | Used in Samsung Music. |
| **Bottom bar** | `items`, `activeIndex`, `backgroundColor` | Item[], number, color | [], 0, `Surface` | Yes | 8.0+ | `Item` = `{icon, label, badge?}`. |
| **Simple lower bar** | `primaryAction`, `secondaryAction`, `backgroundColor` | Action, Action, color | null, null, `Surface` | Yes | 8.0+ | `Action` = `{icon, label, onPress}`. Example: `+` button. |
| **Corner menu** | `items`, `anchor`, `onDismiss`, `backgroundColor` | MenuItem[], enum, func, color | [], `top-right`, null, `Surface` | Yes | 7.0+ | `MenuItem` = `{icon?, label, onPress, disabled?}`. |
| **Navigation bar (old)** | `items`, `activeIndex`, `backgroundColor` | Item[], number, color | [], 0, `Surface` | No | 7.0- | Deprecated in 8.0+. |

---

### **📦 Container & Layout Components**

| Component | Props | Type | Default | Customizable | Version | Notes |
|-----------|-------|------|---------|--------------|---------|-------|
| **Containers** | `children`, `cornerRadius`, `backgroundColor`, `padding`, `elevation` | ReactNode, number, color, number, number | null, 8, `Surface`, 16, 0 | Yes | 7.0+ | "Backbone of One UI." `cornerRadius`: 0–24. |
| **Test container** | `headerText`, `bodyText`, `button`, `cornerRadius` | string, string, ButtonProps, number | `""`, `""`, null, 8 | Yes | 7.0+ | Example in PDF. `button` = `{label, onPress, icon?}`. |
| **Bottom container** | `title`, `items`, `showDividers`, `backgroundColor` | string, Item[], bool, color | `""`, [], true, `Surface` | Yes | 8.0+ | `Item` = `{icon, label, subtitle?, onPress}`. Example: Device list. |
| **Card** | `leadingIcon`, `title`, `subtitle`, `trailingIcon`, `switchState`, `showInfo`, `onPress` | Icon, string, string, Icon, bool, bool, func | null, `""`, `""`, null, false, true, null | Yes | 7.0+ | **Most customizable component**. `showInfo`: Toggles single-line mode. |

---

### **🎛️ Control Components**

| Component | Props | Type | Default | Customizable | Version | Notes |
|-----------|-------|------|---------|--------------|---------|-------|
| **Switches** | `value`, `onChange`, `size`, `color`, `variant`, `leadingIcon`, `trailingIcon` | bool, func, enum, color, enum, Icon, Icon | false, null, `md`, `Primary`, `default`, null, null | Yes | 7.0+ | `variant`: `default`, `legacy`. Legacy uses icons (e.g., checkmark). |
| **Sliders** | `value`, `onChange`, `min`, `max`, `step`, `color`, `thumbIcon`, `showValue` | number, func, number, number, number, color, Icon, bool | 0, null, 0, 100, 1, `Primary`, null, false | Yes | 7.0+ | `thumbIcon`: Custom icon for thumb. |
| **Buttons** | `label`, `onPress`, `icon`, `size`, `variant`, `disabled`, `color` | string, func, Icon, enum, enum, bool, color | `""`, null, null, `md`, `filled`, false, `Primary` | Yes | 7.0+ | `variant`: `filled`, `outlined`, `text`. `size`: `sm`, `md`, `lg`. |
| **Outlined button** | `label`, `onPress`, `icon`, `borderColor`, `disabled` | string, func, Icon, color, bool | `""`, null, null, `Outline`, false | Yes | 8.0+ | Example: "+ Connected". |
| **Floating action button (FAB)** | `icon`, `onPress`, `size`, `color`, `elevation` | Icon, func, enum, color, number | null, null, `md`, `Primary`, 4 | Yes | 7.0+ | `size`: `sm` (40dp), `md` (56dp), `lg` (72dp). Circular shape. |
| **Search** | `placeholder`, `value`, `onChange`, `onSubmit`, `leadingIcon`, `trailingIcon` | string, string, func, func, Icon, Icon | "Search...", `""`, null, null, `{name: "search"}`, `{name: "mic"}` | Yes | 7.0+ | `trailingIcon`: Clear button or microphone. |
| **Large chips** | `label`, `icon`, `onPress`, `color`, `variant`, `badge` | string, Icon, func, color, enum, string | `""`, null, null, `Primary`, `default`, null | Yes | 8.0+ | `variant`: `default`, `filter`. Example: "Scheduled | 1". |
| **Toast** | `text`, `buttonLabel`, `onButtonPress`, `duration`, `variant` | string, string, func, number, enum | `""`, `""`, null, 3000, `default` | Yes | 7.0+ | `variant`: `default`, `action`. `duration`: ms. |

---

### **📋 Menu Components**

| Component | Props | Type | Default | Customizable | Version | Notes |
|-----------|-------|------|---------|--------------|---------|-------|
| **Internet menu** | `title`, `url`, `items`, `searchEnabled`, `backgroundColor` | string, string, MenuItem[], bool, color | "Menu", `""`, [], false, `#2D1B69` | Yes | 8.0+ | `MenuItem` = `{icon, label, onPress}`. Example: History, Downloads. |
| **Gallery menu** | `items`, `gridColumns`, `variant`, `backgroundColor` | GalleryItem[], number, enum, color | [], 4, `dark`, `#2D1B69` | Yes | 8.0+ | `variant`: `dark` (8.0), `light` (8.5). `GalleryItem` = `{icon, label, onPress}`. |
| **Selection menu** | `title`, `items`, `onSelect`, `backgroundColor` | string, SelectionItem[], func, color | `""`, [], null, `Surface` | Yes | 7.0+ | `SelectionItem` = `{icon?, label, subtitle?, onPress}`. |

---

### **📄 Dialog & Overlay Components**

| Component | Props | Type | Default | Customizable | Version | Notes |
|-----------|-------|------|---------|--------------|---------|-------|
| **Dialog** | `title`, `content`, `actions`, `variant`, `onDismiss`, `backgroundColor` | string, ReactNode, Action[], enum, func, color | `""`, null, [], `default`, null, `Surface` | Yes | 7.0+ | `variant`: `default` (7.0), `blurred` (8.0+). `actions`: `{label, onPress, variant?}`. |
| **Note** | `title`, `date`, `content`, `color` | string, string, string, color | `""`, `""`, `""`, `Surface` | Yes | 7.0+ | Example: "Note | Aug 28". |
| **Album** | `title`, `year`, `coverImage`, `onPress` | string, number, string, func | `""`, 0, null, null | Yes | 7.0+ | `coverImage`: URL or local path. |

---

### **🎨 Media & Special Components**

| Component | Props | Type | Default | Customizable | Version | Notes |
|-----------|-------|------|---------|--------------|---------|-------|
| **Media Player** | `albumArt`, `title`, `artist`, `controls`, `progress`, `onPlayPause` | string, string, string, Control[], number, func | null, `""`, `""`, [], 0, null | Yes | 7.0+ | `albumArt`: Change via **Fill → Image** (PDF). `controls`: `{icon, onPress}`. |
| **Shape** | `color`, `size`, `border`, `shape` | color, number, BorderProps, enum | `Primary`, 40, null, `circle` | Yes | 7.0+ | `shape`: `circle`, `rectangle`, `rounded`. |
| **Enlarged headers** | `text`, `button`, `color`, `fontSize` | string, ButtonProps, color, number | `""`, null, `OnSurface`, 24 | Yes | 7.0+ | Example: "This is text inside a header." + "Button". |

---

## **📐 Layout Rules**

### **🌍 Global Layout Principles**

| Rule | Description | Code Mapping | Version |
|------|-------------|--------------|---------|
| **Direction** | Components follow **left-to-right, top-to-bottom** (like English text). | `flexDirection: "row"` or `"column"` | 7.0+ |
| **Container Flow** | Containers expand **top-to-bottom** and wrap children in slots. | `flexDirection: "column"`, `alignItems: "stretch"` | 7.0+ |
| **Prototyping Size** | Use **Android Compact** (360dp width) for prototypes. | `width: 360px` (or `minWidth: 360px`) | 7.0+ |
| **Auto-Layout** | All components use **auto-layout** (Figma) → Flexbox in code. | `display: flex` or `display: grid` | 7.0+ |

---

### **📦 Container & Grouping Rules**

| Component | Layout Type | Direction | Spacing | Alignment | Code Example | Notes |
|-----------|-------------|-----------|---------|------------|--------------|-------|
| **Containers** | Flexbox | Column | `padding: 16dp` | `alignItems: stretch` | `.container { display: flex; flex-direction: column; padding: 16px; }` | "Backbone of One UI." Expands to content. |
| **Card Grouping** | Flexbox | Column | `gap: 0` | `alignItems: stretch` | `.card-group { display: flex; flex-direction: column; gap: 0; }` | Vertical spacing = 0 (PDF). Enable **Sides toggle** for dividers. |
| **Card (Single)** | Flexbox | Row | `gap: 16dp` | `alignItems: center` | `.card { display: flex; gap: 16px; align-items: center; }` | `leadingIcon` + `title` + `trailingIcon/switch`. |
| **Card (Multi-line)** | Flexbox | Column | `gap: 4dp` | `alignItems: flex-start` | `.card { flex-direction: column; gap: 4px; }` | `showInfo: false` disables subtitle. |
| **Test Container** | Flexbox | Column | `gap: 12dp` | `alignItems: stretch` | `.test-container { display: flex; flex-direction: column; gap: 12px; }` | Example: Header + button + body text. |
| **Bottom Container** | Flexbox | Column | `gap: 0` | `alignItems: stretch` | `.bottom-container { display: flex; flex-direction: column; gap: 0; }` | Dividers between items (PDF: "Sides" toggle). |

---

### **🗂️ Navigation Layout Rules**

| Component | Layout Type | Direction | Spacing | Alignment | Code Example | Notes |
|-----------|-------------|-----------|---------|------------|--------------|-------|
| **Top App Bar** | Flexbox | Row | `gap: 8dp` | `justifyContent: space-between` | `.top-app-bar { display: flex; justify-content: space-between; padding: 8px 16px; }` | `leadingIcon` (left) + `title` (center) + `actions` (right). |
| **Floating Navigation** | Flexbox | Row | `gap: 24dp` | `justifyContent: space-around` | `.floating-nav { display: flex; justify-content: space-around; padding: 8px; }` | Bottom of screen. `elevation: 3`. |
| **Navigation Rails** | Flexbox | Column (tablet) / Row (phone) | `gap: 8dp` | `alignItems: center` | `.nav-rails { display: flex; flex-direction: column; gap: 8px; }` | **Compact**: Icons only. **Expanded**: Icons + labels. |
| **Slide Navigation** | Flexbox | Row | `gap: 16dp` | `justifyContent: center` | `.slide-nav { display: flex; gap: 16px; }` | Horizontal tabs (e.g., "☑ Receive" / "⚙ Send"). |
| **Top Slide Nav** | Flexbox (scrollable) | Row | `gap: 8dp` | `alignItems: center` | `.top-slide-nav { display: flex; overflow-x: auto; gap: 8px; padding: 8px; }` | Samsung Music style. |
| **Bottom Bar** | Flexbox | Row | `gap: 24dp` | `justifyContent: space-around` | `.bottom-bar { display: flex; justify-content: space-around; padding: 8px; }` | 5 items max (e.g., Gaming Hub). |
| **Simple Lower Bar** | Flexbox | Row | `gap: 16dp` | `justifyContent: flex-end` | `.simple-lower-bar { display: flex; justify-content: flex-end; padding: 16px; }` | 2 actions: `[Suggested Action, +]`. |
| **Corner Menu** | Flexbox | Column | `gap: 0` | `alignItems: stretch` | `.corner-menu { display: flex; flex-direction: column; gap: 0; }` | Vertical list. Dividers between items. |
| **Navigation Bar (old)** | Flexbox | Row | `gap: 24dp` | `justifyContent: space-around` | `.nav-bar-old { display: flex; justify-content: space-around; }` | Deprecated in 8.0+. |

---

### **📋 Menu Layout Rules**

| Component | Layout Type | Direction | Spacing | Alignment | Code Example | Notes |
|-----------|-------------|-----------|---------|------------|--------------|-------|
| **Internet Menu** | Flexbox | Column | `gap: 16dp` | `alignItems: stretch` | `.internet-menu { display: flex; flex-direction: column; gap: 16px; padding: 16px; }` | Full-screen. Header + search + grid. |
| **Gallery Menu** | CSS Grid | Grid | `gap: 16dp` | `justifyItems: center` | `.gallery-menu { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; }` | 4 columns × 2 rows (8.0+). Circular icons + labels. |
| **Selection Menu** | Flexbox | Column | `gap: 8dp` | `alignItems: stretch` | `.selection-menu { display: flex; flex-direction: column; gap: 8px; }` | `title` + `menu slot` + content. |

---

### **📄 Dialog & Overlay Layout Rules**

| Component | Layout Type | Direction | Spacing | Alignment | Code Example | Notes |
|-----------|-------------|-----------|---------|------------|--------------|-------|
| **Dialog (Legacy)** | Flexbox | Column | `gap: 16dp` | `alignItems: stretch` | `.dialog { display: flex; flex-direction: column; gap: 16px; padding: 24px; }` | Title + content + actions (row). |
| **Dialog (Blurred)** | Flexbox | Column | `gap: 16dp` | `alignItems: stretch` | `.dialog-blurred { backdrop-filter: blur(20px); background: rgba(30, 30, 30, 0.5); }` | 8.0+. Full-width on mobile. |
| **Dialog Actions** | Flexbox | Row | `gap: 8dp` | `justifyContent: flex-end` | `.dialog-actions { display: flex; gap: 8px; justify-content: flex-end; }` | `[Cancel, Apply]` buttons. |
| **Toast** | Flexbox | Row | `gap: 16dp` | `alignItems: center` | `.toast { display: flex; align-items: center; gap: 16px; padding: 12px 16px; }` | Text + button. Bottom of screen. |
| **Note** | Flexbox | Column | `gap: 8dp` | `alignItems: flex-start` | `.note { display: flex; flex-direction: column; gap: 8px; padding: 12px; }` | Title + date + content. |
| **Album** | Flexbox | Column | `gap: 8dp` | `alignItems: center` | `.album { display: flex; flex-direction: column; align-items: center; gap: 8px; }` | Cover image + title + year. |

---

### **🎛️ Control Layout Rules**

| Component | Layout Type | Direction | Spacing | Alignment | Code Example | Notes |
|-----------|-------------|-----------|---------|------------|--------------|-------|
| **Switches** | Flexbox | Row | `gap: 8dp` | `alignItems: center` | `.switch { display: flex; align-items: center; gap: 8px; }` | `leadingIcon` (legacy) + label + `trailingIcon` (legacy). |
| **Sliders** | Flexbox | Row | `gap: 16dp` | `alignItems: center` | `.slider { display: flex; align-items: center; gap: 16px; }` | Thumb + track + value (optional). |
| **Segmented Sliders** | Flexbox | Row | `gap: 0` | `alignItems: center` | `.segmented-slider { display: flex; gap: 0; }` | Thumbs snap to segments. |
| **Buttons** | Flexbox | Row | `gap: 8dp` | `alignItems: center` | `.button { display: flex; align-items: center; gap: 8px; padding: 12px 16px; }` | Icon + label. |
| **Outlined Button** | Flexbox | Row | `gap: 8dp` | `alignItems: center` | `.outlined-button { display: flex; align-items: center; gap: 8px; border: 1px solid var(--outline); }` | Example: "+ Connected". |
| **FAB** | Flexbox | Row | N/A | `alignItems: center`, `justifyContent: center` | `.fab { display: flex; align-items: center; justify-content: center; width: 56px; height: 56px; border-radius: 50%; }` | Circular. `elevation: 4`. |
| **Search** | Flexbox | Row | `gap: 8dp` | `alignItems: center` | `.search { display: flex; align-items: center; gap: 8px; padding: 12px 16px; }` | `leadingIcon` (search) + input + `trailingIcon` (clear/mic). |
| **Large Chips** | Flexbox | Row | `gap: 4dp` | `alignItems: center` | `.chip { display: flex; align-items: center; gap: 4px; padding: 8px 12px; }` | Label + badge (e.g., "Scheduled | 1"). |

---

### **🎨 Media & Special Layout Rules**

| Component | Layout Type | Direction | Spacing | Alignment | Code Example | Notes |
|-----------|-------------|-----------|---------|------------|--------------|-------|
| **Media Player** | Flexbox | Column | `gap: 16dp` | `alignItems: center` | `.media-player { display: flex; flex-direction: column; align-items: center; gap: 16px; }` | Album art + title + artist + controls (row). |
| **Media Player Controls** | Flexbox | Row | `gap: 24dp` | `justifyContent: center` | `.controls { display: flex; justify-content: center; gap: 24px; }` | `[skip_previous, play_pause, skip_next]`. |
| **Shape** | Flexbox | N/A | N/A | `alignItems: center`, `justifyContent: center` | `.shape { display: flex; align-items: center; justify-content: center; }` | Circular/rectangular placeholder. |
| **Enlarged Headers** | Flexbox | Row | `gap: 16dp` | `alignItems: center` | `.enlarged-header { display: flex; align-items: center; gap: 16px; }` | Text + button. |
| **Bottom Container Items** | Flexbox | Column | `gap: 0` | `alignItems: stretch` | `.bottom-item { display: flex; flex-direction: column; gap: 0; padding: 12px 16px; }` | Icon + title + subtitle (device info). |

---

### **📏 Spacing & Alignment Rules**

| Rule | Description | Code Mapping | Example |
|------|-------------|--------------|---------|
| **Default Padding** | Containers use **16dp** padding. | `padding: 16px` | `Containers`, `Dialog` |
| **Tight Grouping** | Card groups use **0dp vertical gap**. | `gap: 0` | `Card` grouping (PDF) |
| **Button Padding** | Buttons use **12dp horizontal, 8dp vertical**. | `padding: 8px 12px` | `Buttons`, `Outlined Button` |
| **Icon + Text Gap** | **8dp** between icons and text. | `gap: 8px` | `Buttons`, `Card`, `Menu Items` |
| **Dividers** | **1dp** border between grouped items. | `border-bottom: 1px solid var(--outline)` | `Card` groups, `Corner Menu` |
| **Elevation** | Use **`box-shadow`** (CSS) or **`elevation`** (RN/Material). | `box-shadow: 0 4px 16px rgba(0,0,0,0.16)` | `FAB` (elevation 4), `Dialog` (elevation 2) |
| **Blurred Background** | **`backdrop-filter: blur(20px)`** + **50% opacity overlay**. | `backdrop-filter: blur(20px); background: rgba(30,30,30,0.5)` | `Dialog` (8.0+) |

---

### **📱 Responsive Rules**

| Component | Mobile (< 600px) | Tablet (≥ 600px) | Code Example |
|-----------|------------------|------------------|--------------|
| **Navigation Rails** | Horizontal, `justifyContent: space-around` | Vertical, `flex-direction: column` | `@media (min-width: 600px) { .nav-rails { flex-direction: column; } }` |
| **Gallery Menu** | 4 columns | 6 columns | `@media (min-width: 600px) { .gallery-menu { grid-template-columns: repeat(6, 1fr); } }` |
| **Dialog** | Full-width (`width: 90%`) | Max-width (`max-width: 400px`) | `.dialog { width: 90%; max-width: 400px; }` |
| **Bottom Bar** | 5 items max | 6 items max | N/A |

---

## **🎯 Interaction Patterns**

### **🖱️ Touch & Click Interactions**

| Component | Interaction | Touch Target (min) | Feedback | Code Mapping | Version |
|-----------|-------------|-------------------|----------|--------------|---------|
| **Buttons** | Tap | 48×48dp | Ripple effect, elevation (2→4dp) | `onPress: () => {}` + `elevation: 2` (default), `elevation: 4` (pressed) | 7.0+ |
| **Floating Action Button (FAB)** | Tap | 56×56dp | Circular ripple, scale (0.9→1.0) + elevation (4→8dp) | `onPress: () => {}` + `transform: scale(0.9)` (pressed) | 7.0+ |
| **Cards** | Tap | Full width | Ripple effect, subtle elevation (0→2dp) | `onPress: () => {}` + `elevation: 0` (default), `elevation: 2` (pressed) | 7.0+ |
| **Switches** | Tap | 48×24dp | Thumb slides, color change (200ms) | `onChange: (value) => {}` + `transition: all 200ms ease` | 7.0+ |
| **Sliders** | Drag thumb | 48×48dp | Thumb follows finger, track fills | `onValueChange: (value) => {}` + `activeThumbStyle: { transform: [{ scale: 1.2 }] }` | 7.0+ |
| **Segmented Sliders** | Tap segment or drag thumb | 48×48dp | Thumb snaps to segments, track updates | `onValueChange: (value) => {}` + `snapTo: segments` | 7.0+ |
| **Chips** | Tap | 40×32dp | Ripple effect, color darken (10%) | `onPress: () => {}` + `opacity: 0.9` (pressed) | 8.0+ |
| **Dialog Actions** | Tap (Cancel/Apply) | 48×36dp | Ripple effect, button color change | `onPress: () => {}` + `backgroundColor: var(--primary-container)` (pressed) | 7.0+ |
| **Toast** | Tap (if actionable) | Full width | Ripple effect (if button present) | `onPress: () => {}` + `opacity: 0.8` (pressed) | 7.0+ |
| **Navigation Items** | Tap | 48×48dp | Ripple effect, icon color change | `onPress: () => {}` + `color: var(--primary)` (active) | 7.0+ |
| **Search** | Tap (input) + Submit | 48×48dp (icon) | Focus ring, keyboard appears | `onFocus: () => {}` + `onSubmit: () => {}` | 7.0+ |
| **Menu Items** | Tap | Full width | Ripple effect, background darken (5%) | `onPress: () => {}` + `backgroundColor: rgba(0,0,0,0.05)` (pressed) | 7.0+ |
| **Corner Menu** | Tap outside to dismiss | N/A | Fade out (150ms) | `onDismiss: () => {}` + `transition: opacity 150ms ease` | 7.0+ |

**Touch Target Rules**:
- **Minimum**: **48×48dp** (Material Design/One UI standard).
- **Icons Only**: Touch target = **48×48dp** (even if icon is smaller).
- **Text Buttons**: Padding to ensure **48dp height**.
- **Exception**: **Chips** can be **40×32dp** (One UI 8.0+).

---

### **🎭 State Changes & Visual Feedback**

| Component | State | Visual Change | Duration | Code Example | Version |
|-----------|-------|----------------|----------|--------------|---------|
| **Buttons** | Default → Pressed | Elevation (2→4dp), ripple | 100ms | `elevation: 2` → `elevation: 4` + `rippleEffect()` | 7.0+ |
| **Buttons** | Default → Disabled | Opacity (100%→38%), color: `#00000026` | Instant | `opacity: 0.38` + `color: var(--on-surface)` | 7.0+ |
| **Switches** | Off → On | Thumb slides right, track color: `#6B46C1` | 200ms | `transform: translateX(24px)` + `backgroundColor: var(--primary)` | 7.0+ |
| **Switches (Legacy)** | Off → On | Checkmark icon appears, color: `#6B46C1` | 200ms | `icon: null` → `icon: "check"` + `color: var(--primary)` | 7.0+ |
| **Sliders** | Idle → Active | Thumb scale (1.0→1.2), track fill | 150ms | `transform: scale(1.2)` + `trackBackground: var(--primary)` | 7.0+ |
| **Cards** | Default → Pressed | Elevation (0→2dp), ripple | 100ms | `elevation: 0` → `elevation: 2` + `rippleEffect()` | 7.0+ |
| **Dialog** | Open → Close | Fade + scale (1.0→0.9), blur fade (8.0+) | 200ms | `transition: all 200ms ease` + `backdrop-filter: blur(0px)` → `blur(20px)` | 7.0+ |
| **Dialog (Blurred)** | Open → Close | Backdrop blur fade (0→20px) | 250ms | `transition: backdrop-filter 250ms ease` | 8.0+ |
| **Toast** | Appear → Disappear | Slide up + fade, auto-dismiss (3s) | 300ms | `transition: transform 300ms ease, opacity 300ms ease` + `setTimeout(dismiss, 3000)` | 7.0+ |
| **Navigation Items** | Inactive → Active | Icon color: `#7C7C7C` → `#6B46C1` | 200ms | `color: var(--on-surface-variant)` → `color: var(--primary)` | 7.0+ |
| **Floating Navigation** | Inactive → Active | Icon color: `#7C7C7C` → `#6B46C1`, ripple | 200ms | `color: var(--on-surface-variant)` → `color: var(--primary)` | 8.5+ |
| **Gallery Menu Items** | Tap → Selected | Background: `rgba(255,255,255,0.1)` → `rgba(255,255,255,0.2)` | 150ms | `backgroundColor: rgba(255,255,255,0.1)` → `rgba(255,255,255,0.2)` | 8.0+ |
| **Selection Menu Items** | Tap → Selected | Checkmark icon appears | 200ms | `icon: null` → `icon: "check"` | 7.0+ |

---

### **👆 Gestures & Advanced Interactions**

| Component | Gesture | Behavior | Feedback | Code Example | Version |
|-----------|---------|----------|----------|--------------|---------|
| **Sliders** | Drag thumb | Value updates in real-time | Thumb follows finger, track fills | `onValueChange: (value) => setValue(value)` + `PanResponder` (React Native) | 7.0+ |
| **Segmented Sliders** | Tap segment | Thumb snaps to segment | Thumb jumps to segment, track updates | `onTap: (segment) => setValue(segment.value)` | 7.0+ |
| **Slide Navigation** | Swipe left/right | Switches between tabs | Smooth scroll, active tab underlines | `onSwipe: (index) => setActiveIndex(index)` + `scrollTo(index)` | 7.0+ |
| **Top Slide Nav** | Swipe left/right | Scrolls horizontally | Smooth scroll, momentum | `horizontal: true` (FlatList/ScrollView) + `snapToAlignment: "center"` | 8.0+ |
| **Gallery Menu** | Long-press item | Opens context menu | Haptic feedback (light) | `onLongPress: () => openContextMenu()` + `Haptic.impact("light")` (RN) | 8.0+ |
| **Media Player** | Swipe up/down | Adjusts volume | Volume overlay appears | `onPanResponderMove: (e) => adjustVolume(e.nativeEvent.pageY)` | 7.0+ |
| **Media Player** | Double-tap | Toggle play/pause | Ripple effect | `onDoubleTap: () => togglePlayPause()` | 7.0+ |
| **Bottom Container** | Pull-to-refresh | Refreshes content | Spinner appears | `onRefresh: () => refreshContent()` + `refreshControl` (iOS/Android) | 8.0+ |
| **Dialog** | Swipe down (modal) | Dismisses dialog | Fade out + slide down | `onSwipeDown: () => onDismiss()` + `transition: transform 200ms ease` | 8.0+ |
| **Toast** | Swipe left/right | Dismisses early | Slide out in direction of swipe | `onSwipe: (direction) => dismiss()` | 7.0+ |
| **Corner Menu** | Swipe left/right | Dismisses menu | Fade out | `onSwipe: () => onDismiss()` | 7.0+ |

---

### **⚡ Animation Patterns**

| Animation | Component | Properties | Duration | Easing | Code Example |
|-----------|-----------|------------|----------|--------|--------------|
| **Ripple Effect** | Buttons, Cards, Chips | `opacity`, `scale` | 300ms | `ease-out` | `animation: ripple 300ms ease-out` (CSS) or `Ripple` (Material UI) |
| **Fade In/Out** | Dialogs, Toasts, Menus | `opacity` | 200ms | `ease-in-out` | `transition: opacity 200ms ease-in-out` |
| **Slide Up** | Dialogs, Toasts | `transform: translateY(100%)` → `0%` | 250ms | `ease-out` | `transition: transform 250ms ease-out` |
| **Slide Down** | Menus, Dialogs | `transform: translateY(-100%)` → `0%` | 250ms | `ease-out` | `transition: transform 250ms ease-out` |
| **Scale** | Buttons, FAB | `transform: scale(0.95)` → `1.0` | 100ms | `ease-out` | `transition: transform 100ms ease-out` |
| **Thumb Slide** | Switches, Sliders | `transform: translateX()` | 200ms | `ease-in-out` | `transition: transform 200ms ease-in-out` |
| **Color Transition** | Buttons, Icons | `color`, `backgroundColor` | 200ms | `linear` | `transition: color 200ms linear, background-color 200ms linear` |
| **Elevation Change** | Cards, Buttons | `box-shadow` (web) / `elevation` (RN) | 150ms | `ease-in-out` | `transition: box-shadow 150ms ease-in-out` (web) |
| **Blur Fade** | Blurred Dialogs | `backdrop-filter: blur()` | 250ms | `ease-in-out` | `transition: backdrop-filter 250ms ease-in-out` |
| **Snap to Segment** | Segmented Sliders | `transform: translateX()` | 150ms | `ease-out` | `transition: transform 150ms ease-out` + `snapTo: segments` |
| **Pull-to-Refresh** | Lists, Containers | `transform: translateY()` | 300ms | `ease-out` | `RefreshControl` (React Native) or `PullToRefresh` (Flutter) |

**Animation Curves (One UI)**:
- **Standard**: `cubic-bezier(0.4, 0, 0.2, 1)` (ease-in-out).
- **Entering**: `cubic-bezier(0, 0, 0.2, 1)` (ease-out).
- **Exiting**: `cubic-bezier(0.4, 0, 1, 1)` (ease-in).

---

### **🎚️ Haptic Feedback**

| Interaction | Haptic Type | Intensity | Code Example | Version |
|-------------|--------------|------------|--------------|---------|
| **Button Press** | Impact | Light | `Haptic.impact("light")` (React Native) or `UIImpactFeedbackStyleLight` (iOS) | 7.0+ |
| **Switch Toggle** | Impact | Light | `Haptic.impact("light")` | 7.0+ |
| **Slider Drag** | Selection | Medium | `Haptic.selection()` (React Native) or `UISelectionFeedbackGenerator` (iOS) | 7.0+ |
| **Long Press** | Impact | Medium | `Haptic.impact("medium")` | 7.0+ |
| **Pull-to-Refresh** | Notification | Success | `Haptic.notification("success")` | 8.0+ |
| **Dialog Open** | Impact | Medium | `Haptic.impact("medium")` | 7.0+ |
| **Toast Dismiss** | Impact | Light | `Haptic.impact("light")` | 7.0+ |

**Platform-Specific Notes**:
- **Android**: Use `VibrationEffect` (API 26+).
- **iOS**: Use `UIImpactFeedbackGenerator`, `UISelectionFeedbackGenerator`.
- **Web**: Limited haptic support (use vibration API for mobile browsers).

---

### **♿ Accessibility Interactions**

| Component | Accessibility Rule | Implementation | Code Example |
|-----------|---------------------|----------------|--------------|
| **All Touchables** | Min 48×48dp touch target | Padding/width/height ≥ 48dp | `style={{ minWidth: 48, minHeight: 48 }}` (React Native) |
| **Buttons** | `accessible: true`, `accessibilityLabel` | Screen reader support | `accessible={true} accessibilityLabel="Close dialog"` (React Native) |
| **Icons** | `accessibilityLabel` for icon-only buttons | Descriptive label | `accessibilityLabel="Settings"` |
| **Switches** | `accessibilityRole="switch"`, `accessibilityState` | Toggle state | `accessibilityRole="switch" accessibilityState={{ checked: value }}` (React Native) |
| **Sliders** | `accessibilityRole="slider"`, `accessibilityValue` | Value updates | `accessibilityRole="slider" accessibilityValue={{ min: 0, max: 100, now: value }}` |
| **Dialogs** | Trap focus inside modal | Focus management | `FocusTrap` (React) or `Modal` (React Native) |
| **Menus** | Keyboard navigation (↑↓ arrows) | Focusable items | `onKeyDown: (e) => { if (e.key === "ArrowDown") nextItem(); }` (Web) |
| **Search** | `accessibilityRole="search"` | Search field label | `accessibilityRole="search" accessibilityLabel="Search"` |
| **Toasts** | Auto-dismiss with screen reader announcement | Announce text | `AccessibilityInfo.announceForAccessibility("Toast message")` (React Native) |
| **Navigation** | `accessibilityRole="tab"` for tabs | Tab list support | `accessibilityRole="tab"` + `accessibilitySelected={isActive}` |

**Screen Reader Labels**:
| Component | Label Format |
|-----------|---------------|
| Buttons | `[Action] [Icon]` (e.g., "Close X") |
| Switches | `[State] [Label]` (e.g., "On, Airplane mode") |
| Sliders | `[Value] of [Max]` (e.g., "50 of 100") |
| Navigation | `[Label]` (e.g., "Home") |
| Dialogs | `[Title]. [Content]` (e.g., "Confirm. Are you sure?") |

---

### **⚡ Performance Optimizations**

| Interaction | Optimization | Implementation |
|-------------|--------------|----------------|
| **Lists (e.g., Gallery Menu)** | Virtualization | `FlatList` (React Native), `ListView` (Flutter) |
| **Animations** | Use native driver | `useNativeDriver: true` (React Native) |
| **Images (Album Art)** | Lazy loading + placeholder | `Image` with `placeholder` + `source` (React Native) |
| **Blur Effects** | Use `backdrop-filter` (iOS) or overlay (Android) | `backdrop-filter: blur(20px)` (iOS), `BlurView` (React Native) |
| **Touch Feedback** | Debounce rapid taps | `debounce` (Lodash) or `throttle` |
| **Dialogs** | Preload content | Render off-screen or cache content |

---

## **💻 Implementation Guidelines**

### **1. TypeScript Interfaces (Recommended)**

```typescript
// === Design Tokens ===
type ColorTokens = {
  primary: string;
  surface: string;
  onSurface: string;
  // ... (all color tokens)
};

type TypographyTokens = {
  headlineSmall: { fontSize: number; fontWeight: number; lineHeight: number };
  bodyMedium: { fontSize: number; fontWeight: number; lineHeight: number };
  // ... (all typography tokens)
};

type SpacingTokens = {
  none: number;
  xs: number;
  sm: number;
  md: number;
  lg: number;
  xl: number;
  xxl: number;
};

// === Component Props ===
type Icon = {
  name: string;
  size?: number;
  color?: string;
};

type Action = {
  icon: Icon;
  label?: string;
  onPress: () => void;
};

type MenuItem = {
  icon?: Icon;
  label: string;
  onPress: () => void;
  disabled?: boolean;
};

// Card Props
interface CardProps {
  leadingIcon?: Icon;
  title: string;
  subtitle?: string;
  trailingIcon?: Icon;
  switchState?: boolean;
  showInfo?: boolean; // Single-line mode
  onPress?: () => void;
}

// Dialog Props
interface DialogProps {
  title: string;
  content?: React.ReactNode;
  actions?: Action[];
  variant?: 'default' | 'blurred';
  onDismiss?: () => void;
  backgroundColor?: string;
}

// Switch Props
interface SwitchProps {
  value: boolean;
  onChange: (value: boolean) => void;
  size?: 'sm' | 'md' | 'lg';
  color?: string;
  variant?: 'default' | 'legacy';
  leadingIcon?: Icon; // For legacy switches
  trailingIcon?: Icon; // For legacy switches
}

// Button Props
interface ButtonProps {
  label?: string;
  onPress: () => void;
  icon?: Icon;
  size?: 'sm' | 'md' | 'lg';
  variant?: 'filled' | 'outlined' | 'text';
  disabled?: boolean;
  color?: string;
}
```

---

### **2. CSS/Style Mappings**

#### **Web (CSS)**
```css
:root {
  /* Color Tokens */
  --primary: #6B46C1;
  --surface: #FFFFFF;
  --on-surface: #000000;
  --surface-variant: #F5F5F5;
  --outline: #7C7C7C;
  
  /* Typography */
  --headline-small-font-size: 24px;
  --headline-small-font-weight: 400;
  --body-medium-font-size: 14px;
  
  /* Spacing */
  --spacing-md: 16px;
  --spacing-lg: 24px;
  
  /* Corner Radii */
  --radius-sm: 8px;
  --radius-md: 12px;
  
  /* Elevation */
  --elevation-2: 0 4px 8px rgba(0, 0, 0, 0.16);
  --elevation-4: 0 8px 16px rgba(0, 0, 0, 0.16);
}

/* Container */
.container {
  display: flex;
  flex-direction: column;
  padding: var(--spacing-md);
  border-radius: var(--radius-sm);
  background-color: var(--surface);
}

/* Card */
.card {
  display: flex;
  align-items: center;
  gap: var(--spacing-md);
  padding: var(--spacing-md);
  border-radius: var(--radius-sm);
  background-color: var(--surface);
}

.card:active {
  elevation: var(--elevation-2);
}

/* Button */
.button {
  display: flex;
  align-items: center;
  gap: var(--spacing-xs);
  padding: var(--spacing-xs) var(--spacing-sm);
  border-radius: var(--radius-md);
  background-color: var(--primary);
  color: var(--on-primary);
  transition: transform 100ms ease-out, box-shadow 100ms ease-out;
}

.button:active {
  transform: scale(0.95);
  box-shadow: var(--elevation-4);
}

/* Dialog (Blurred) */
.dialog-blurred {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  justify-content: center;
  align-items: center;
  backdrop-filter: blur(20px);
  background: rgba(30, 30, 30, 0.5);
}

.dialog-content {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-lg);
  padding: var(--spacing-lg);
  background: var(--surface);
  border-radius: var(--radius-lg);
  max-width: 400px;
  width: 90%;
}
```

#### **React Native**
```javascript
import { StyleSheet } from 'react-native';

const styles = StyleSheet.create({
  // Color Tokens
  primary: '#6B46C1',
  surface: '#FFFFFF',
  onSurface: '#000000',
  
  // Typography
  headlineSmall: {
    fontSize: 24,
    fontWeight: '400',
    lineHeight: 32,
  },
  bodyMedium: {
    fontSize: 14,
    fontWeight: '400',
    lineHeight: 20,
  },
  
  // Spacing
  spacingMd: 16,
  spacingLg: 24,
  
  // Corner Radii
  radiusSm: 8,
  radiusMd: 12,
  
  // Elevation
  elevation2: {
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.16,
    shadowRadius: 8,
    elevation: 4,
  },
  
  // Container
  container: {
    flexDirection: 'column',
    padding: 16,
    borderRadius: 8,
    backgroundColor: '#FFFFFF',
  },
  
  // Card
  card: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 16,
    padding: 16,
    borderRadius: 8,
    backgroundColor: '#FFFFFF',
  },
  
  // Button
  button: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    paddingVertical: 8,
    paddingHorizontal: 12,
    borderRadius: 12,
    backgroundColor: '#6B46C1',
  },
  
  // Dialog (Blurred)
  dialogBlurred: {
    position: 'absolute',
    top: 0,
    left: 0,
    right: 0,
    bottom: 0,
    justifyContent: 'center',
    alignItems: 'center',
    backgroundColor: 'rgba(30, 30, 30, 0.5)',
  },
  
  dialogContent: {
    flexDirection: 'column',
    gap: 24,
    padding: 24,
    backgroundColor: '#FFFFFF',
    borderRadius: 16,
    maxWidth: 400,
    width: '90%',
  },
});
```

#### **Flutter**
```dart
import 'package:flutter/material.dart';

class OneUITheme {
  // Color Tokens
  static const Color primary = Color(0xFF6B46C1);
  static const Color surface = Color(0xFFFFFFFF);
  static const Color onSurface = Color(0xFF000000);
  
  // Typography
  static const TextStyle headlineSmall = TextStyle(
    fontSize: 24,
    fontWeight: FontWeight.w400,
    height: 32 / 24,
  );
  static const TextStyle bodyMedium = TextStyle(
    fontSize: 14,
    fontWeight: FontWeight.w400,
    height: 20 / 14,
  );
  
  // Spacing
  static const double spacingMd = 16;
  static const double spacingLg = 24;
  
  // Corner Radii
  static const double radiusSm = 8;
  static const double radiusMd = 12;
  
  // Elevation
  static const BoxShadow elevation2 = BoxShadow(
    color: Color(0x29000000),
    offset: Offset(0, 4),
    blurRadius: 8,
  );
}

// Usage in Widgets
Container(
  padding: EdgeInsets.all(OneUITheme.spacingMd),
  decoration: BoxDecoration(
    color: OneUITheme.surface,
    borderRadius: BorderRadius.circular(OneUITheme.radiusSm),
  ),
  child: Text('Hello', style: OneUITheme.headlineSmall),
)
```

---

### **3. Version Handling**

```typescript
// Example: Version-specific component rendering
const Dialog = ({ variant = 'default', ...props }: DialogProps) => {
  const isOneUI8Plus = variant === 'blurred';
  
  return (
    <div
      className={`dialog ${isOneUI8Plus ? 'dialog-blurred' : ''}`}
      style={{
        backdropFilter: isOneUI8Plus ? 'blur(20px)' : 'none',
        backgroundColor: isOneUI8Plus ? 'rgba(30, 30, 30, 0.5)' : 'rgba(0, 0, 0, 0.5)',
      }}
    >
      <div className="dialog-content">
        {props.children}
      </div>
    </div>
  );
};
```

---

### **4. Auto-Layout in Code**

**Card Grouping (PDF Example)**:
```css
/* Grouped Cards (vertical spacing = 0) */
.card-group {
  display: flex;
  flex-direction: column;
  gap: 0;
  border: 1px solid var(--outline); /* Optional container border */
}

/* Dividers between cards (Sides toggle) */
.card-group .card:not(:last-child) {
  border-bottom: 1px solid var(--outline);
}
```

**Navigation Rails (Responsive)**:
```css
/* Phone (horizontal) */
.nav-rails {
  display: flex;
  flex-direction: row;
  justify-content: space-around;
  gap: 8px;
}

/* Tablet (vertical) */
@media (min-width: 600px) {
  .nav-rails {
    flex-direction: column;
    width: 80px; /* Compact */
  }
  .nav-rails.expanded {
    width: 200px; /* Expanded */
  }
}
```

---

### **5. Interaction Implementations**

#### **Ripple Effect (React Native)**
```javascript
import { TouchableRipple } from 'react-native-paper';

<TouchableRipple
  onPress={() => console.log('Pressed')}
  rippleColor="rgba(107, 70, 193, 0.3)"
  style={{ borderRadius: 8 }}
>
  <View style={styles.button}>
    <Text>Button</Text>
  </View>
</TouchableRipple>
```

#### **Slider (React Native)**
```javascript
import Slider from '@react-native-community/slider';

<Slider
  value={value}
  onValueChange={(v) => setValue(v)}
  minimumValue={0}
  maximumValue={100}
  step={1}
  minimumTrackTintColor="#6B46C1"
  maximumTrackTintColor="#00000026"
  thumbTintColor="#6B46C1"
  thumbStyle={{ width: 48, height: 48, borderRadius: 24 }}
/>
```

#### **Dialog (Blurred, 8.0+)**
```javascript
import { Modal, View, Text, TouchableOpacity } from 'react-native';
import { BlurView } from '@react-native-community/blur';

<Modal visible={visible} transparent>
  <BlurView
    style={StyleSheet.absoluteFill}
    blurType="dark"
    blurAmount={20}
    blurRadius={20}
  />
  <View style={styles.dialogContent}>
    <Text style={styles.dialogTitle}>{title}</Text>
    <Text>{content}</Text>
    <View style={styles.dialogActions}>
      <Button title="Cancel" onPress={onCancel} />
      <Button title="Apply" onPress={onApply} />
    </View>
  </View>
</Modal>
```

#### **Haptic Feedback (React Native)**
```javascript
import ReactNativeHapticFeedback from 'react-native-haptic-feedback';

// Light impact (e.g., button press)
ReactNativeHapticFeedback.trigger('impactLight');

// Medium impact (e.g., switch toggle)
ReactNativeHapticFeedback.trigger('impactMedium');

// Selection (e.g., slider drag)
ReactNativeHapticFeedback.trigger('selection');
```

---

### **6. Accessibility Implementation**

#### **React Native**
```javascript
<TouchableOpacity
  accessible={true}
  accessibilityLabel="Close dialog"
  accessibilityRole="button"
  accessibilityState={{ disabled: false }}
  onPress={() => {}}
>
  <Icon name="close" />
</TouchableOpacity>

// Switch
<Switch
  value={value}
  onValueChange={setValue}
  accessibilityRole="switch"
  accessibilityState={{ checked: value }}
/>

// Slider
<Slider
  value={value}
  onValueChange={setValue}
  accessibilityRole="slider"
  accessibilityValue={{ min: 0, max: 100, now: value }}
/>
```

#### **Web (HTML/ARIA)**
```html
<button
  aria-label="Close dialog"
  role="button"
  onclick="closeDialog()"
>
  <span class="icon">X</span>
</button>

<!-- Switch -->
<button
  role="switch"
  aria-checked="true"
  onclick="toggleSwitch()"
>
  <span class="switch-thumb"></span>
</button>

<!-- Dialog -->
<div
  role="dialog"
  aria-modal="true"
  aria-labelledby="dialog-title"
>
  <h2 id="dialog-title">Confirm</h2>
  <p>Are you sure?</p>
  <button onclick="closeDialog()">Cancel</button>
  <button onclick="confirmAction()">Apply</button>
</div>
```

---

### **7. Platform-Specific Adaptations**

#### **Android vs. iOS Differences**

| Feature | Android | iOS | Notes |
|---------|---------|-----|-------|
| **Ripple Effect** | Native (`RippleDrawable`) | Custom (CSS/JS) | Use `TouchableRipple` (React Native Paper) for Android. |
| **Blur Effects** | Limited (API 31+) | Full support | Use `BlurView` (React Native) or `backdrop-filter` (iOS). |
| **Navigation** | Bottom navigation bar | Tab bar | One UI uses **Floating Navigation** (8.5+) for Android. |
| **Haptics** | `VibrationEffect` | `UIImpactFeedbackGenerator` | Use platform-specific APIs. |
| **Dialogs** | Modal with backdrop | Modal with blur | One UI 8.0+ uses blurred backdrops. |

#### **Web-Specific Notes**
- Use `backdrop-filter: blur()` for blurred dialogs (iOS Safari only).
- Fallback: Semi-transparent overlay for Android/Firefox.
- Touch feedback: Use CSS `active` pseudo-class or JavaScript.

---

## **📚 One UI-Specific Behaviors**

### **1. Dialogs**
- **Blurred (8.0+)**: Use `backdrop-filter: blur(20px)` (iOS) or `BlurView` (Android).
- **Legacy (7.0)**: No blur, just semi-transparent overlay (`rgba(0,0,0,0.5)`).

### **2. Navigation**
- **Floating Navigation (8.5+)**: Always at bottom, **elevation: 3**.
- **Navigation Rails**: **Compact** (icons only) on phones, **Expanded** (icons + labels) on tablets.

### **3. Menus**
- **Internet Menu**: Full-screen, **swipe down to dismiss**.
- **Corner Menu**: **Tap outside to dismiss**, **swipe left/right**.

### **4. Media Player**
- **Double-tap to play/pause** (standard in Samsung Music).
- **Swipe up/down for volume**, **swipe left/right for seek**.

### **5. Toasts**
- **Auto-dismiss after 3 seconds** (default).
- **Swipe to dismiss early**.

---

## **🔍 Quick Reference Tables**

### **Component → Code Mapping**

| One UI Component | React Native | Flutter | Web (HTML/CSS) |
|-------------------|---------------|---------|----------------|
| **Containers** | `<View style={styles.container}>` | `Container()` | `<div class="container">` |
| **Cards** | `<TouchableOpacity style={styles.card}>` | `Card()` | `<div class="card">` |
| **Buttons** | `<Button title="..." onPress={...}>` | `ElevatedButton()` | `<button class="button">` |
| **Switches** | `<Switch value={...} onValueChange={...}>` | `Switch()` | `<input type="checkbox" class="switch">` |
| **Dialogs** | `<Modal><BlurView>...</BlurView></Modal>` | `AlertDialog()` | `<dialog class="dialog-blurred">` |
| **Navigation Rails** | `<View style={styles.navRails}>` | `NavigationRail()` | `<nav class="nav-rails">` |
| **Sliders** | `<Slider value={...} onValueChange={...}>` | `Slider()` | `<input type="range" class="slider">` |

---

### **Design Token → CSS Variable Mapping**

| One UI Token | CSS Variable | Example Usage |
|---------------|--------------|----------------|
| Primary | `--primary` | `color: var(--primary);` |
| Surface | `--surface` | `background-color: var(--surface);` |
| Headline Small | `--headline-small-font-size` | `font-size: var(--headline-small-font-size);` |
| Spacing MD | `--spacing-md` | `padding: var(--spacing-md);` |
| Radius SM | `--radius-sm` | `border-radius: var(--radius-sm);` |
| Elevation 2 | `--elevation-2` | `box-shadow: var(--elevation-2);` |

---

## **📝 Changelog**

| Version | Date | Changes |
|---------|------|---------|
| 1.0 | 2026-05-28 | Initial extraction from One UI Design Kit PDF. |

---

## **🔗 References**
- [One UI Design Kit (Figma Community)](https://www.figma.com/community/file/1456064697318434560)
- [Samsung One UI Guidelines](https://developer.samsung.com/one-ui)
- [Material Design Guidelines](https://m3.material.io/)

---

*Document generated for LLM/coding agent compatibility. Last updated: 2026-05-28.*