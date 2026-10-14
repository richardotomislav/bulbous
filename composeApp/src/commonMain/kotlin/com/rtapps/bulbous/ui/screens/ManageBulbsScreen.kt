package com.rtapps.bulbous.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.model.physical
import com.rtapps.bulbous.ui.components.OneUiSegmentedTabRow
import com.rtapps.bulbous.ui.screens.manage.AddBulbsSection
import com.rtapps.bulbous.ui.screens.manage.BulbsSection
import com.rtapps.bulbous.ui.screens.manage.RoomsSection
import com.rtapps.bulbous.ui.screens.manage.ScenesSection
import com.rtapps.bulbous.ui.screens.manage.HomesSection
import com.rtapps.bulbous.ui.screens.manage.ManageBulbsDialogs
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

/**
 * Merged screen for managing and setting up bulbs, rooms, and homes.
 * Features a tabbed layout:
 * - Manage Tab: switch homes, manage rooms, reorder/delete bulbs.
 * - Add Bulbs Tab: manually add bulbs by IP, scan network, flash to identify, and rename before adding.
 *
 * This file is a slim scaffold only (Scaffold/TopBar/tabs/state hoisting + LazyColumn
 * wiring). The actual section content lives in `ui/screens/manage/{HomesSection,
 * RoomsSection, BulbsSection, ManageDialogs}.kt`; the shared `EntityCard`/
 * `OneUiSegmentedTabRow` live in `ui/components/`. It is a pushed route of the shell
 * (`ui/shell/AppShell.kt`), so it is composed only while it is on screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageBulbsScreen(
    viewModel: BulbViewModel,
    startOnAddTab: Boolean = false,
    onBack: () -> Unit,
    bottomContentPadding: Dp = 0.dp
) {
    val bulbs by viewModel.bulbs.collectAsState()
    // 2026-05-23 duplicate-key LazyColumn crash fix: filter out virtual room
    // "bulbs" so their ids never collide with real bulb macs further down.
    val physicalBulbs = remember(bulbs) { bulbs.physical() }
    val settings by viewModel.repository.settings.collectAsState()
    val activeHomeId = settings.activeHomeId
    val homes = settings.homes
    val activeHome = remember(homes, activeHomeId) { homes.find { it.id == activeHomeId } }
    val customOrder = activeHome?.customOrder ?: emptyList()

    val discoveredBulbs by viewModel.discoveredSetupBulbs.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()

    var activeTab by remember { mutableStateOf(if (startOnAddTab) 1 else 0) }
    var manualIp by remember { mutableStateOf("") }

    // Dialog-trigger state, hoisted here and passed by reference to ManageBulbsDialogs.
    val showCreateHomeDialog = remember { mutableStateOf(false) }
    val showCreateRoomDialog = remember { mutableStateOf(false) }
    val showReorderDialog = remember { mutableStateOf(false) }
    val editingHome = remember { mutableStateOf<WizHome?>(null) }
    val deletingHome = remember { mutableStateOf<WizHome?>(null) }
    val deletingRoomId = remember { mutableStateOf<String?>(null) }
    val movingBulb = remember { mutableStateOf<WizBulb?>(null) }
    val pendingAddBulb = remember { mutableStateOf<WizBulb?>(null) }
    val renamingScene = remember { mutableStateOf<CapturedScene?>(null) }
    val deletingScene = remember { mutableStateOf<CapturedScene?>(null) }

    val unknownHomeName = stringResource(Res.string.unknown)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumTopAppBar(
                title = {
                    val isCollapsed = LocalTextStyle.current.fontSize.let { it.isSp && it.value < 24f }
                    Text(
                        text = stringResource(Res.string.setup_bulbs),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = if (isCollapsed) Spacing.None else Spacing.SM)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { haptic.clickFeedback(); onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                    }
                },
                scrollBehavior = scrollBehavior,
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
            OneUiSegmentedTabRow(
                selectedTabIndex = activeTab,
                tabs = listOf(stringResource(Res.string.tab_manage), stringResource(Res.string.tab_add_bulbs)),
                onTabSelected = { activeTab = it }
            )

            if (activeTab == 0) {
                val homeBulbs = remember(physicalBulbs, activeHomeId) {
                    physicalBulbs.filter { it.homeId == activeHomeId }
                }
                val sortedHomeBulbs = remember(homeBulbs, customOrder) {
                    if (customOrder.isEmpty()) {
                        homeBulbs.sortedWith(
                            compareByDescending<WizBulb> { it.isOnline }
                                .thenBy { it.displayName }
                        )
                    } else {
                        val orderMap = customOrder.withIndex().associate { it.value to it.index }
                        homeBulbs.sortedWith(
                            compareBy<WizBulb> { orderMap[it.mac] ?: Int.MAX_VALUE }
                                .thenByDescending { it.isOnline }
                                .thenBy { it.displayName }
                        )
                    }
                }
                val homeRooms = remember(settings.rooms, activeHomeId) {
                    settings.rooms.filter { it.homeId == activeHomeId }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = Spacing.MD),
                    verticalArrangement = Arrangement.spacedBy(Spacing.MD),
                    contentPadding = PaddingValues(top = Spacing.MD, bottom = Spacing.MD + bottomContentPadding)
                ) {
                    item {
                        HomesSection(
                            homes = homes,
                            activeHomeId = activeHomeId,
                            bulbCountFor = { id -> physicalBulbs.count { it.homeId == id } },
                            onlineCountFor = { id -> physicalBulbs.count { it.homeId == id && it.isOnline } },
                            autoSwitchEnabled = settings.autoSwitchHome,
                            onAutoSwitchChange = { enabled ->
                                viewModel.updateSettings { it.copy(autoSwitchHome = enabled) }
                            },
                            onSelectHome = { viewModel.setActiveHome(it.id) },
                            onEditHome = { editingHome.value = it },
                            onDeleteHome = { deletingHome.value = it },
                            onCreateHomeClick = { showCreateHomeDialog.value = true }
                        )
                    }

                    item {
                        RoomsSection(
                            rooms = homeRooms,
                            onCreateRoomClick = { showCreateRoomDialog.value = true },
                            onDeleteRoom = { deletingRoomId.value = it.id }
                        )
                    }

                    item {
                        BulbsSection(
                            bulbs = sortedHomeBulbs,
                            homeNameFor = { homeId -> homes.find { it.id == homeId }?.name ?: unknownHomeName },
                            onReorderClick = { showReorderDialog.value = true },
                            onRename = { viewModel.requestRename(it.mac) },
                            onToggleHidden = { viewModel.toggleBulbHidden(it.mac) },
                            onForget = { viewModel.removeBulbFromMain(it.mac) },
                            onMoveHome = { movingBulb.value = it }
                        )
                    }

                    item {
                        ScenesSection(
                            scenes = settings.scenes,
                            bulbs = bulbs,
                            onApply = { viewModel.applyScene(it) },
                            onRename = { renamingScene.value = it },
                            onDelete = { deletingScene.value = it }
                        )
                    }

                    item { Spacer(modifier = Modifier.height(Spacing.XL)) }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = Spacing.MD),
                    verticalArrangement = Arrangement.spacedBy(Spacing.MD),
                    contentPadding = PaddingValues(top = Spacing.MD, bottom = Spacing.MD + bottomContentPadding)
                ) {
                    item {
                        AddBulbsSection(
                            manualIp = manualIp,
                            onManualIpChange = { manualIp = it },
                            onAddManualIp = {
                                viewModel.addBulbByIp(manualIp)
                                manualIp = ""
                            },
                            isDiscovering = isDiscovering,
                            discoveredBulbs = discoveredBulbs,
                            onScan = { viewModel.setupDiscovery() },
                            onSetupAction = { pendingAddBulb.value = it },
                            onFlash = { viewModel.flashBulb(it.ip) }
                        )
                    }

                    item { Spacer(modifier = Modifier.height(Spacing.XL)) }
                }
            }
        }
    }

    ManageBulbsDialogs(
        viewModel = viewModel,
        bulbs = bulbs,
        homes = homes,
        physicalBulbs = physicalBulbs,
        rooms = settings.rooms,
        activeHomeId = activeHomeId,
        customOrder = customOrder,
        isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
        pendingAddBulb = pendingAddBulb,
        showReorderDialog = showReorderDialog,
        showCreateHomeDialog = showCreateHomeDialog,
        editingHome = editingHome,
        deletingHome = deletingHome,
        movingBulb = movingBulb,
        showCreateRoomDialog = showCreateRoomDialog,
        deletingRoomId = deletingRoomId,
        renamingScene = renamingScene,
        deletingScene = deletingScene
    )
}
