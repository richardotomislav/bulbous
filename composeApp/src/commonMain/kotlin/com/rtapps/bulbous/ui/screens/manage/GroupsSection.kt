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
import com.rtapps.bulbous.model.BulbGroup
import com.rtapps.bulbous.ui.components.EntityCard
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

/**
 * Groups header + list card (or empty state). Self-contained block meant to be
 * placed inside a single `item { }` of the Manage tab's LazyColumn.
 */
@Composable
fun GroupsSection(
    groups: List<BulbGroup>,
    onCreateGroupClick: () -> Unit,
    onDeleteGroup: (BulbGroup) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel(stringResource(Res.string.groups), Icons.Default.Folder)
            TextButton(onClick = {
                haptic.clickFeedback()
                onCreateGroupClick()
            }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(Spacing.XXS))
                Text(stringResource(Res.string.new_group))
            }
        }

        if (groups.isEmpty()) {
            Text(
                text = stringResource(Res.string.no_groups_found),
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
                    groups.forEachIndexed { index, group ->
                        GroupRow(group = group, onDelete = { onDeleteGroup(group) })
                        if (index < groups.size - 1) {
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
private fun GroupRow(group: BulbGroup, onDelete: () -> Unit) {
    EntityCard(
        icon = {
            Icon(
                Icons.Default.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        },
        title = {
            Text(
                text = group.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        subtitle = {
            Text(
                text = stringResource(Res.string.group_bulb_count, group.bulbMacs.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailing = {
            IconButton(
                onClick = {
                    haptic.mediumFeedback()
                    onDelete()
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(Res.string.delete),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    )
}
