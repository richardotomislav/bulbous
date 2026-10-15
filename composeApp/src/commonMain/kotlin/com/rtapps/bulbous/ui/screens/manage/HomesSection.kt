package com.rtapps.bulbous.ui.screens.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.ui.components.BulbousSwitch
import com.rtapps.bulbous.ui.components.EntityCard
import com.rtapps.bulbous.ui.components.homeLabel
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

/**
 * Small eyebrow label (icon + bold title) used above each Manage-tab list
 * section. Defined once here and reused by [RoomsSection]/[BulbsSection]
 * (same package, no import needed).
 */
@Composable
internal fun SectionLabel(title: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(Spacing.XS))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * Auto-switch toggle + Homes header + Homes list card. Self-contained block
 * meant to be placed inside a single `item { }` of the Manage tab's LazyColumn.
 */
@Composable
fun HomesSection(
    homes: List<WizHome>,
    activeHomeId: String,
    bulbCountFor: (String) -> Int,
    onlineCountFor: (String) -> Int,
    autoSwitchEnabled: Boolean,
    onAutoSwitchChange: (Boolean) -> Unit,
    onSelectHome: (WizHome) -> Unit,
    onEditHome: (WizHome) -> Unit,
    onDeleteHome: (WizHome) -> Unit,
    onCreateHomeClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.MD)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(BulbousShapes.card)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(Spacing.SM),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.auto_switch_title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    stringResource(Res.string.auto_switch_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            BulbousSwitch(
                checked = autoSwitchEnabled,
                onCheckedChange = {
                    haptic.clickFeedback()
                    onAutoSwitchChange(it)
                },
                contentDescription = stringResource(Res.string.auto_switch_title)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel(stringResource(Res.string.homes), Icons.Default.Home)
            TextButton(onClick = {
                haptic.clickFeedback()
                onCreateHomeClick()
            }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(Spacing.XXS))
                Text(stringResource(Res.string.new_home))
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = BulbousShapes.card,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(modifier = Modifier.padding(vertical = Spacing.XS)) {
                homes.forEachIndexed { index, home ->
                    val isActive = home.id == activeHomeId
                    HomeRow(
                        home = home,
                        isActive = isActive,
                        bulbCount = bulbCountFor(home.id),
                        onlineCount = onlineCountFor(home.id),
                        onSelect = { onSelectHome(home) },
                        onEdit = { onEditHome(home) },
                        onDelete = if (home.id != "default") ({ onDeleteHome(home) }) else null
                    )
                    if (index < homes.size - 1) {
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

@Composable
private fun HomeRow(
    home: WizHome,
    isActive: Boolean,
    bulbCount: Int,
    onlineCount: Int,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?
) {
    EntityCard(
        onClick = {
            haptic.clickFeedback()
            onSelect()
        },
        backgroundColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.Transparent,
        icon = {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (isActive) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    )
            )
        },
        title = {
            Text(
                text = homeLabel(home),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        subtitle = {
            Column {
                Text(
                    text = stringResource(Res.string.bulbs_active, onlineCount, bulbCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (home.bssid != null || home.ssid != null) {
                    Text(
                        text = stringResource(Res.string.auto_switch_format, listOfNotNull(home.ssid, home.bssid).joinToString(" / ")),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        trailing = {
            if (isActive) {
                Text(
                    text = stringResource(Res.string.home_active_status),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = Spacing.XS)
                )
            }
            IconButton(
                onClick = {
                    haptic.lightFeedback()
                    onEdit()
                },
            ) {
                Icon(Icons.Default.Edit, contentDescription = stringResource(Res.string.rename), modifier = Modifier.size(18.dp))
            }
            onDelete?.let { delete ->
                IconButton(
                    onClick = {
                        haptic.mediumFeedback()
                        delete()
                    }
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(Res.string.delete),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    )
}
