package com.rtapps.bulbous.ui.screens.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.ui.components.EntityCard
import com.rtapps.bulbous.ui.components.bulbIconPainter
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

/**
 * Rooms header + list card (or empty state). Self-contained block meant to be placed inside a
 * single `item { }` of the Overview tab's LazyColumn.
 *
 * Rows open the Room editor ([onEditRoom], same dialog as creation) to rename it or change which
 * bulbs belong to it — assigning a bulb there takes it out of whatever Room held it, so a bulb
 * never belongs to two Rooms.
 */
@Composable
fun RoomsSection(
    rooms: List<Room>,
    onCreateRoomClick: () -> Unit,
    onEditRoom: (Room) -> Unit,
    onDeleteRoom: (Room) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel(stringResource(Res.string.rooms), Icons.Default.Folder)
            TextButton(onClick = {
                haptic.clickFeedback()
                onCreateRoomClick()
            }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(Spacing.XXS))
                Text(stringResource(Res.string.new_room))
            }
        }

        if (rooms.isEmpty()) {
            Text(
                text = stringResource(Res.string.no_rooms_found),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Spacing.XS)
            )
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = BulbousShapes.card,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(vertical = Spacing.XS)) {
                    rooms.forEachIndexed { index, room ->
                        RoomRow(
                            room = room,
                            onEdit = { onEditRoom(room) },
                            onDelete = { onDeleteRoom(room) }
                        )
                        if (index < rooms.size - 1) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = Spacing.MD),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomRow(room: Room, onEdit: () -> Unit, onDelete: () -> Unit) {
    EntityCard(
        icon = {
            Icon(
                painter = bulbIconPainter(room.iconType),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        },
        title = {
            Text(
                text = room.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        subtitle = {
            Text(
                text = stringResource(Res.string.room_bulb_count, room.bulbMacs.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailing = {
            IconButton(
                onClick = {
                    haptic.lightFeedback()
                    onEdit()
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = stringResource(Res.string.rename_room),
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = {
                    haptic.mediumFeedback()
                    onDelete()
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(Res.string.delete_room),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    )
}
