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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.ui.components.EntityCard
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

/**
 * "All Bulbs" header + reorder button + list card for the Manage tab. Fixes the
 * vertical one-character-per-line text wrap bug: the IP/home-name subtitle line
 * is now a Row where the home-name Text carries `weight(1f)` + `maxLines = 1` +
 * `TextOverflow.Ellipsis`, so it is always measured with a bounded width instead
 * of being squeezed to near-zero width by the (now single, kebab) trailing menu.
 */
@Composable
fun BulbsSection(
    bulbs: List<WizBulb>,
    homeNameFor: (String?) -> String,
    onReorderClick: () -> Unit,
    onRename: (WizBulb) -> Unit,
    onToggleHidden: (WizBulb) -> Unit,
    onForget: (WizBulb) -> Unit,
    onMoveHome: (WizBulb) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel(stringResource(Res.string.all_bulbs), Icons.Default.Lightbulb)
            TextButton(onClick = {
                haptic.clickFeedback()
                onReorderClick()
            }) {
                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(Spacing.XXS))
                Text(stringResource(Res.string.reorder_bulbs))
            }
        }

        if (bulbs.isEmpty()) {
            Text(
                text = stringResource(Res.string.no_bulbs_found_description),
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
                    bulbs.forEachIndexed { index, bulb ->
                        val homeName = homeNameFor(bulb.homeId)
                        BulbRow(
                            bulb = bulb,
                            homeName = homeName,
                            onRename = { onRename(bulb) },
                            onToggleHidden = { onToggleHidden(bulb) },
                            onForget = { onForget(bulb) },
                            onMoveHome = { onMoveHome(bulb) }
                        )
                        if (index < bulbs.size - 1) {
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
private fun BulbRow(
    bulb: WizBulb,
    homeName: String,
    onRename: () -> Unit,
    onToggleHidden: () -> Unit,
    onForget: () -> Unit,
    onMoveHome: () -> Unit
) {
    EntityCard(
        contentAlpha = if (bulb.isHidden) 0.6f else 1f,
        icon = {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(
                        if (bulb.isOnline) BulbousTheme.colors.statusOnline
                        else BulbousTheme.colors.statusOffline
                    )
            )
        },
        title = {
            Text(
                text = bulb.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        subtitle = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (bulb.isOnline) bulb.ip else stringResource(Res.string.bulb_offline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = " • ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    Icons.Default.Home,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = homeName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        trailing = {
            BulbRowMenu(
                bulb = bulb,
                onRename = onRename,
                onToggleHidden = onToggleHidden,
                onMoveHome = onMoveHome,
                onForget = onForget
            )
        }
    )
}

@Composable
private fun BulbRowMenu(
    bulb: WizBulb,
    onRename: () -> Unit,
    onToggleHidden: () -> Unit,
    onMoveHome: () -> Unit,
    onForget: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = {
                haptic.lightFeedback()
                expanded = true
            },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                Icons.Default.MoreVert,
                contentDescription = stringResource(Res.string.more_options),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = BulbousTheme.colors.glassFill,
            shape = BulbousShapes.compact
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.rename_bulb)) },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                onClick = {
                    expanded = false
                    haptic.lightFeedback()
                    onRename()
                }
            )
            DropdownMenuItem(
                text = { Text(if (bulb.isHidden) stringResource(Res.string.unhide_bulb) else stringResource(Res.string.hide_bulb)) },
                leadingIcon = {
                    Icon(
                        if (bulb.isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = null,
                        tint = if (bulb.isHidden) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                onClick = {
                    expanded = false
                    haptic.lightFeedback()
                    onToggleHidden()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.move_to_home)) },
                leadingIcon = {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                onClick = {
                    expanded = false
                    haptic.lightFeedback()
                    onMoveHome()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.forget_bulb)) },
                leadingIcon = {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                onClick = {
                    expanded = false
                    haptic.mediumFeedback()
                    onForget()
                }
            )
        }
    }
}

/**
 * Manual-IP add card + discovered-bulbs header/scan button + discovered list.
 * Self-contained block meant to be placed inside a single `item { }` of the Add
 * Bulbs tab's LazyColumn.
 */
@Composable
fun AddBulbsSection(
    manualIp: String,
    onManualIpChange: (String) -> Unit,
    onAddManualIp: () -> Unit,
    isDiscovering: Boolean,
    discoveredBulbs: List<WizBulb>,
    onScan: () -> Unit,
    onSetupAction: (WizBulb) -> Unit,
    onFlash: (WizBulb) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.MD)) {
        SectionLabel(stringResource(Res.string.manual_add), Icons.Default.Add)

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = BulbousShapes.card,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Row(
                modifier = Modifier.padding(Spacing.SM),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = manualIp,
                    onValueChange = onManualIpChange,
                    label = { Text(stringResource(Res.string.ip_address)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = BulbousShapes.pill
                )
                Spacer(modifier = Modifier.width(Spacing.SM))
                Button(
                    onClick = {
                        haptic.clickFeedback()
                        onAddManualIp()
                    },
                    enabled = manualIp.isNotBlank() && !isDiscovering,
                    shape = BulbousShapes.pill
                ) {
                    if (isDiscovering && manualIp.isBlank()) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(Res.string.add))
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel(stringResource(Res.string.discovered_bulbs), Icons.Default.Search)
                TextButton(
                    onClick = {
                        haptic.mediumFeedback()
                        onScan()
                    },
                    enabled = !isDiscovering
                ) {
                    if (isDiscovering) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(Spacing.XS))
                    }
                    Text(stringResource(Res.string.scan_for_bulbs))
                }
            }

            if (discoveredBulbs.isEmpty()) {
                Text(
                    text = if (isDiscovering) stringResource(Res.string.searching) else stringResource(Res.string.no_bulbs_discovered),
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
                        discoveredBulbs.forEachIndexed { index, bulb ->
                            SetupBulbRow(
                                bulb = bulb,
                                onAction = { onSetupAction(bulb) },
                                onFlash = { onFlash(bulb) }
                            )
                            if (index < discoveredBulbs.size - 1) {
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
}

@Composable
private fun SetupBulbRow(
    bulb: WizBulb,
    onAction: () -> Unit,
    onFlash: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.MD),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bulb.alias.ifBlank { stringResource(Res.string.default_bulb_name) },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${bulb.ip} • ${bulb.mac}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = {
                haptic.clickFeedback()
                onFlash()
            }
        ) {
            Icon(
                imageVector = Icons.Default.Lightbulb,
                contentDescription = stringResource(Res.string.flash_bulb),
                tint = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.width(Spacing.XS))

        Button(
            onClick = {
                haptic.clickFeedback()
                onAction()
            },
            shape = BulbousShapes.pill
        ) {
            Text(stringResource(Res.string.add))
        }
    }
}
