package com.rtapps.bulbous.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.model.physical
import com.rtapps.bulbous.ui.screens.manage.AddBulbsSection
import com.rtapps.bulbous.ui.screens.manage.BulbDetailsSheet
import com.rtapps.bulbous.ui.screens.manage.BulbsSection
import com.rtapps.bulbous.ui.screens.manage.HomesSection
import com.rtapps.bulbous.ui.screens.manage.ManageDialogs
import com.rtapps.bulbous.ui.screens.manage.ManageDialogState
import com.rtapps.bulbous.ui.screens.manage.RoomsSection
import com.rtapps.bulbous.ui.screens.manage.ScenesSection
import com.rtapps.bulbous.ui.shell.ManageSection
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.back
import bulbous.composeapp.generated.resources.setup_bulbs
import bulbous.composeapp.generated.resources.tab_add_bulbs
import bulbous.composeapp.generated.resources.tab_manage

/**
 * Manage — the pushed surface for Homes, Rooms and Bulbs, plus the two ways to add a bulb
 * (LAN discovery and manual IP).
 *
 * [startSection] comes from the route (`ShellRoute.Manage`), so every entry point lands on the
 * section it asked for: the Luces empty state's "add your first bulb" opens
 * [ManageSection.AddBulbs], the Luces header's Manage entry opens [ManageSection.Overview]. The
 * section is keyed on [startSection] and stays user-switchable afterwards.
 *
 * This surface deliberately lists hidden bulbs (it is where they are hidden, unhidden and
 * forgotten) and therefore reads `viewModel.bulbs` scoped to the active home by itself.
 * `BulbActionsFacade.visibleEntities()` remains the ONE active-home + `!isHidden` filter for the
 * surfaces that must not show hidden bulbs (Luces, platform surfaces) — never re-derive *that*
 * filter here, and never narrow this list to it.
 *
 * Section content lives in `ui/screens/manage/`; dialogs are hosted by [ManageDialogs], which
 * submits through the app's single `DialogHost`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageScreen(
    viewModel: BulbViewModel,
    startSection: ManageSection = ManageSection.Overview,
    onBack: () -> Unit
) {
    val bulbs by viewModel.bulbs.collectAsState()
    val settings by viewModel.repository.settings.collectAsState()
    val discoveredBulbs by viewModel.discoveredSetupBulbs.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()

    val homes = settings.homes
    val activeHomeId = settings.activeHomeId
    val allBulbs = remember(bulbs) { bulbs.physical() }
    val homeRooms = remember(settings.rooms, activeHomeId) {
        settings.rooms.filter { it.homeId == activeHomeId }
    }
    // One order covers Rooms and bulbs alike (the reorder dialog saves both in `customOrder`).
    val customOrder = remember(homes, activeHomeId) {
        homes.find { it.id == activeHomeId }?.customOrder ?: emptyList()
    }
    val homeBulbs = remember(allBulbs, activeHomeId) { allBulbs.filter { it.homeId == activeHomeId } }
    val orderedRooms = remember(homeRooms, customOrder) {
        homeRooms.ordered(customOrder, key = { it.id }, fallback = compareBy { it.name })
    }
    val orderedBulbs = remember(homeBulbs, customOrder) {
        homeBulbs.ordered(
            customOrder,
            key = { it.mac },
            fallback = compareByDescending<WizBulb> { it.isOnline }.thenBy { it.displayName }
        )
    }
    // "One Room per Bulb", so a bulb mac maps to at most one Room name — shown on its row.
    val roomNameByBulb = remember(settings.rooms) {
        settings.rooms.flatMap { room -> room.bulbMacs.map { it to room.name } }.toMap()
    }

    // The dialog reorders exactly what the sections show, in the sections' own order (Rooms
    // first, then bulbs) — never a second, divergent sort.
    val reorderItems = remember(orderedRooms, orderedBulbs) {
        orderedRooms.map { WizBulb(ip = "", mac = it.id, alias = it.name, iconType = it.iconType) } +
            orderedBulbs
    }

    var section by remember(startSection) { mutableStateOf(startSection) }
    var manualIp by remember { mutableStateOf("") }
    // Bulb details opens from a bulb row's menu; the mac (not the Bulb) is held so the sheet
    // always reads the live entity — reachability included — as the refresh cycle updates it.
    var detailsBulbMac by remember { mutableStateOf<String?>(null) }
    val dialogs = remember { ManageDialogState() }

    Scaffold(
        // The root reserves the system bars; the app bar below must not pad the status bar a
        // second time (this screen keeps its exact current top spacing).
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = { Text(stringResource(Res.string.setup_bulbs)) },
                navigationIcon = {
                    IconButton(onClick = { haptic.clickFeedback(); onBack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SecondaryTabRow(
                selectedTabIndex = section.ordinal,
                modifier = Modifier.fillMaxWidth()
            ) {
                ManageSection.entries.forEach { tab ->
                    Tab(
                        selected = section == tab,
                        onClick = {
                            haptic.clickFeedback()
                            section = tab
                        },
                        text = { Text(stringResource(tab.labelRes)) }
                    )
                }
            }

            when (section) {
                ManageSection.Overview -> OverviewSection(
                    viewModel = viewModel,
                    homes = homes,
                    activeHomeId = activeHomeId,
                    allBulbs = allBulbs,
                    scopeBulbs = bulbs,
                    autoSwitchEnabled = settings.autoSwitchHome,
                    orderedRooms = orderedRooms,
                    orderedBulbs = orderedBulbs,
                    scenes = settings.scenes,
                    roomNameFor = { mac -> roomNameByBulb[mac] },
                    dialogs = dialogs,
                    onBulbDetails = { detailsBulbMac = it.mac }
                )

                ManageSection.AddBulbs -> AddBulbsSection(
                    manualIp = manualIp,
                    onManualIpChange = { manualIp = it },
                    onAddManualIp = {
                        viewModel.addBulbByIp(manualIp.trim())
                        manualIp = ""
                    },
                    isDiscovering = isDiscovering,
                    discoveredBulbs = discoveredBulbs,
                    onScan = { viewModel.setupDiscovery() },
                    onSetupAction = { dialogs.pendingAddBulb = it },
                    onFlash = { viewModel.flashBulb(it.ip) }
                )
            }
        }
    }

    val detailsBulb = detailsBulbMac?.let { mac -> allBulbs.find { it.mac == mac } }
    if (detailsBulb != null) {
        BulbDetailsSheet(
            viewModel = viewModel,
            bulb = detailsBulb,
            isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
            onDismiss = { detailsBulbMac = null }
        )
    }

    ManageDialogs(
        viewModel = viewModel,
        dialogs = dialogs,
        bulbs = homeBulbs,
        allBulbs = allBulbs,
        rooms = homeRooms,
        homes = homes,
        reorderItems = reorderItems,
        isGlassmorphismEnabled = settings.isGlassmorphismEnabled
    )
}

/**
 * The Manage sections, in fixed order: Homes, Rooms, Bulbs, Scenes (captured Scenes: apply,
 * rename, delete — ticket #13).
 */
@Composable
private fun OverviewSection(
    viewModel: BulbViewModel,
    homes: List<WizHome>,
    activeHomeId: String,
    allBulbs: List<WizBulb>,
    scopeBulbs: List<WizBulb>,
    autoSwitchEnabled: Boolean,
    orderedRooms: List<Room>,
    orderedBulbs: List<WizBulb>,
    scenes: List<CapturedScene>,
    roomNameFor: (String) -> String?,
    dialogs: ManageDialogState,
    onBulbDetails: (WizBulb) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.MD),
        verticalArrangement = Arrangement.spacedBy(Spacing.MD),
        contentPadding = PaddingValues(top = Spacing.MD, bottom = Spacing.XXL)
    ) {
        item(key = "homes") {
            HomesSection(
                homes = homes,
                activeHomeId = activeHomeId,
                bulbCountFor = { id -> allBulbs.count { it.homeId == id } },
                onlineCountFor = { id -> allBulbs.count { it.homeId == id && it.isOnline } },
                autoSwitchEnabled = autoSwitchEnabled,
                onAutoSwitchChange = { enabled ->
                    viewModel.updateSettings { it.copy(autoSwitchHome = enabled) }
                },
                onSelectHome = { viewModel.setActiveHome(it.id) },
                onEditHome = { dialogs.editingHome = it },
                onDeleteHome = { dialogs.deletingHome = it },
                onCreateHomeClick = { dialogs.creatingHome = true }
            )
        }

        item(key = "rooms") {
            RoomsSection(
                rooms = orderedRooms,
                onCreateRoomClick = { dialogs.creatingRoom = true },
                onEditRoom = { dialogs.editingRoom = it },
                onDeleteRoom = { dialogs.deletingRoom = it }
            )
        }

        item(key = "bulbs") {
            BulbsSection(
                bulbs = orderedBulbs,
                roomNameFor = roomNameFor,
                canReorder = orderedRooms.isNotEmpty() || orderedBulbs.isNotEmpty(),
                onReorderClick = { dialogs.reorderingHomeId = activeHomeId },
                onRename = { viewModel.requestRename(it.mac) },
                onAssignRoom = { dialogs.assigningBulb = it },
                onToggleHidden = { viewModel.toggleBulbHidden(it.mac) },
                onForget = { viewModel.removeBulbFromMain(it.mac) },
                onMoveHome = { dialogs.movingBulb = it },
                onDetails = onBulbDetails
            )
        }

        item(key = "scenes") {
            ScenesSection(
                scenes = scenes,
                // Every bulb entity, virtual Rooms included: a Scene's scope may be a Room id,
                // which only the derived list carries (allBulbs is physical-only by design).
                bulbs = scopeBulbs,
                onApply = { viewModel.applyScene(it) },
                onRename = { dialogs.renamingScene = it },
                onDelete = { dialogs.deletingScene = it }
            )
        }
    }
}

/** Order within [customOrder]; entities missing from the order sink to the bottom, in [fallback] order. */
private fun <T> List<T>.ordered(
    customOrder: List<String>,
    key: (T) -> String,
    fallback: Comparator<T>
): List<T> = if (customOrder.isEmpty()) {
    sortedWith(fallback)
} else {
    val order = customOrder.withIndex().associate { it.value to it.index }
    sortedWith(compareBy<T> { order[key(it)] ?: Int.MAX_VALUE }.then(fallback))
}

/** The tab each Manage section is reachable through. */
private val ManageSection.labelRes: StringResource
    get() = when (this) {
        ManageSection.Overview -> Res.string.tab_manage
        ManageSection.AddBulbs -> Res.string.tab_add_bulbs
    }
