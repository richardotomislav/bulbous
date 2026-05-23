# Design Document: Add bulb grouping

This design document outlines the strategy for adding bulb grouping functionality, enabling users to control multiple bulbs as a single entity in the WiZ Bulbous app.

## Proposed Changes

### 1. Data Models

We will introduce a new `BulbGroup` data class to represent a group of WiZ bulbs.

```kotlin
package com.rtapps.bulbous.model

import kotlinx.serialization.Serializable

@Serializable
data class BulbGroup(
    val id: String, // Format: "group_[timestamp]"
    val name: String,
    val bulbMacs: List<String>,
    val homeId: String = "default",
    val iconType: BulbIconType = BulbIconType.CEILING
)
```

We will also update `AppSettings` to include a persistent list of groups:

```kotlin
val groups: List<BulbGroup> = emptyList()
```

### 2. State & Control Virtualization (BulbRepository)

Groups will be virtualized as pseudo-bulbs in `BulbRepository.bulbs`. This allows all existing UI cards and sliders to control groups out of the box without changing their underlying structure.

- **MAC**: `group_[timestamp]`
- **Online status**: Online if at least one member bulb is online.
- **State (ON/OFF)**: ON if at least one member bulb is ON.
- **Brightness**: Average of member bulbs' dimming.
- **Color Temperature**: Average of member bulbs' temperature.
- **RGB**: The color of the first RGB-capable bulb in the group.

We will intercept all control commands in `BulbRepository` (e.g., `toggleBulb`, `setBrightness`, `setColor`, etc.). If a command targets a MAC starting with `group_`, it will propagate the operation to all online member bulbs in parallel.

### 3. Group CRUD Operations

We will expose the following management functions in `BulbRepository` and `BulbViewModel`:
- `createGroup(name, bulbMacs, iconType)`
- `deleteGroup(groupId)`

### 4. UI Integrations

#### ManageBulbsScreen
- Add a new **Groups** section with a "New Group" text button.
- List all groups created in the active home, showing their name, member bulb count, and a delete button.
- Create a `GroupDialog` to name the group and check/uncheck bulbs to associate with it.

#### BulbListScreen
- Group virtual bulbs are displayed alongside normal bulbs in the main list.
- Tapping a group card navigates to the standard `BulbControlScreen` to control the entire group.

---
*Created by Antigravity*
