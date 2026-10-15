package com.rtapps.bulbous.ui.screens.manage

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.network.WifiManager
import com.rtapps.bulbous.ui.components.OneUiAlertDialog
import com.rtapps.bulbous.ui.components.OneUiDialog
import com.rtapps.bulbous.ui.components.RenameDialog
import com.rtapps.bulbous.ui.components.SceneNameDialog
import com.rtapps.bulbous.ui.components.SquircleIconBox
import com.rtapps.bulbous.ui.components.bulbIconLabel
import com.rtapps.bulbous.ui.components.bulbIconPainter
import com.rtapps.bulbous.ui.components.homeLabel
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

/** Longest accepted Home name, so a name never overflows the Home rows. */
private const val HOME_NAME_MAX_LENGTH = 24

/**
 * Which Manage dialog is open, if any. One holder instead of a dozen hoisted `MutableState`s;
 * every dialog renders through the app's single host (`OneUiDialog` -> `HostedDialog`), so only
 * one of these can be visible at a time anyway — the fields simply say which.
 */
@Stable
class ManageDialogState {
    /** Homes. */
    var creatingHome by mutableStateOf(false)
    var editingHome by mutableStateOf<WizHome?>(null)
    var deletingHome by mutableStateOf<WizHome?>(null)

    /** Rooms (create opens the same editor as edit, with no members). */
    var creatingRoom by mutableStateOf(false)
    var editingRoom by mutableStateOf<Room?>(null)
    var deletingRoom by mutableStateOf<Room?>(null)

    /** Bulbs. */
    /** The home whose order the reorder dialog edits, frozen while it is open. */
    var reorderingHomeId by mutableStateOf<String?>(null)
    var assigningBulb by mutableStateOf<WizBulb?>(null)
    var movingBulb by mutableStateOf<WizBulb?>(null)

    /** A discovered bulb waiting for its name/icon before it is added. */
    var pendingAddBulb by mutableStateOf<WizBulb?>(null)

    /** Captured Scenes (#13). */
    var renamingScene by mutableStateOf<CapturedScene?>(null)
    var deletingScene by mutableStateOf<CapturedScene?>(null)
}

/**
 * Hosts every Manage dialog. Callers only set fields on [dialogs]; this composable is a pure
 * function of that state (no side effects of its own).
 *
 * `bulbs` are the active home's physical bulbs (never the virtual Room bulbs — their macs collide
 * with real bulb macs, the 2026-05-23 duplicate-key crash), `rooms` its Rooms.
 */
@Composable
fun ManageDialogs(
    viewModel: BulbViewModel,
    dialogs: ManageDialogState,
    bulbs: List<WizBulb>,
    allBulbs: List<WizBulb>,
    rooms: List<Room>,
    homes: List<WizHome>,
    reorderItems: List<WizBulb>,
    isGlassmorphismEnabled: Boolean
) {
    val renamingBulbMac by viewModel.renamingBulbMac.collectAsState()
    renamingBulbMac?.let { mac ->
        // Resolved against every home's bulbs: a rename started on the Control screen must still
        // show when the active home changes under it.
        allBulbs.find { it.mac == mac }?.let { bulb ->
            RenameDialog(
                initialName = bulb.displayName,
                initialIconType = bulb.iconType,
                isGlassmorphismEnabled = isGlassmorphismEnabled,
                onConfirm = { newName, newIcon -> viewModel.setBulbDetails(newName, newIcon) },
                onDismiss = { viewModel.cancelRename() }
            )
        }
    }

    dialogs.pendingAddBulb?.let { bulb ->
        AddBulbDialog(
            initialName = bulb.alias.ifBlank { stringResource(Res.string.default_bulb_name) },
            initialIconType = bulb.iconType,
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onFlash = { viewModel.flashBulb(bulb.ip) },
            onConfirm = { newName, newIcon ->
                viewModel.addBulbToMain(bulb.copy(alias = newName, iconType = newIcon))
                dialogs.pendingAddBulb = null
            },
            onDismiss = { dialogs.pendingAddBulb = null }
        )
    }

    if (dialogs.creatingHome) {
        HomeDialog(
            title = stringResource(Res.string.create_home),
            initialName = "",
            initialBssid = "",
            initialSsid = "",
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = { name, bssid, ssid ->
                viewModel.createHome(name, bssid, ssid)
                dialogs.creatingHome = false
            },
            onDismiss = { dialogs.creatingHome = false }
        )
    }

    dialogs.editingHome?.let { home ->
        HomeDialog(
            title = stringResource(Res.string.rename_home),
            initialName = homeLabel(home),
            initialBssid = home.bssid ?: "",
            initialSsid = home.ssid ?: "",
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = { name, bssid, ssid ->
                viewModel.renameHome(home.id, name)
                viewModel.updateHomeBssid(home.id, bssid)
                viewModel.updateHomeSsid(home.id, ssid)
                dialogs.editingHome = null
            },
            onDismiss = { dialogs.editingHome = null }
        )
    }

    dialogs.deletingHome?.let { home ->
        val bulbCount = allBulbs.count { it.homeId == home.id }
        val moveHint = if (bulbCount > 0) {
            stringResource(Res.string.move_bulbs_hint, bulbCount, stringResource(Res.string.my_home))
        } else {
            ""
        }
        OneUiAlertDialog(
            onDismissRequest = { dialogs.deletingHome = null },
            title = stringResource(Res.string.delete_home),
            message = stringResource(Res.string.delete_home_confirm, home.name, moveHint),
            confirmText = stringResource(Res.string.delete),
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = {
                viewModel.deleteHome(home.id)
                dialogs.deletingHome = null
            },
            dismissText = stringResource(Res.string.cancel)
        )
    }

    if (dialogs.creatingRoom) {
        RoomDialog(
            title = stringResource(Res.string.new_room),
            initialName = "",
            initialIconType = BulbIconType.CEILING,
            initialMemberMacs = emptyList(),
            bulbs = bulbs,
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = { name, macs, icon ->
                viewModel.createRoom(name, macs, icon)
                dialogs.creatingRoom = false
            },
            onDismiss = { dialogs.creatingRoom = false }
        )
    }

    dialogs.editingRoom?.let { room ->
        RoomDialog(
            title = stringResource(Res.string.rename_room),
            initialName = room.name,
            initialIconType = room.iconType,
            initialMemberMacs = room.bulbMacs,
            bulbs = bulbs,
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = { name, macs, icon ->
                // One atomic write: name, icon and membership together (three separate writes
                // could revert the name, which the Room's virtual bulb re-derives).
                viewModel.updateRoom(room.id, name, icon, macs)
                dialogs.editingRoom = null
            },
            onDismiss = { dialogs.editingRoom = null }
        )
    }

    dialogs.deletingRoom?.let { room ->
        OneUiAlertDialog(
            onDismissRequest = { dialogs.deletingRoom = null },
            title = stringResource(Res.string.delete_room),
            message = stringResource(Res.string.delete_room_confirm, room.name),
            confirmText = stringResource(Res.string.delete),
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = {
                viewModel.deleteRoom(room.id)
                dialogs.deletingRoom = null
            },
            dismissText = stringResource(Res.string.cancel)
        )
    }

    dialogs.assigningBulb?.let { bulb ->
        AssignRoomDialog(
            bulb = bulb,
            rooms = rooms,
            currentRoomId = rooms.firstOrNull { bulb.mac in it.bulbMacs }?.id,
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onPick = { roomId ->
                viewModel.setBulbRoom(bulb.mac, roomId)
                dialogs.assigningBulb = null
            },
            onDismiss = { dialogs.assigningBulb = null }
        )
    }

    dialogs.movingBulb?.let { bulb ->
        val otherHomes = homes.filter { it.id != bulb.homeId }
        OneUiDialog(
            onDismissRequest = { dialogs.movingBulb = null },
            title = stringResource(Res.string.move_bulb_title, bulb.displayName),
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
                    Text(stringResource(Res.string.select_home_hint), style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(Spacing.XS))
                    otherHomes.forEach { home ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptic.clickFeedback()
                                    viewModel.moveBulbToHome(bulb.mac, home.id)
                                    dialogs.movingBulb = null
                                },
                            shape = BulbousShapes.compact,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Row(
                                modifier = Modifier.padding(Spacing.MD),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Home, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(Spacing.SM))
                                Text(homeLabel(home), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                    if (otherHomes.isEmpty()) {
                        Text(
                            stringResource(Res.string.no_other_homes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { dialogs.movingBulb = null },
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    dialogs.reorderingHomeId?.let { homeId ->
        ReorderDialog(
            items = reorderItems,
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = { newOrder ->
                viewModel.updateHomeOrder(homeId, newOrder)
                dialogs.reorderingHomeId = null
            },
            onDismiss = { dialogs.reorderingHomeId = null }
        )
    }

    dialogs.renamingScene?.let { scene ->
        SceneNameDialog(
            title = stringResource(Res.string.rename_scene),
            initialName = scene.name,
            confirmLabel = stringResource(Res.string.save),
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = { name ->
                viewModel.renameScene(scene.id, name)
                dialogs.renamingScene = null
            },
            onDismiss = { dialogs.renamingScene = null }
        )
    }

    dialogs.deletingScene?.let { scene ->
        OneUiAlertDialog(
            onDismissRequest = { dialogs.deletingScene = null },
            title = stringResource(Res.string.delete_scene),
            message = stringResource(Res.string.delete_scene_confirm, scene.name),
            confirmText = stringResource(Res.string.delete),
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = {
                viewModel.deleteScene(scene.id)
                dialogs.deletingScene = null
            },
            dismissText = stringResource(Res.string.cancel)
        )
    }
}

@Composable
private fun HomeDialog(
    title: String,
    initialName: String,
    initialBssid: String,
    initialSsid: String,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (String, String?, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var bssid by remember { mutableStateOf(initialBssid) }
    var ssid by remember { mutableStateOf(initialSsid) }
    val wifiManager = remember { WifiManager() }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = title,
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.SM)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= HOME_NAME_MAX_LENGTH) name = it },
                    label = { Text(stringResource(Res.string.home_name_label)) },
                    singleLine = true,
                    shape = BulbousShapes.compact,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = ssid,
                    onValueChange = { ssid = it },
                    label = { Text(stringResource(Res.string.wifi_ssid_label)) },
                    placeholder = { Text(stringResource(Res.string.wifi_ssid_placeholder)) },
                    singleLine = true,
                    shape = BulbousShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = {
                            haptic.clickFeedback()
                            val current = wifiManager.getCurrentSSID()
                            if (current != null) {
                                ssid = current
                                if (name.isBlank()) name = current.take(HOME_NAME_MAX_LENGTH)
                            }
                        }) {
                            Icon(Icons.Default.Wifi, contentDescription = stringResource(Res.string.use_current_ssid))
                        }
                    }
                )

                OutlinedTextField(
                    value = bssid,
                    onValueChange = { bssid = it },
                    label = { Text(stringResource(Res.string.wifi_bssid_label)) },
                    placeholder = { Text(stringResource(Res.string.wifi_bssid_placeholder)) },
                    singleLine = true,
                    shape = BulbousShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = {
                            haptic.clickFeedback()
                            val current = wifiManager.getCurrentBSSID()
                            if (current != null) bssid = current
                        }) {
                            Icon(Icons.Default.Router, contentDescription = stringResource(Res.string.use_current_bssid))
                        }
                    }
                )

                if (bssid.isNotBlank() || ssid.isNotBlank()) {
                    Text(
                        stringResource(Res.string.wifi_auto_switch_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name.trim(), bssid.trim().ifBlank { null }, ssid.trim().ifBlank { null })
                    }
                },
                modifier = Modifier.fillMaxSize(),
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(Res.string.save), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxSize()) {
                Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

/**
 * Create/edit one Room: its name, its icon, and which bulbs belong to it.
 *
 * The member checkboxes are the assignment UI: saving assigns exactly the checked bulbs, and the
 * domain takes each of them out of whatever Room held it before ("one Room per Bulb") — hence the
 * hint that a bulb can only be in one Room.
 */
@Composable
private fun RoomDialog(
    title: String,
    initialName: String,
    initialIconType: BulbIconType,
    initialMemberMacs: List<String>,
    bulbs: List<WizBulb>,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (String, List<String>, BulbIconType) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    val selectedMacs = remember { mutableStateListOf<String>().apply { addAll(initialMemberMacs) } }
    var selectedIcon by remember { mutableStateOf(initialIconType) }
    // Members this home's bulb list cannot show (moved to another home, or forgotten): listed by
    // mac so the row's member count stays honest and they can still be taken out here.
    val unlistedMembers = remember(bulbs, initialMemberMacs) {
        initialMemberMacs.filter { mac -> bulbs.none { it.mac == mac } }
    }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = title,
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.MD)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.room_name_label)) },
                    singleLine = true,
                    shape = BulbousShapes.compact,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                    Text(
                        stringResource(Res.string.icon_selection_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    IconTypePicker(selected = selectedIcon, onSelect = { selectedIcon = it })
                }

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
                    Text(
                        stringResource(Res.string.select_bulbs),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        stringResource(Res.string.room_single_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp)
                    ) {
                        if (bulbs.isEmpty() && unlistedMembers.isEmpty()) {
                            Text(
                                stringResource(Res.string.no_bulbs_in_home),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(Spacing.XXS),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(bulbs, key = { it.mac }) { bulb ->
                                    RoomMemberRow(
                                        label = bulb.displayName,
                                        isChecked = selectedMacs.contains(bulb.mac),
                                        onToggle = {
                                            if (selectedMacs.contains(bulb.mac)) {
                                                selectedMacs.remove(bulb.mac)
                                            } else {
                                                selectedMacs.add(bulb.mac)
                                            }
                                        }
                                    )
                                }
                                items(unlistedMembers, key = { it }) { mac ->
                                    RoomMemberRow(
                                        label = mac,
                                        isChecked = selectedMacs.contains(mac),
                                        onToggle = {
                                            if (selectedMacs.contains(mac)) {
                                                selectedMacs.remove(mac)
                                            } else {
                                                selectedMacs.add(mac)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptic.clickFeedback()
                    onConfirm(name.trim(), selectedMacs.toList(), selectedIcon)
                },
                modifier = Modifier.fillMaxSize(),
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(Res.string.save), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxSize()) {
                Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

/** One checkable Room member: a bulb of this home, or a member only reachable by its mac. */
@Composable
private fun RoomMemberRow(label: String, isChecked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable {
                haptic.clickFeedback()
                onToggle()
            }
            .padding(vertical = Spacing.XXS, horizontal = Spacing.XS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = isChecked, onCheckedChange = null)
        Spacer(modifier = Modifier.width(Spacing.XS))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Assigns one bulb to a Room, or takes it out of every Room. */
@Composable
private fun AssignRoomDialog(
    bulb: WizBulb,
    rooms: List<Room>,
    currentRoomId: String?,
    isGlassmorphismEnabled: Boolean = true,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    OneUiDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.assign_room_title, bulb.displayName),
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
                Text(
                    stringResource(Res.string.room_single_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(Spacing.XS))

                RoomPickRow(
                    label = stringResource(Res.string.no_room),
                    selected = currentRoomId == null,
                    onClick = { onPick(null) }
                )
                rooms.forEach { room ->
                    RoomPickRow(
                        label = room.name,
                        selected = room.id == currentRoomId,
                        onClick = { onPick(room.id) }
                    )
                }
                if (rooms.isEmpty()) {
                    Text(
                        stringResource(Res.string.no_rooms_found),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxSize()) {
                Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun RoomPickRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable {
                haptic.clickFeedback()
                onClick()
            }
            .padding(vertical = Spacing.XS, horizontal = Spacing.SM),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (selected) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun AddBulbDialog(
    initialName: String,
    initialIconType: BulbIconType = BulbIconType.STANDARD,
    isGlassmorphismEnabled: Boolean = true,
    onFlash: () -> Unit,
    onConfirm: (String, BulbIconType) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedIcon by remember { mutableStateOf(initialIconType) }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.add_bulb),
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.MD)) {
                Button(
                    onClick = {
                        haptic.clickFeedback()
                        onFlash()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = BulbousShapes.pill
                ) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null)
                    Spacer(modifier = Modifier.width(Spacing.XS))
                    Text(stringResource(Res.string.flash_bulb))
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.bulb_name_label)) },
                    singleLine = true,
                    shape = BulbousShapes.compact,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                    Text(
                        stringResource(Res.string.icon_selection_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    IconTypePicker(selected = selectedIcon, onSelect = { selectedIcon = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptic.clickFeedback()
                    onConfirm(name.trim(), selectedIcon)
                },
                modifier = Modifier.fillMaxSize(),
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(Res.string.add), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                haptic.clickFeedback()
                onDismiss()
            }, modifier = Modifier.fillMaxSize()) {
                Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

/** The six fixture icons, two rows of three — the picker Rooms and bulbs share. */
@Composable
private fun IconTypePicker(selected: BulbIconType, onSelect: (BulbIconType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        BulbIconType.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                row.forEach { iconType ->
                    IconTypeOption(
                        iconType = iconType,
                        isSelected = iconType == selected,
                        onClick = onSelect
                    )
                }
            }
        }
    }
}

@Composable
private fun IconTypeOption(
    iconType: BulbIconType,
    isSelected: Boolean,
    onClick: (BulbIconType) -> Unit
) {
    val backgroundColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }
    val iconTint = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
    val iconLabel = bulbIconLabel(iconType)

    SquircleIconBox(
        modifier = Modifier
            .border(2.dp, borderColor, BulbousShapes.squircle)
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = {
                    haptic.lightFeedback()
                    onClick(iconType)
                }
            )
            .semantics { contentDescription = iconLabel },
        size = 56.dp,
        containerColor = backgroundColor
    ) {
        Icon(
            painter = bulbIconPainter(iconType),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun ReorderDialog(
    items: List<WizBulb>,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    // Keyed on `items`: a different home (or a changed list) must never reuse the previous rows.
    val mutableItems = remember(items) { mutableStateListOf<WizBulb>().apply { addAll(items) } }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.reorder_bulbs),
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
            ) {
                if (mutableItems.isEmpty()) {
                    Text(
                        stringResource(Res.string.no_bulbs_in_home),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(Spacing.XS),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(mutableItems, key = { _, item -> item.mac }) { index, item ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = BulbousShapes.compact,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(Spacing.SM).fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = bulbIconPainter(item.iconType),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(Spacing.SM))
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    IconButton(
                                        onClick = {
                                            haptic.clickFeedback()
                                            val current = mutableItems.removeAt(index)
                                            mutableItems.add(index - 1, current)
                                        },
                                        enabled = index > 0
                                    ) {
                                        Icon(
                                            Icons.Default.ArrowUpward,
                                            contentDescription = stringResource(Res.string.move_up),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            haptic.clickFeedback()
                                            val current = mutableItems.removeAt(index)
                                            mutableItems.add(index + 1, current)
                                        },
                                        enabled = index < mutableItems.size - 1
                                    ) {
                                        Icon(
                                            Icons.Default.ArrowDownward,
                                            contentDescription = stringResource(Res.string.move_down),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptic.clickFeedback()
                    onConfirm(mutableItems.map { it.mac })
                },
                modifier = Modifier.fillMaxSize()
            ) {
                Text(stringResource(Res.string.save_order), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                haptic.clickFeedback()
                onDismiss()
            }, modifier = Modifier.fillMaxSize()) {
                Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
