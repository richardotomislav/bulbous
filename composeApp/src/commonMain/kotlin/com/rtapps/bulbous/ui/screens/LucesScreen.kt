package com.rtapps.bulbous.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.model.physical
import com.rtapps.bulbous.model.rooms
import com.rtapps.bulbous.ui.components.BulbGlowDot
import com.rtapps.bulbous.ui.components.BulbousSwitch
import com.rtapps.bulbous.ui.components.LiveBrightnessBar
import com.rtapps.bulbous.ui.components.SquircleIconBox
import com.rtapps.bulbous.ui.components.bulbTint
import com.rtapps.bulbous.ui.components.getModeDescription
import com.rtapps.bulbous.ui.components.homeLabel
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.add_first_bulb
import bulbous.composeapp.generated.resources.bulb_offline
import bulbous.composeapp.generated.resources.bulbs_active
import bulbous.composeapp.generated.resources.control
import bulbous.composeapp.generated.resources.exit_selection
import bulbous.composeapp.generated.resources.homes
import bulbous.composeapp.generated.resources.initializing
import bulbous.composeapp.generated.resources.manage_lights_hint
import bulbous.composeapp.generated.resources.manage_title
import bulbous.composeapp.generated.resources.my_bulbs
import bulbous.composeapp.generated.resources.my_home
import bulbous.composeapp.generated.resources.no_bulbs_found
import bulbous.composeapp.generated.resources.no_bulbs_found_description
import bulbous.composeapp.generated.resources.refresh
import bulbous.composeapp.generated.resources.rooms
import bulbous.composeapp.generated.resources.scanning_network
import bulbous.composeapp.generated.resources.searching_nearby
import bulbous.composeapp.generated.resources.select
import bulbous.composeapp.generated.resources.selected_lights
import bulbous.composeapp.generated.resources.turn_off
import bulbous.composeapp.generated.resources.turn_on

/**
 * Luces — the home surface: the active home's Rooms (cards with a master toggle and an aggregate
 * brightness bar) and its bulbs (rows with a live inline brightness bar). One tap on either opens
 * Control.
 *
 * The entity list comes from `BulbViewModel.homeFilteredBulbs`, which is backed by
 * `BulbActionsFacade.visibleEntities()` — the single place active-home + hidden filtering is
 * defined. Never re-filter `viewModel.bulbs` here.
 *
 * Long-press (or the `Seleccionar` header button) starts a multi-selection: taps then toggle picks
 * instead of opening Control, and the bulk bar below the list acts on all of them — including
 * Control, which the bar pushes as `ShellRoute.Control(macs)`.
 *
 * Offline entities stay visible with their controls disabled; every interaction is scoped to its
 * own row, so one unreachable bulb never blocks the rest of the surface.
 */
@Composable
fun LucesScreen(
    viewModel: BulbViewModel,
    selection: LucesSelectionState,
    onEntityClick: (WizBulb) -> Unit,
    onSelectionControl: (List<String>) -> Unit,
    onManageClick: () -> Unit,
    onSetupClick: () -> Unit,
    bottomContentPadding: Dp = 0.dp
) {
    val entities by viewModel.homeFilteredBulbs.collectAsState()
    val settings by viewModel.repository.settings.collectAsState()
    val isInitializing by viewModel.isInitializing.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()

    val activeHome = remember(settings.homes, settings.activeHomeId) {
        settings.homes.find { it.id == settings.activeHomeId }
    }
    val homeName = activeHome?.let { homeLabel(it) } ?: stringResource(Res.string.my_home)
    val customOrder = activeHome?.customOrder ?: emptyList()

    val ordered = remember(entities, customOrder) {
        if (customOrder.isEmpty()) {
            entities.sortedByDescending { it.isOnline }
        } else {
            val orderMap = customOrder.withIndex().associate { it.value to it.index }
            entities.sortedWith(
                compareBy<WizBulb> { orderMap[it.mac] ?: Int.MAX_VALUE }
                    .thenByDescending { it.isOnline }
                    .thenBy { it.displayName }
            )
        }
    }
    val bulbEntities = remember(ordered) { ordered.physical() }

    // A Room's members are its visible bulbs: counts shown on the card must match what the
    // surface actually lists (hidden bulbs stay out of both).
    val roomMembers = remember(bulbEntities, settings.rooms) {
        val visible = bulbEntities.associateBy { it.mac }
        settings.rooms.associate { room -> room.id to room.bulbMacs.mapNotNull { visible[it] } }
    }

    // A Room with no visible member has nothing to control and nothing truthful to aggregate
    // (its virtual bulb averages the hidden members too), so it stays off the surface.
    val roomEntities = remember(ordered, roomMembers) {
        ordered.rooms().filter { roomMembers[it.mac].orEmpty().isNotEmpty() }
    }

    val surfaceMacs = remember(ordered) { ordered.map { it.mac } }

    // A pick counts physical bulbs: a Room and its members are the same lights, so a selection
    // holding both must neither read as twice the lights nor fan a command out twice.
    val selectedBulbs = remember(selection.macs, roomMembers, bulbEntities) {
        physicalPick(selection.macs, roomMembers, bulbEntities)
    }
    val selectedMacs = remember(selectedBulbs) { selectedBulbs.map { it.mac } }

    val headerSubtitle = when {
        selection.isActive -> stringResource(Res.string.selected_lights, selectedBulbs.size)
        entities.isNotEmpty() -> stringResource(Res.string.bulbs_active, entities.count { it.state }, entities.size)
        else -> stringResource(Res.string.manage_lights_hint)
    }

    // A pick that left the surface (home switch, bulb hidden or forgotten) must stop counting.
    LaunchedEffect(surfaceMacs) { selection.retain(surfaceMacs) }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isInitializing -> InitializingState()

                entities.isEmpty() && isDiscovering -> DiscoveringState()

                entities.isEmpty() -> EmptyState(onSetupClick)

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = Spacing.MD,
                        end = Spacing.MD,
                        top = Spacing.SM,
                        bottom = Spacing.XXL + bottomContentPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(Spacing.SM)
                ) {
                    item(key = "header") {
                        LucesHeader(
                            homeName = homeName,
                            homes = settings.homes,
                            activeHomeId = settings.activeHomeId,
                            subtitle = headerSubtitle,
                            isDiscovering = isDiscovering,
                            onSwitchHome = { viewModel.setActiveHome(it) },
                            onRefresh = { viewModel.discover() },
                            onManageClick = onManageClick
                        )
                    }

                    if (roomEntities.isNotEmpty()) {
                        item(key = "rooms-label") { SectionLabel(stringResource(Res.string.rooms)) }
                        items(roomEntities, key = { it.mac }) { room ->
                            val members = roomMembers[room.mac].orEmpty()
                            RoomCard(
                                room = room,
                                memberCount = members.size,
                                memberOnCount = members.count { it.state },
                                isOnline = members.any { it.isOnline },
                                isSelected = room.mac in selection.macs,
                                selecting = selection.isActive,
                                onClick = {
                                    if (selection.isActive) selection.toggle(room.mac) else onEntityClick(room)
                                },
                                onLongClick = { selection.toggle(room.mac) },
                                onToggle = { viewModel.toggle(room.mac) },
                                onDimmingChange = { viewModel.setBrightness(listOf(room.mac), it) }
                            )
                        }
                    }

                    if (bulbEntities.isNotEmpty()) {
                        item(key = "bulbs-label") {
                            BulbsSectionLabel(
                                selecting = selection.isActive,
                                onSelectAll = { selection.selectAll(surfaceMacs) }
                            )
                        }
                        items(bulbEntities, key = { it.mac }) { bulb ->
                            BulbRow(
                                bulb = bulb,
                                isSelected = bulb.mac in selection.macs,
                                selecting = selection.isActive,
                                onClick = {
                                    if (selection.isActive) selection.toggle(bulb.mac) else onEntityClick(bulb)
                                },
                                onLongClick = { selection.toggle(bulb.mac) },
                                onToggle = { viewModel.toggle(bulb.mac) },
                                onDimmingChange = { viewModel.setBrightness(listOf(bulb.mac), it) }
                            )
                        }
                    }
                }
            }
        }

        // Takes its own layout space under the list, so nothing can ever cover it — including
        // the root error surface, which grows the shell's column instead of floating over it.
        AnimatedVisibility(
            visible = selection.isActive,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            BulkSelectionBar(
                selected = selectedBulbs,
                onControl = { onSelectionControl(selectedMacs) },
                onClear = { selection.clear() },
                onPower = { on -> viewModel.setSelectionPower(selectedMacs, on) },
                onBrightness = { viewModel.setBrightness(selectedMacs, it) }
            )
        }
    }
}

/** Home switcher (when more than one home exists) plus the Manage entry and a discovery refresh. */
@Composable
private fun LucesHeader(
    homeName: String,
    homes: List<WizHome>,
    activeHomeId: String,
    subtitle: String,
    isDiscovering: Boolean,
    onSwitchHome: (String) -> Unit,
    onRefresh: () -> Unit,
    onManageClick: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = Spacing.XS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Row(
                modifier = Modifier
                    .clip(BulbousShapes.pill)
                    .clickable(enabled = homes.size > 1) {
                        haptic.clickFeedback()
                        menuOpen = true
                    }
                    .padding(horizontal = Spacing.XS, vertical = Spacing.XXS),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Home,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(Spacing.XS))
                Column {
                    Text(
                        text = homeName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = BulbousTheme.colors.ink2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                Text(
                    text = stringResource(Res.string.homes),
                    style = MaterialTheme.typography.labelMedium,
                    color = BulbousTheme.colors.ink2,
                    modifier = Modifier.padding(horizontal = Spacing.MD, vertical = Spacing.XS)
                )
                homes.forEach { home ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = homeLabel(home),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onSwitchHome(home.id)
                        },
                        trailingIcon = {
                            if (home.id == activeHomeId) {
                                Icon(Icons.Filled.Check, contentDescription = null)
                            }
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        IconButton(onClick = { haptic.clickFeedback(); onRefresh() }, enabled = !isDiscovering) {
            if (isDiscovering) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(Res.string.refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        TextButton(onClick = { haptic.clickFeedback(); onManageClick() }) {
            Text(stringResource(Res.string.manage_title))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = Spacing.XS, bottom = Spacing.None)
    )
}

/**
 * "Mis bombillas" plus the always-visible way into multi-selection (long-press is the fast one).
 * It lives here rather than in the header: at 420dp the header row already carries the home chip,
 * refresh and Gestionar, and a fourth control wrapped its own label.
 */
@Composable
private fun BulbsSectionLabel(selecting: Boolean, onSelectAll: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.XS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(Res.string.my_bulbs),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.weight(1f))
        if (!selecting) {
            TextButton(onClick = { haptic.clickFeedback(); onSelectAll() }) {
                Text(stringResource(Res.string.select))
            }
        }
    }
}

@Composable
private fun RoomCard(
    room: WizBulb,
    memberCount: Int,
    memberOnCount: Int,
    isOnline: Boolean,
    isSelected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggle: () -> Unit,
    onDimmingChange: (Int) -> Unit
) {
    val tint = bulbTint(room)
    val subtitle = if (!isOnline) {
        stringResource(Res.string.bulb_offline)
    } else {
        stringResource(Res.string.bulbs_active, memberOnCount, memberCount)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isOnline) 1f else 0.6f)
            .selectionClickable(isSelected, selecting, onClick, onLongClick),
        shape = BulbousShapes.card,
        colors = CardDefaults.cardColors(
            containerColor = selectionContainer(isSelected, MaterialTheme.colorScheme.surfaceContainerHigh)
        )
    ) {
        Column(
            modifier = Modifier.padding(Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.XS)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BulbGlowDot(
                    on = room.state,
                    dimming = room.dimming,
                    color = tint,
                    iconType = room.iconType,
                    size = 44.dp
                )
                Spacer(modifier = Modifier.width(Spacing.SM))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = BulbousTheme.colors.ink2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isSelected) SelectedCheck()
                BulbousSwitch(
                    checked = room.state,
                    onCheckedChange = {
                        haptic.clickFeedback()
                        onToggle()
                    },
                    enabled = isOnline,
                    contentDescription = room.displayName
                )
            }

            LiveBrightnessBar(
                dimming = room.dimming,
                on = room.state,
                color = tint,
                enabled = isOnline && room.state,
                onDimmingChange = onDimmingChange,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun BulbRow(
    bulb: WizBulb,
    isSelected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggle: () -> Unit,
    onDimmingChange: (Int) -> Unit
) {
    val tint = bulbTint(bulb)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (bulb.isOnline) 1f else 0.6f)
            .selectionClickable(isSelected, selecting, onClick, onLongClick),
        shape = BulbousShapes.card,
        colors = CardDefaults.cardColors(
            containerColor = selectionContainer(isSelected, MaterialTheme.colorScheme.surfaceContainer)
        )
    ) {
        Column(
            modifier = Modifier.padding(Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.XS)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BulbGlowDot(
                    on = bulb.state,
                    dimming = bulb.dimming,
                    color = tint,
                    iconType = bulb.iconType,
                    size = 40.dp
                )
                Spacer(modifier = Modifier.width(Spacing.SM))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bulb.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = getModeDescription(bulb),
                        style = MaterialTheme.typography.bodySmall,
                        color = BulbousTheme.colors.ink2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (bulb.isOnline && bulb.state) {
                    Text(
                        text = "${bulb.dimming}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(Spacing.XS))
                }
                if (isSelected) SelectedCheck()
                BulbousSwitch(
                    checked = bulb.state,
                    onCheckedChange = {
                        haptic.clickFeedback()
                        onToggle()
                    },
                    enabled = bulb.isOnline,
                    contentDescription = bulb.displayName
                )
            }

            LiveBrightnessBar(
                dimming = bulb.dimming,
                on = bulb.state,
                color = tint,
                enabled = bulb.isOnline && bulb.state,
                onDimmingChange = onDimmingChange,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun InitializingState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(modifier = Modifier.size(48.dp), strokeWidth = 3.dp)
        Spacer(modifier = Modifier.height(Spacing.MD))
        Text(
            text = stringResource(Res.string.initializing),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyState(onSetupClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.XL),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        SquircleIconBox(
            size = 120.dp,
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ) {
            Icon(
                imageVector = Icons.Filled.Lightbulb,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(Spacing.XL))
        Text(
            text = stringResource(Res.string.no_bulbs_found),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black
        )
        Spacer(modifier = Modifier.height(Spacing.XS))
        Text(
            text = stringResource(Res.string.no_bulbs_found_description),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Spacing.XXL))
        Button(
            onClick = { onSetupClick() },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = BulbousShapes.pill
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(Spacing.XS))
            Text(stringResource(Res.string.add_first_bulb))
        }
    }
}

@Composable
private fun DiscoveringState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                modifier = Modifier.size(100.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
            )
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(Spacing.XL))
        Text(
            text = stringResource(Res.string.scanning_network),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(Res.string.searching_nearby),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * The bulk bar for a multi-selection: count, open Control for the whole pick, leave selection,
 * plus the two operations that don't need a screen of their own — power and brightness. Color,
 * Modos de luz and Scene capture live on the Control screen this bar feeds.
 *
 * It is laid out under the list, never over it, so the root error surface (which takes space in
 * the shell's column) can shrink the list but never cover the bar or its buttons.
 */
@Composable
private fun BulkSelectionBar(
    selected: List<WizBulb>,
    onControl: () -> Unit,
    onClear: () -> Unit,
    onPower: (Boolean) -> Unit,
    onBrightness: (Int) -> Unit
) {
    val averageDimming = if (selected.isEmpty()) 0 else selected.sumOf { it.dimming } / selected.size
    val tint = selected.firstOrNull()?.let { bulbTint(it) } ?: MaterialTheme.colorScheme.primary

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.MD, vertical = Spacing.SM),
            verticalArrangement = Arrangement.spacedBy(Spacing.SM)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.selected_lights, selected.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        haptic.mediumFeedback()
                        onControl()
                    },
                    shape = BulbousShapes.pill
                ) {
                    Text(stringResource(Res.string.control))
                }
                IconButton(onClick = { haptic.clickFeedback(); onClear() }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(Res.string.exit_selection)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.SM)) {
                FilledTonalButton(
                    onClick = {
                        haptic.clickFeedback()
                        onPower(true)
                    },
                    modifier = Modifier.weight(1f).height(Spacing.XXL),
                    shape = BulbousShapes.pill
                ) {
                    Text(stringResource(Res.string.turn_on))
                }
                FilledTonalButton(
                    onClick = {
                        haptic.clickFeedback()
                        onPower(false)
                    },
                    modifier = Modifier.weight(1f).height(Spacing.XXL),
                    shape = BulbousShapes.pill
                ) {
                    Text(stringResource(Res.string.turn_off))
                }
            }

            LiveBrightnessBar(
                dimming = averageDimming,
                on = selected.any { it.state },
                color = tint,
                enabled = selected.isNotEmpty(),
                onDimmingChange = onBrightness,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Pick tint + the a11y `selected` state that selection mode gives every row. */
@Composable
private fun selectionContainer(isSelected: Boolean, rest: Color): Color =
    if (isSelected) MaterialTheme.colorScheme.primaryContainer else rest

@Composable
private fun SelectedCheck() {
    Icon(
        imageVector = Icons.Filled.Check,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.padding(end = Spacing.XS)
    )
}

/**
 * Tap opens Control — or toggles the pick while selecting; long-press starts selecting
 * (the `Seleccionar` header button is the visible way in, this is the fast one).
 */
@Composable
private fun Modifier.selectionClickable(
    isSelected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
): Modifier {
    val longPressLabel = stringResource(Res.string.select)
    return this
        .then(if (selecting) Modifier.semantics { selected = isSelected } else Modifier)
        .combinedClickable(
            onLongClickLabel = longPressLabel,
            onClick = {
                haptic.clickFeedback()
                onClick()
            },
            onLongClick = {
                haptic.mediumFeedback()
                onLongClick()
            }
        )
}
