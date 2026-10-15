package com.rtapps.bulbous.ui.screens.manage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.ui.components.OneUiAlertDialog
import com.rtapps.bulbous.ui.components.OneUiDialog
import com.rtapps.bulbous.ui.components.RenameDialog
import com.rtapps.bulbous.ui.components.SceneNameDialog
import com.rtapps.bulbous.ui.components.homeLabel
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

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
