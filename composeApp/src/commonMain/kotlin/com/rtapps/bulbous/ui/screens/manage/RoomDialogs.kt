package com.rtapps.bulbous.ui.screens.manage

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.ui.components.OneUiDialog
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

/**
 * Create/edit one Room: its name, its icon, and which bulbs belong to it.
 *
 * The member checkboxes are the assignment UI: saving assigns exactly the checked bulbs, and the
 * domain takes each of them out of whatever Room held it before ("one Room per Bulb") — hence the
 * hint that a bulb can only be in one Room.
 */
@Composable
internal fun RoomDialog(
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
internal fun AssignRoomDialog(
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
