package com.rtapps.bulbous.ui.screens.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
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
import com.rtapps.bulbous.ui.components.HeaderRow
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

/**
 * "All bulbs" header + reorder button + the active home's bulb rows. Every row carries the
 * per-bulb actions: rename, assign Room, hide/unhide, move to another home, forget. Hidden bulbs
 * stay listed here (this is the surface that unhides them) with a Hidden marker.
 *
 * The subtitle keeps the reported vertical one-character-per-line text-wrap bug fixed: each Text
 * is `maxLines = 1` and the Room name carries `weight(1f)`, so it is always measured with a
 * bounded width instead of being squeezed to near-zero by the trailing menu.
 */
@Composable
fun BulbsSection(
    bulbs: List<WizBulb>,
    roomNameFor: (String) -> String?,
    canReorder: Boolean,
    onReorderClick: () -> Unit,
    onRename: (WizBulb) -> Unit,
    onAssignRoom: (WizBulb) -> Unit,
    onToggleHidden: (WizBulb) -> Unit,
    onForget: (WizBulb) -> Unit,
    onMoveHome: (WizBulb) -> Unit,
    onDetails: (WizBulb) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        HeaderRow(
            modifier = Modifier.fillMaxWidth(),
            leading = { SectionLabel(stringResource(Res.string.all_bulbs), Icons.Default.Lightbulb) },
            trailing = {
                TextButton(
                    onClick = {
                        haptic.clickFeedback()
                        onReorderClick()
                    },
                    enabled = canReorder
                ) {
                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(Spacing.XXS))
                    Text(stringResource(Res.string.reorder_bulbs))
                }
            }
        )

        if (bulbs.isEmpty()) {
            Text(
                text = stringResource(Res.string.no_bulbs_in_home),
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
                        ManageBulbRow(
                            bulb = bulb,
                            roomName = roomNameFor(bulb.mac),
                            onRename = { onRename(bulb) },
                            onAssignRoom = { onAssignRoom(bulb) },
                            onToggleHidden = { onToggleHidden(bulb) },
                            onForget = { onForget(bulb) },
                            onMoveHome = { onMoveHome(bulb) },
                            onDetails = { onDetails(bulb) }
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

/**
 * The Manage row for one bulb: its admin surface (rename, Room, hide, move, forget) and the state
 * the Luces row deliberately leaves out (IP, Hidden marker, Room name). The Luces surface renders
 * the shared `ui/components/BulbRow` instead — this is not that component under another name.
 */
@Composable
private fun ManageBulbRow(
    bulb: WizBulb,
    roomName: String?,
    onRename: () -> Unit,
    onAssignRoom: () -> Unit,
    onToggleHidden: () -> Unit,
    onForget: () -> Unit,
    onMoveHome: () -> Unit,
    onDetails: () -> Unit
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
                if (bulb.isHidden) {
                    Text(
                        text = stringResource(Res.string.bulb_hidden),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1
                    )
                    Text(
                        text = " • ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // A bulb belongs to at most one Room; "no Room" is a normal state, not an error.
                Text(
                    text = roomName ?: stringResource(Res.string.no_room),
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
                onAssignRoom = onAssignRoom,
                onToggleHidden = onToggleHidden,
                onMoveHome = onMoveHome,
                onForget = onForget,
                onDetails = onDetails
            )
        }
    )
}

@Composable
private fun BulbRowMenu(
    bulb: WizBulb,
    onRename: () -> Unit,
    onAssignRoom: () -> Unit,
    onToggleHidden: () -> Unit,
    onMoveHome: () -> Unit,
    onForget: () -> Unit,
    onDetails: () -> Unit
) {
    // Keyed on the mac: the list re-sorts as bulbs come online, and an open menu must stay with
    // its own bulb (Forget/Hide act on whichever row it is attached to).
    var menuOpen by remember(bulb.mac) { mutableStateOf(false) }

    Box {
        IconButton(onClick = { haptic.clickFeedback(); menuOpen = true }) {
            Icon(
                Icons.Default.MoreVert,
                contentDescription = stringResource(Res.string.more_options)
            )
        }

        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.bulb_details)) },
                onClick = {
                    menuOpen = false
                    onDetails()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.rename)) },
                onClick = {
                    menuOpen = false
                    onRename()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.assign_room)) },
                onClick = {
                    menuOpen = false
                    onAssignRoom()
                }
            )
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (bulb.isHidden) Res.string.unhide_bulb else Res.string.hide_bulb
                        )
                    )
                },
                onClick = {
                    menuOpen = false
                    onToggleHidden()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.move_to_home)) },
                onClick = {
                    menuOpen = false
                    onMoveHome()
                }
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(Res.string.forget_bulb),
                        color = MaterialTheme.colorScheme.error
                    )
                },
                onClick = {
                    menuOpen = false
                    onForget()
                }
            )
        }
    }
}

/**
 * Add bulbs: manual IP entry and LAN discovery, on the section the add entry points to.
 *
 * The IP field validates as you type ([WizBulb.isValidIp]) so a typo cannot produce a silent
 * no-op: the Add button only enables for a well-formed address and says why when it does not.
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
    val ipIsValid = WizBulb.isValidIp(manualIp.trim())

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.MD),
        verticalArrangement = Arrangement.spacedBy(Spacing.MD),
        contentPadding = PaddingValues(top = Spacing.MD, bottom = Spacing.XXL)
    ) {
        item(key = "manual") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                SectionLabel(stringResource(Res.string.manual_add), Icons.Default.Add)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = BulbousShapes.card,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Column(
                        modifier = Modifier.padding(Spacing.SM),
                        verticalArrangement = Arrangement.spacedBy(Spacing.XS)
                    ) {
                        OutlinedTextField(
                            value = manualIp,
                            onValueChange = onManualIpChange,
                            label = { Text(stringResource(Res.string.ip_address)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            isError = manualIp.isNotBlank() && !ipIsValid,
                            supportingText = {
                                if (manualIp.isNotBlank() && !ipIsValid) {
                                    Text(stringResource(Res.string.invalid_ip))
                                }
                            },
                            shape = BulbousShapes.compact
                        )
                        Button(
                            onClick = {
                                haptic.clickFeedback()
                                onAddManualIp()
                            },
                            enabled = ipIsValid && !isDiscovering,
                            modifier = Modifier.fillMaxWidth(),
                            shape = BulbousShapes.pill
                        ) {
                            if (isDiscovering) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Text(stringResource(Res.string.add_by_ip))
                            }
                        }
                    }
                }
            }
        }

        item(key = "discovered") {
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
                        text = if (isDiscovering) {
                            stringResource(Res.string.searching)
                        } else {
                            stringResource(Res.string.no_bulbs_discovered)
                        },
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
}

@Composable
private fun SetupBulbRow(bulb: WizBulb, onAction: () -> Unit, onFlash: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.MD, vertical = Spacing.XS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bulb.displayName.ifBlank { stringResource(Res.string.default_bulb_name) },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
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

        IconButton(onClick = {
            haptic.clickFeedback()
            onFlash()
        }) {
            Icon(
                Icons.Default.Lightbulb,
                contentDescription = stringResource(Res.string.identify_bulb),
                tint = MaterialTheme.colorScheme.primary
            )
        }

        TextButton(
            onClick = {
                haptic.clickFeedback()
                onAction()
            },
            modifier = Modifier.padding(start = Spacing.XXS),
            shape = BulbousShapes.pill
        ) {
            Text(stringResource(Res.string.add))
        }
    }
}
