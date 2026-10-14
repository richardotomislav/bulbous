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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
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
import androidx.compose.runtime.MutableState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.network.WifiManager
import com.rtapps.bulbous.ui.components.OneUiAlertDialog
import com.rtapps.bulbous.ui.components.OneUiDialog
import com.rtapps.bulbous.ui.components.RenameDialog
import com.rtapps.bulbous.ui.components.SceneNameDialog
import com.rtapps.bulbous.ui.components.SquircleIconBox
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

/**
 * Hosts every Manage-tab dialog (rename/add-bulb/reorder/home/room/move/delete
 * confirmations). All visibility state is hoisted in [ManageBulbsScreen] and
 * passed down as [MutableState] so this composable stays a pure function of
 * that state — no new state, no new side-effecting LaunchedEffect/DisposableEffect.
 *
 * Preserves the 2026-05-23 duplicate-key LazyColumn crash fix: [physicalBulbs]
 * (the caller's `bulbs.physical()` filter, i.e. bulbs with `!isRoom`) is what
 * keeps the reorder dialog's combined rooms+bulbs list free of key collisions;
 * this file only consumes that already-filtered list, it never re-derives it
 * from the raw (unfiltered) bulb list.
 */
@Composable
fun ManageBulbsDialogs(
    viewModel: BulbViewModel,
    bulbs: List<WizBulb>,
    homes: List<WizHome>,
    physicalBulbs: List<WizBulb>,
    rooms: List<Room>,
    activeHomeId: String,
    customOrder: List<String>,
    isGlassmorphismEnabled: Boolean,
    pendingAddBulb: MutableState<WizBulb?>,
    showReorderDialog: MutableState<Boolean>,
    showCreateHomeDialog: MutableState<Boolean>,
    editingHome: MutableState<WizHome?>,
    deletingHome: MutableState<WizHome?>,
    movingBulb: MutableState<WizBulb?>,
    showCreateRoomDialog: MutableState<Boolean>,
    deletingRoomId: MutableState<String?>,
    renamingScene: MutableState<CapturedScene?>,
    deletingScene: MutableState<CapturedScene?>
) {
    val renamingBulbMac by viewModel.renamingBulbMac.collectAsState()
    renamingBulbMac?.let { mac ->
        val bulb = bulbs.find { it.mac == mac }
        if (bulb != null) {
            RenameDialog(
                initialName = bulb.displayName,
                initialIconType = bulb.iconType,
                isGlassmorphismEnabled = isGlassmorphismEnabled,
                onConfirm = { newName, newIcon ->
                    viewModel.setBulbDetails(newName, newIcon)
                },
                onDismiss = {
                    viewModel.cancelRename()
                }
            )
        }
    }

    // Dialog for renaming/customizing when adding a new bulb
    pendingAddBulb.value?.let { bulb ->
        AddBulbDialog(
            initialName = bulb.alias.ifBlank { stringResource(Res.string.default_bulb_name) },
            initialIconType = bulb.iconType,
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = { newName, newIcon ->
                viewModel.addBulbToMain(bulb.copy(alias = newName, iconType = newIcon))
                pendingAddBulb.value = null
            },
            onFlash = {
                viewModel.flashBulb(bulb.ip)
            },
            onDismiss = {
                pendingAddBulb.value = null
            }
        )
    }

    if (showReorderDialog.value) {
        val homeBulbs = physicalBulbs.filter { it.homeId == activeHomeId }
        val homeRooms = rooms.filter { it.homeId == activeHomeId }
        val allReorderItems = remember(homeBulbs, homeRooms, customOrder) {
            val combined = (homeRooms.map { WizBulb(ip = "", mac = it.id, alias = it.name, iconType = it.iconType) } + homeBulbs)
            if (customOrder.isEmpty()) {
                combined.sortedWith(
                    compareByDescending<WizBulb> { it.isRoom }
                        .thenBy { it.displayName }
                )
            } else {
                val orderMap = customOrder.withIndex().associate { it.value to it.index }
                combined.sortedWith(
                    compareBy<WizBulb> { orderMap[it.mac] ?: Int.MAX_VALUE }
                        .thenByDescending { it.isOnline }
                        .thenBy { it.displayName }
                )
            }
        }

        ReorderDialog(
            items = allReorderItems,
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = { newOrder ->
                viewModel.updateHomeOrder(activeHomeId, newOrder)
                showReorderDialog.value = false
            },
            onDismiss = { showReorderDialog.value = false }
        )
    }

    if (showCreateHomeDialog.value) {
        HomeDialog(
            title = stringResource(Res.string.create_home),
            initialName = "",
            initialBssid = "",
            initialSsid = "",
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = { name, bssid, ssid ->
                viewModel.createHome(name, bssid, ssid)
                showCreateHomeDialog.value = false
            },
            onDismiss = { showCreateHomeDialog.value = false }
        )
    }

    editingHome.value?.let { home ->
        HomeDialog(
            title = stringResource(Res.string.rename_home),
            initialName = home.name,
            initialBssid = home.bssid ?: "",
            initialSsid = home.ssid ?: "",
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = { name, bssid, ssid ->
                viewModel.renameHome(home.id, name)
                viewModel.updateHomeBssid(home.id, bssid)
                viewModel.updateHomeSsid(home.id, ssid)
                editingHome.value = null
            },
            onDismiss = { editingHome.value = null }
        )
    }

    deletingHome.value?.let { home ->
        val count = physicalBulbs.count { it.homeId == home.id }
        val moveHint = if (count > 0) stringResource(Res.string.move_bulbs_hint, count, stringResource(Res.string.my_home)) else ""
        OneUiAlertDialog(
            onDismissRequest = { deletingHome.value = null },
            title = stringResource(Res.string.delete_home),
            message = stringResource(Res.string.delete_home_confirm, home.name, moveHint),
            confirmText = stringResource(Res.string.delete),
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = {
                viewModel.deleteHome(home.id)
                deletingHome.value = null
            },
            dismissText = stringResource(Res.string.cancel)
        )
    }

    movingBulb.value?.let { bulb ->
        val otherHomes = homes.filter { it.id != bulb.homeId }
        OneUiDialog(
            onDismissRequest = { movingBulb.value = null },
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
                                    movingBulb.value = null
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
                                Text(home.name, style = MaterialTheme.typography.bodyLarge)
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
                    onClick = { movingBulb.value = null },
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showCreateRoomDialog.value) {
        val homeBulbs = physicalBulbs.filter { it.homeId == activeHomeId }
        RoomDialog(
            bulbs = homeBulbs,
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = { name, macs, icon ->
                viewModel.createRoom(name, macs, icon)
                showCreateRoomDialog.value = false
            },
            onDismiss = { showCreateRoomDialog.value = false }
        )
    }

    deletingRoomId.value?.let { roomId ->
        val room = rooms.find { it.id == roomId }
        if (room != null) {
            OneUiAlertDialog(
                onDismissRequest = { deletingRoomId.value = null },
                title = stringResource(Res.string.delete_room),
                message = stringResource(Res.string.delete_home_confirm, room.name, ""),
                confirmText = stringResource(Res.string.delete),
                isGlassmorphismEnabled = isGlassmorphismEnabled,
                onConfirm = {
                    viewModel.deleteRoom(roomId)
                    deletingRoomId.value = null
                },
                dismissText = stringResource(Res.string.cancel)
            )
        }
    }

    renamingScene.value?.let { scene ->
        SceneNameDialog(
            title = stringResource(Res.string.rename_scene),
            initialName = scene.name,
            confirmLabel = stringResource(Res.string.save),
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = { name ->
                viewModel.renameScene(scene.id, name)
                renamingScene.value = null
            },
            onDismiss = { renamingScene.value = null }
        )
    }

    deletingScene.value?.let { scene ->
        OneUiAlertDialog(
            onDismissRequest = { deletingScene.value = null },
            title = stringResource(Res.string.delete_scene),
            message = stringResource(Res.string.delete_scene_confirm, scene.name),
            confirmText = stringResource(Res.string.delete),
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = {
                viewModel.deleteScene(scene.id)
                deletingScene.value = null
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
                            Icon(Icons.Default.Wifi, contentDescription = null)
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
                            Icon(Icons.Default.Router, contentDescription = null)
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

private const val HOME_NAME_MAX_LENGTH = 24

@Composable
private fun RoomDialog(
    bulbs: List<WizBulb>,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (String, List<String>, BulbIconType) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    val selectedBulbMacs = remember { mutableStateListOf<String>() }
    var selectedIcon by remember { mutableStateOf(BulbIconType.CEILING) }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.new_room),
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

                Text(
                    stringResource(Res.string.select_bulbs),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 160.dp)
                ) {
                    if (bulbs.isEmpty()) {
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
                            items(bulbs) { bulb ->
                                val isChecked = selectedBulbMacs.contains(bulb.mac)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable {
                                            haptic.clickFeedback()
                                            if (isChecked) selectedBulbMacs.remove(bulb.mac)
                                            else selectedBulbMacs.add(bulb.mac)
                                        }
                                        .padding(vertical = Spacing.XXS, horizontal = Spacing.XS),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = {
                                            haptic.clickFeedback()
                                            if (isChecked) selectedBulbMacs.remove(bulb.mac)
                                            else selectedBulbMacs.add(bulb.mac)
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(Spacing.XS))
                                    Text(bulb.displayName, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                Text(
                    stringResource(Res.string.icon_selection_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.XS)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                            RoomIconOption(BulbIconType.STANDARD, selectedIcon == BulbIconType.STANDARD) { selectedIcon = it }
                            RoomIconOption(BulbIconType.CEILING, selectedIcon == BulbIconType.CEILING) { selectedIcon = it }
                            RoomIconOption(BulbIconType.FLOOR, selectedIcon == BulbIconType.FLOOR) { selectedIcon = it }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                            RoomIconOption(BulbIconType.DESK, selectedIcon == BulbIconType.DESK) { selectedIcon = it }
                            RoomIconOption(BulbIconType.WALL, selectedIcon == BulbIconType.WALL) { selectedIcon = it }
                            RoomIconOption(BulbIconType.STRIP, selectedIcon == BulbIconType.STRIP) { selectedIcon = it }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptic.clickFeedback()
                    onConfirm(name.trim(), selectedBulbMacs.toList(), selectedIcon)
                },
                modifier = Modifier.fillMaxSize(),
                enabled = name.isNotBlank() && selectedBulbMacs.isNotEmpty()
            ) {
                Text(stringResource(Res.string.save), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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

@Composable
private fun RoomIconOption(
    iconType: BulbIconType,
    isSelected: Boolean,
    onClick: (BulbIconType) -> Unit
) {
    val backgroundColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                         else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val iconTint = if (isSelected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary
                     else Color.Transparent

    SquircleIconBox(
        modifier = Modifier
            .border(2.dp, borderColor, BulbousShapes.squircle)
            .clickable {
                haptic.lightFeedback()
                onClick(iconType)
            },
        size = 56.dp,
        containerColor = backgroundColor
    ) {
        Icon(
            painter = getRoomIconPainter(iconType),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun getRoomIconPainter(iconType: BulbIconType) = when (iconType) {
    BulbIconType.STANDARD -> painterResource(Res.drawable.ic_bulb_standard)
    BulbIconType.CEILING -> painterResource(Res.drawable.ic_bulb_ceiling)
    BulbIconType.FLOOR -> painterResource(Res.drawable.ic_bulb_floor)
    BulbIconType.DESK -> painterResource(Res.drawable.ic_bulb_desk)
    BulbIconType.WALL -> painterResource(Res.drawable.ic_bulb_wall)
    BulbIconType.STRIP -> painterResource(Res.drawable.ic_bulb_strip)
}

@Composable
private fun AddBulbDialog(
    initialName: String,
    initialIconType: BulbIconType = BulbIconType.STANDARD,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (String, BulbIconType) -> Unit,
    onFlash: () -> Unit,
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

                Text(
                    stringResource(Res.string.icon_selection_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.XS)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                            RoomIconOption(BulbIconType.STANDARD, selectedIcon == BulbIconType.STANDARD) { selectedIcon = it }
                            RoomIconOption(BulbIconType.CEILING, selectedIcon == BulbIconType.CEILING) { selectedIcon = it }
                            RoomIconOption(BulbIconType.FLOOR, selectedIcon == BulbIconType.FLOOR) { selectedIcon = it }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                            RoomIconOption(BulbIconType.DESK, selectedIcon == BulbIconType.DESK) { selectedIcon = it }
                            RoomIconOption(BulbIconType.WALL, selectedIcon == BulbIconType.WALL) { selectedIcon = it }
                            RoomIconOption(BulbIconType.STRIP, selectedIcon == BulbIconType.STRIP) { selectedIcon = it }
                        }
                    }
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

@Composable
private fun ReorderDialog(
    items: List<WizBulb>,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val mutableItems = remember { mutableStateListOf<WizBulb>().apply { addAll(items) } }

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
                        stringResource(Res.string.no_bulbs_found_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(Spacing.XS),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(mutableItems) { index, item ->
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
                                        painter = getRoomIconPainter(item.iconType),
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
                                        maxLines = 1
                                    )

                                    IconButton(
                                        onClick = {
                                            haptic.clickFeedback()
                                            val current = mutableItems.removeAt(index)
                                            mutableItems.add(index - 1, current)
                                        },
                                        enabled = index > 0,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }

                                    IconButton(
                                        onClick = {
                                            haptic.clickFeedback()
                                            val current = mutableItems.removeAt(index)
                                            mutableItems.add(index + 1, current)
                                        },
                                        enabled = index < mutableItems.size - 1,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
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
