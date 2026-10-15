package com.rtapps.bulbous.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.physical
import com.rtapps.bulbous.model.rooms
import com.rtapps.bulbous.ui.components.BulbRow
import com.rtapps.bulbous.ui.components.SceneNameDialog
import com.rtapps.bulbous.ui.components.heroMorphModifier
import com.rtapps.bulbous.ui.components.homeLabel
import com.rtapps.bulbous.ui.theme.LocalReduceMotion
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.bulbs_active
import bulbous.composeapp.generated.resources.capture_scene_hint
import bulbous.composeapp.generated.resources.manage_lights_hint
import bulbous.composeapp.generated.resources.my_home
import bulbous.composeapp.generated.resources.rooms
import bulbous.composeapp.generated.resources.save_scene
import bulbous.composeapp.generated.resources.selected_lights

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
 * instead of opening Control, and the bulk bar below the list acts on all of them — power,
 * brightness, color and Scene capture, plus Control, which the bar pushes as
 * `ShellRoute.Control(macs)`.
 *
 * Offline entities stay visible with their controls disabled; every interaction is scoped to its
 * own row, so one unreachable bulb never blocks the rest of the surface.
 *
 * Rows register the [SharedTransitionScope] hero key (ADR-0001), so the row whose glow matches
 * Control's target morphs into that screen's hero while the shell transition runs.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.LucesScreen(
    viewModel: BulbViewModel,
    selection: LucesSelectionState,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onEntityClick: (WizBulb) -> Unit,
    onSelectionControl: (List<String>) -> Unit,
    onManageClick: () -> Unit,
    onSetupClick: () -> Unit,
    bottomContentPadding: Dp = Spacing.None
) {
    val entities by viewModel.homeFilteredBulbs.collectAsState()
    val settings by viewModel.repository.settings.collectAsState()
    val isInitializing by viewModel.isInitializing.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val sceneCaptured by viewModel.sceneCaptured.collectAsState()
    val reduceMotion = LocalReduceMotion.current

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

    // "Bombillas" counts physical bulbs: a Room is one row on this surface but it is not a
    // second light, so including it would report more lights than the home has.
    val headerSubtitle = when {
        selection.isActive -> stringResource(Res.string.selected_lights, selectedBulbs.size)
        bulbEntities.isNotEmpty() -> stringResource(
            Res.string.bulbs_active,
            bulbEntities.count { it.state },
            bulbEntities.size
        )
        else -> stringResource(Res.string.manage_lights_hint)
    }

    // A pick that left the surface (home switch, bulb hidden or forgotten) must stop counting.
    LaunchedEffect(surfaceMacs) { selection.retain(surfaceMacs) }

    var showCaptureDialog by remember { mutableStateOf(false) }
    if (showCaptureDialog) {
        SceneNameDialog(
            title = stringResource(Res.string.capture_scene_hint),
            initialName = stringResource(Res.string.selected_lights, selectedBulbs.size),
            confirmLabel = stringResource(Res.string.save_scene),
            isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
            onConfirm = { name ->
                viewModel.captureScene(selectedMacs, name)
                showCaptureDialog = false
            },
            onDismiss = { showCaptureDialog = false }
        )
    }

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
                        item(key = "rooms-label") { LucesSectionLabel(stringResource(Res.string.rooms)) }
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
                                onDimmingChange = { viewModel.setBrightness(listOf(room.mac), it) },
                                glowModifier = heroMorphModifier(room.mac, animatedVisibilityScope, reduceMotion)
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
                                onDimmingChange = { viewModel.setBrightness(listOf(bulb.mac), it) },
                                glowModifier = heroMorphModifier(bulb.mac, animatedVisibilityScope, reduceMotion)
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
                isCaptured = sceneCaptured,
                isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
                onControl = { onSelectionControl(selectedMacs) },
                onClear = { selection.clear() },
                onPower = { on -> viewModel.setSelectionPower(selectedMacs, on) },
                onBrightness = { viewModel.setBrightness(selectedMacs, it) },
                onColor = { r, g, b -> viewModel.setColor(selectedMacs, r, g, b) },
                onCapture = { showCaptureDialog = true }
            )
        }
    }
}
