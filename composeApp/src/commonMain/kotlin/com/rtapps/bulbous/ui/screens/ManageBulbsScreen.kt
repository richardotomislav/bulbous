package com.rtapps.bulbous.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.viewmodel.BulbViewModel
import com.rtapps.bulbous.ui.components.RenameDialog
import com.rtapps.bulbous.ui.components.OneUiDialog
import com.rtapps.bulbous.ui.components.OneUiAlertDialog
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.unit.sp
import com.rtapps.bulbous.network.WifiManager
import androidx.compose.ui.input.nestedscroll.nestedScroll
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.foundation.border
import bulbous.composeapp.generated.resources.*

/**
 * Merged screen for managing and setting up bulbs, groups, and homes.
 * Features a tabbed layout:
 * - Manage Tab: switch homes, manage groups, reorder/delete bulbs.
 * - Add Bulbs Tab: manually add bulbs by IP, scan network, flash to identify, and rename before adding.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageBulbsScreen(
    viewModel: BulbViewModel,
    startOnAddTab: Boolean = false,
    onBack: () -> Unit
) {
    val bulbs by viewModel.bulbs.collectAsState()
    val physicalBulbs = remember(bulbs) { bulbs.filter { !it.mac.startsWith("group_") } }
    val settings by viewModel.repository.settings.collectAsState()
    val activeHomeId = settings.activeHomeId
    val homes = settings.homes
    val activeHome = remember(homes, activeHomeId) { homes.find { it.id == activeHomeId } }
    val customOrder = activeHome?.customOrder ?: emptyList()

    val discoveredBulbs by viewModel.discoveredSetupBulbs.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()

    var activeTab by remember { mutableStateOf(if (startOnAddTab) 1 else 0) }

    var showCreateHomeDialog by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showReorderDialog by remember { mutableStateOf(false) }
    var editingHome by remember { mutableStateOf<WizHome?>(null) }
    var deletingHome by remember { mutableStateOf<WizHome?>(null) }
    var deletingGroupId by remember { mutableStateOf<String?>(null) }
    var movingBulb by remember { mutableStateOf<WizBulb?>(null) }
    
    // Add bulb renaming prompt state
    var pendingAddBulb by remember { mutableStateOf<WizBulb?>(null) }
    var manualIp by remember { mutableStateOf("") }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumTopAppBar(
                title = { 
                    val isCollapsed = LocalTextStyle.current.fontSize.let { it.isSp && it.value < 24f }
                    Text(
                        text = stringResource(Res.string.setup_bulbs),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = if (isCollapsed) 0.dp else 12.dp)
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = { haptic.clickFeedback(); onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.mediumTopAppBarColors(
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
                // Tab 0: Manage homes, groups, and all bulbs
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

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(vertical = 16.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .padding(12.dp),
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
                            Switch(
                                checked = settings.autoSwitchHome,
                                onCheckedChange = { 
                                    haptic.clickFeedback()
                                    viewModel.updateSettings(settings.copy(autoSwitchHome = it))
                                }
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionLabel(stringResource(Res.string.homes), Icons.Default.Home)
                            TextButton(onClick = {
                                haptic.clickFeedback()
                                showCreateHomeDialog = true
                            }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(Res.string.new_home))
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                homes.forEachIndexed { index, home ->
                                    val isActive = home.id == activeHomeId
                                    val bulbCount = physicalBulbs.count { it.homeId == home.id }
                                    val onlineCount = physicalBulbs.count { it.homeId == home.id && it.isOnline }

                                    HomeCard(
                                        home = home,
                                        isActive = isActive,
                                        bulbCount = bulbCount,
                                        onlineCount = onlineCount,
                                        grouped = true,
                                        onSelect = {
                                            haptic.clickFeedback()
                                            viewModel.setActiveHome(home.id)
                                        },
                                        onEdit = {
                                            haptic.lightFeedback()
                                            editingHome = home
                                        },
                                        onDelete = if (home.id != "default") {
                                            {
                                                haptic.mediumFeedback()
                                                deletingHome = home
                                            }
                                        } else null
                                    )
                                    if (index < homes.size - 1) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionLabel(stringResource(Res.string.groups), Icons.Default.Folder)
                            TextButton(onClick = {
                                haptic.clickFeedback()
                                showCreateGroupDialog = true
                            }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(Res.string.new_group))
                            }
                        }
                    }

                    val homeGroups = settings.groups.filter { it.homeId == activeHomeId }
                    if (homeGroups.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(Res.string.no_groups_found),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    } else {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                    homeGroups.forEachIndexed { index, group ->
                                        GroupCard(
                                            group = group,
                                            grouped = true,
                                            onDelete = {
                                                haptic.mediumFeedback()
                                                deletingGroupId = group.id
                                            }
                                        )
                                        if (index < homeGroups.size - 1) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionLabel(stringResource(Res.string.all_bulbs), Icons.Default.Lightbulb)
                            TextButton(onClick = {
                                haptic.clickFeedback()
                                showReorderDialog = true
                            }) {
                                Icon(Icons.Default.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(Res.string.reorder_bulbs))
                            }
                        }
                    }

                    if (physicalBulbs.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(Res.string.no_bulbs_found_description),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    } else {

                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                    sortedHomeBulbs.forEachIndexed { index, bulb ->
                                        val homeName = homes.find { it.id == bulb.homeId }?.name ?: stringResource(Res.string.unknown)
                                        ManagedBulbCard(
                                            bulb = bulb,
                                            homeName = homeName,
                                            grouped = true,
                                            onRename = {
                                                haptic.lightFeedback()
                                                viewModel.requestRename(bulb.mac)
                                            },
                                            onToggleHidden = {
                                                haptic.lightFeedback()
                                                viewModel.toggleBulbHidden(bulb.mac)
                                            },
                                            onForget = {
                                                haptic.mediumFeedback()
                                                viewModel.removeBulbFromMain(bulb.mac)
                                            },
                                            onMoveHome = {
                                                haptic.lightFeedback()
                                                movingBulb = bulb
                                            }
                                        )
                                        if (index < sortedHomeBulbs.size - 1) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(32.dp)) }
                }
            } else {
                // Tab 1: Setup/Add Bulbs
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(vertical = 16.dp)
                ) {
                    item {
                        SectionLabel(stringResource(Res.string.manual_add), Icons.Default.Add)
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = manualIp,
                                    onValueChange = { manualIp = it },
                                    label = { Text(stringResource(Res.string.ip_address)) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = CircleShape
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Button(
                                    onClick = { 
                                        haptic.clickFeedback()
                                        viewModel.addBulbByIp(manualIp)
                                        manualIp = ""
                                    },
                                    enabled = manualIp.isNotBlank() && !isDiscovering,
                                    shape = CircleShape
                                ) {
                                    if (isDiscovering && manualIp.isBlank()) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text(stringResource(Res.string.add))
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionLabel(stringResource(Res.string.discovered_bulbs), Icons.Default.Search)
                            TextButton(
                                onClick = { 
                                    haptic.mediumFeedback()
                                    viewModel.setupDiscovery() 
                                },
                                enabled = !isDiscovering
                            ) {
                                if (isDiscovering) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(stringResource(Res.string.scan_for_bulbs))
                            }
                        }
                    }

                    if (discoveredBulbs.isEmpty()) {
                        item {
                            Text(
                                text = if (isDiscovering) stringResource(Res.string.searching) else stringResource(Res.string.no_bulbs_discovered),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    } else {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                    discoveredBulbs.forEachIndexed { index, bulb ->
                                        SetupBulbItem(
                                            bulb = bulb,
                                            grouped = true,
                                            onAction = { pendingAddBulb = bulb },
                                            onFlash = { viewModel.flashBulb(bulb.ip) }
                                        )
                                        if (index < discoveredBulbs.size - 1) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(32.dp)) }
                }
            }
        }
    }

    // -- Dialogs --
    
    val renamingBulbMac by viewModel.renamingBulbMac.collectAsState()
    renamingBulbMac?.let { mac ->
        val bulb = bulbs.find { it.mac == mac }
        if (bulb != null) {
            RenameDialog(
                initialName = bulb.displayName,
                initialIconType = bulb.iconType,
                isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
                onConfirm = { newName, newIcon ->
                    viewModel.setBulbDetails(newName, newIcon)
                },
                onDismiss = {
                    viewModel.cancelRename()
                }
            )
        }
    }

    // Dialog for renaming/customizing when adding a new bulb
    pendingAddBulb?.let { bulb ->
        AddBulbDialog(
            initialName = bulb.alias.ifBlank { stringResource(Res.string.default_bulb_name) },
            initialIconType = bulb.iconType,
            onConfirm = { newName, newIcon ->
                viewModel.addBulbToMain(bulb.copy(alias = newName, iconType = newIcon))
                pendingAddBulb = null
            },
            onFlash = {
                viewModel.flashBulb(bulb.ip)
            },
            onDismiss = {
                pendingAddBulb = null
            }
        )
    }

    if (showReorderDialog) {
        val homeBulbs = physicalBulbs.filter { it.homeId == activeHomeId }
        val homeGroups = settings.groups.filter { it.homeId == activeHomeId }
        val allReorderItems = remember(homeBulbs, homeGroups, customOrder) {
            val combined = (homeGroups.map { WizBulb(ip = "", mac = it.id, alias = it.name, iconType = it.iconType) } + homeBulbs)
            if (customOrder.isEmpty()) {
                combined.sortedWith(
                    compareByDescending<WizBulb> { it.mac.startsWith("group_") }
                        .thenBy { it.displayName }
                )
            } else {
                val orderMap = customOrder.withIndex().associate { it.value to it.index }
                combined.sortedWith(
                    compareBy<WizBulb> { orderMap[it.mac] ?: Int.MAX_VALUE }
                        .thenByDescending { it.isOnline }
                        .thenBy { it.displayName }
                )
            }
        }

        ReorderDialog(
            items = allReorderItems,
            onConfirm = { newOrder ->
                viewModel.updateHomeOrder(activeHomeId, newOrder)
                showReorderDialog = false
            },
            onDismiss = { showReorderDialog = false }
        )
    }

    if (showCreateHomeDialog) {
        HomeDialog(
            title = stringResource(Res.string.create_home),
            initialName = "",
            initialBssid = "",
            initialSsid = "",
            isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
            onConfirm = { name, bssid, ssid ->
                viewModel.createHome(name, bssid, ssid)
                showCreateHomeDialog = false
            },
            onDismiss = { showCreateHomeDialog = false }
        )
    }

    editingHome?.let { home ->
        HomeDialog(
            title = stringResource(Res.string.rename_home),
            initialName = home.name,
            initialBssid = home.bssid ?: "",
            initialSsid = home.ssid ?: "",
            isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
            onConfirm = { name, bssid, ssid ->
                viewModel.renameHome(home.id, name)
                viewModel.updateHomeBssid(home.id, bssid)
                viewModel.updateHomeSsid(home.id, ssid)
                editingHome = null
            },
            onDismiss = { editingHome = null }
        )
    }

    deletingHome?.let { home ->
        val count = physicalBulbs.count { it.homeId == home.id }
        val moveHint = if (count > 0) stringResource(Res.string.move_bulbs_hint, count, stringResource(Res.string.my_home)) else ""
        OneUiAlertDialog(
            onDismissRequest = { deletingHome = null },
            title = stringResource(Res.string.delete_home),
            message = stringResource(Res.string.delete_home_confirm, home.name, moveHint),
            confirmText = stringResource(Res.string.delete),
            isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
            onConfirm = {
                viewModel.deleteHome(home.id)
                deletingHome = null
            },
            dismissText = stringResource(Res.string.cancel)
        )
    }

    movingBulb?.let { bulb ->
        val otherHomes = homes.filter { it.id != bulb.homeId }
        AlertDialog(
            onDismissRequest = { movingBulb = null },
            title = { Text(stringResource(Res.string.move_bulb_title, bulb.displayName)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(Res.string.select_home_hint), style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    otherHomes.forEach { home ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptic.clickFeedback()
                                    viewModel.moveBulbToHome(bulb.mac, home.id)
                                    movingBulb = null
                                },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Home, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(home.name, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                    if (otherHomes.isEmpty()) {
                        Text(
                            stringResource(Res.string.no_other_homes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { movingBulb = null }) {
                    Text(stringResource(Res.string.cancel))
                }
            }
        )
    }

    if (showCreateGroupDialog) {
        val homeBulbs = physicalBulbs.filter { it.homeId == activeHomeId }
        GroupDialog(
            bulbs = homeBulbs,
            isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
            onConfirm = { name, macs, icon ->
                viewModel.createGroup(name, macs, icon)
                showCreateGroupDialog = false
            },
            onDismiss = { showCreateGroupDialog = false }
        )
    }

    deletingGroupId?.let { groupId ->
        val group = settings.groups.find { it.id == groupId }
        if (group != null) {
            OneUiAlertDialog(
                onDismissRequest = { deletingGroupId = null },
                title = stringResource(Res.string.delete_group),
                message = stringResource(Res.string.delete_home_confirm, group.name, ""),
                confirmText = stringResource(Res.string.delete),
                isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
                onConfirm = {
                    viewModel.deleteGroup(groupId)
                    deletingGroupId = null
                },
                dismissText = stringResource(Res.string.cancel)
            )
        }
    }
}

@Composable
private fun SectionLabel(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun HomeCard(
    home: WizHome,
    isActive: Boolean,
    bulbCount: Int,
    onlineCount: Int,
    grouped: Boolean = false,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val baseModifier = Modifier
        .fillMaxWidth()
        .clickable(onClick = onSelect)

    if (grouped) {
        Box(
            modifier = baseModifier.background(
                if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                else Color.Transparent
            )
        ) {
            HomeCardContent(home, isActive, bulbCount, onlineCount, onEdit, onDelete)
        }
    } else {
        Card(
            modifier = baseModifier,
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isActive)
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                else
                    MaterialTheme.colorScheme.surfaceContainer
            ),
            border = if (isActive) androidx.compose.foundation.BorderStroke(
                1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            ) else null
        ) {
            HomeCardContent(home, isActive, bulbCount, onlineCount, onEdit, onDelete)
        }
    }
}

@Composable
private fun HomeCardContent(
    home: WizHome,
    isActive: Boolean,
    bulbCount: Int,
    onlineCount: Int,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Row(
        modifier = Modifier.padding(16.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    if (isActive) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                )
        )
        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = home.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(Res.string.bulbs_active, onlineCount, bulbCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (home.bssid != null || home.ssid != null) {
                Text(
                    text = stringResource(Res.string.auto_switch_format, listOfNotNull(home.ssid, home.bssid).joinToString(" / ")),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (isActive) {
            Text(
                text = stringResource(Res.string.home_active_status),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(end = 8.dp)
            )
        }

        IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Edit, contentDescription = stringResource(Res.string.rename), modifier = Modifier.size(18.dp))
        }

        onDelete?.let {
            IconButton(onClick = it, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(Res.string.delete),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ManagedBulbCard(
    bulb: WizBulb,
    homeName: String,
    grouped: Boolean = false,
    onRename: () -> Unit,
    onToggleHidden: () -> Unit,
    onForget: () -> Unit,
    onMoveHome: () -> Unit
) {
    val baseModifier = Modifier
        .fillMaxWidth()
        .alpha(if (bulb.isHidden) 0.6f else 1f)

    if (grouped) {
        Box(modifier = baseModifier) {
            ManagedBulbCardContent(bulb, homeName, onRename, onToggleHidden, onForget, onMoveHome)
        }
    } else {
        Card(
            modifier = baseModifier,
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        ) {
            ManagedBulbCardContent(bulb, homeName, onRename, onToggleHidden, onForget, onMoveHome)
        }
    }
}

@Composable
private fun ManagedBulbCardContent(
    bulb: WizBulb,
    homeName: String,
    onRename: () -> Unit,
    onToggleHidden: () -> Unit,
    onForget: () -> Unit,
    onMoveHome: () -> Unit
) {
    Row(
        modifier = Modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(
                    if (bulb.isOnline) Color(0xFF4CAF50)
                    else Color(0xFF9E9E9E)
                )
        )
        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bulb.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (bulb.isOnline) bulb.ip else stringResource(Res.string.bulb_offline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        IconButton(
            onClick = onRename,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                Icons.Default.Edit,
                contentDescription = stringResource(Res.string.rename_bulb),
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(
            onClick = onToggleHidden,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                if (bulb.isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = if (bulb.isHidden) stringResource(Res.string.unhide_bulb) else stringResource(Res.string.hide_bulb),
                modifier = Modifier.size(20.dp),
                tint = if (bulb.isHidden) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(
            onClick = onMoveHome,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                Icons.Default.SwapHoriz,
                contentDescription = stringResource(Res.string.move_to_home),
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }

        IconButton(
            onClick = onForget,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                Icons.Default.Delete,
                contentDescription = stringResource(Res.string.forget_bulb),
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun HomeDialog(
    title: String,
    initialName: String,
    initialBssid: String,
    initialSsid: String,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (String, String?, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var bssid by remember { mutableStateOf(initialBssid) }
    var ssid by remember { mutableStateOf(initialSsid) }
    val wifiManager = remember { WifiManager() }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = title,
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.home_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                
                OutlinedTextField(
                    value = ssid,
                    onValueChange = { ssid = it },
                    label = { Text(stringResource(Res.string.wifi_ssid_label)) },
                    placeholder = { Text(stringResource(Res.string.wifi_ssid_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = {
                            haptic.clickFeedback()
                            val current = wifiManager.getCurrentSSID()
                            if (current != null) {
                                ssid = current
                                if (name.isBlank()) name = current
                            }
                        }) {
                            Icon(Icons.Default.Wifi, contentDescription = null)
                        }
                    }
                )

                OutlinedTextField(
                    value = bssid,
                    onValueChange = { bssid = it },
                    label = { Text(stringResource(Res.string.wifi_bssid_label)) },
                    placeholder = { Text(stringResource(Res.string.wifi_bssid_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = {
                            haptic.clickFeedback()
                            val current = wifiManager.getCurrentBSSID()
                            if (current != null) bssid = current
                        }) {
                            Icon(Icons.Default.Router, contentDescription = null)
                        }
                    }
                )
                
                if (bssid.isNotBlank() || ssid.isNotBlank()) {
                    Text(
                        stringResource(Res.string.wifi_auto_switch_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { 
                    if (name.isNotBlank()) {
                        onConfirm(name.trim(), bssid.trim().ifBlank { null }, ssid.trim().ifBlank { null }) 
                    }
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

@Composable
private fun GroupCard(
    group: com.rtapps.bulbous.model.BulbGroup,
    grouped: Boolean = false,
    onDelete: () -> Unit
) {
    if (grouped) {
        Box(modifier = Modifier.fillMaxWidth()) {
            GroupCardContent(group, onDelete)
        }
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        ) {
            GroupCardContent(group, onDelete)
        }
    }
}

@Composable
private fun GroupCardContent(
    group: com.rtapps.bulbous.model.BulbGroup,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.padding(16.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = group.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(Res.string.group_bulb_count, group.bulbMacs.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
            Icon(
                Icons.Default.Delete,
                contentDescription = stringResource(Res.string.delete),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun GroupDialog(
    bulbs: List<WizBulb>,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (String, List<String>, BulbIconType) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    val selectedBulbMacs = remember { mutableStateListOf<String>() }
    var selectedIcon by remember { mutableStateOf(BulbIconType.CEILING) }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.new_group),
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.group_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    stringResource(Res.string.select_bulbs),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 160.dp)
                ) {
                    if (bulbs.isEmpty()) {
                        Text(
                            stringResource(Res.string.no_bulbs_in_home),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(bulbs) { bulb ->
                                val isChecked = selectedBulbMacs.contains(bulb.mac)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            haptic.clickFeedback()
                                            if (isChecked) selectedBulbMacs.remove(bulb.mac)
                                            else selectedBulbMacs.add(bulb.mac)
                                        }
                                        .padding(vertical = 4.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = {
                                            haptic.clickFeedback()
                                            if (isChecked) selectedBulbMacs.remove(bulb.mac)
                                            else selectedBulbMacs.add(bulb.mac)
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(bulb.displayName, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                Text(
                    stringResource(Res.string.icon_selection_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GroupIconOption(BulbIconType.STANDARD, selectedIcon == BulbIconType.STANDARD) { selectedIcon = it }
                            GroupIconOption(BulbIconType.CEILING, selectedIcon == BulbIconType.CEILING) { selectedIcon = it }
                            GroupIconOption(BulbIconType.FLOOR, selectedIcon == BulbIconType.FLOOR) { selectedIcon = it }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GroupIconOption(BulbIconType.DESK, selectedIcon == BulbIconType.DESK) { selectedIcon = it }
                            GroupIconOption(BulbIconType.WALL, selectedIcon == BulbIconType.WALL) { selectedIcon = it }
                            GroupIconOption(BulbIconType.STRIP, selectedIcon == BulbIconType.STRIP) { selectedIcon = it }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptic.clickFeedback()
                    onConfirm(name.trim(), selectedBulbMacs.toList(), selectedIcon)
                },
                modifier = Modifier.fillMaxSize(),
                enabled = name.isNotBlank() && selectedBulbMacs.isNotEmpty()
            ) {
                Text(stringResource(Res.string.save), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                haptic.clickFeedback()
                onDismiss()
            }, modifier = Modifier.fillMaxSize()) {
                Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun GroupIconOption(
    iconType: BulbIconType,
    isSelected: Boolean,
    onClick: (BulbIconType) -> Unit
) {
    val backgroundColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer 
                         else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val iconTint = if (isSelected) MaterialTheme.colorScheme.primary 
                  else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary 
                     else Color.Transparent

    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .border(2.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable { 
                haptic.lightFeedback()
                onClick(iconType) 
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = getGroupIconPainter(iconType),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun getGroupIconPainter(iconType: BulbIconType) = when (iconType) {
    BulbIconType.STANDARD -> painterResource(Res.drawable.ic_bulb_standard)
    BulbIconType.CEILING -> painterResource(Res.drawable.ic_bulb_ceiling)
    BulbIconType.FLOOR -> painterResource(Res.drawable.ic_bulb_floor)
    BulbIconType.DESK -> painterResource(Res.drawable.ic_bulb_desk)
    BulbIconType.WALL -> painterResource(Res.drawable.ic_bulb_wall)
    BulbIconType.STRIP -> painterResource(Res.drawable.ic_bulb_strip)
}

@Composable
private fun SetupBulbItem(
    bulb: WizBulb,
    grouped: Boolean = false,
    onAction: () -> Unit,
    onFlash: () -> Unit
) {
    if (grouped) {
        Box(modifier = Modifier.fillMaxWidth()) {
            SetupBulbItemContent(bulb, onAction, onFlash)
        }
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            SetupBulbItemContent(bulb, onAction, onFlash)
        }
    }
}

@Composable
private fun SetupBulbItemContent(
    bulb: WizBulb,
    onAction: () -> Unit,
    onFlash: () -> Unit
) {
    Row(
        modifier = Modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bulb.alias.ifBlank { stringResource(Res.string.default_bulb_name) },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "${bulb.ip} • ${bulb.mac}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
        
        Spacer(modifier = Modifier.width(8.dp))
        
        Button(
            onClick = { 
                haptic.clickFeedback()
                onAction() 
            },
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(stringResource(Res.string.add))
        }
    }
}

@Composable
fun AddBulbDialog(
    initialName: String,
    initialIconType: BulbIconType = BulbIconType.STANDARD,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (String, BulbIconType) -> Unit,
    onFlash: () -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedIcon by remember { mutableStateOf(initialIconType) }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.add_bulb),
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(
                    onClick = {
                        haptic.clickFeedback()
                        onFlash()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(Res.string.flash_bulb))
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.bulb_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    stringResource(Res.string.icon_selection_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GroupIconOption(BulbIconType.STANDARD, selectedIcon == BulbIconType.STANDARD) { selectedIcon = it }
                            GroupIconOption(BulbIconType.CEILING, selectedIcon == BulbIconType.CEILING) { selectedIcon = it }
                            GroupIconOption(BulbIconType.FLOOR, selectedIcon == BulbIconType.FLOOR) { selectedIcon = it }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GroupIconOption(BulbIconType.DESK, selectedIcon == BulbIconType.DESK) { selectedIcon = it }
                            GroupIconOption(BulbIconType.WALL, selectedIcon == BulbIconType.WALL) { selectedIcon = it }
                            GroupIconOption(BulbIconType.STRIP, selectedIcon == BulbIconType.STRIP) { selectedIcon = it }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptic.clickFeedback()
                    onConfirm(name.trim(), selectedIcon)
                },
                modifier = Modifier.fillMaxSize(),
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(Res.string.add), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                haptic.clickFeedback()
                onDismiss()
            }, modifier = Modifier.fillMaxSize()) {
                Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
fun ReorderDialog(
    items: List<WizBulb>,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val mutableItems = remember { mutableStateListOf<WizBulb>().apply { addAll(items) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(Res.string.reorder_bulbs),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
            ) {
                if (mutableItems.isEmpty()) {
                    Text(
                        stringResource(Res.string.no_bulbs_found_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(mutableItems) { index, item ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = getGroupIconPainter(item.iconType),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1
                                    )
                                    
                                    IconButton(
                                        onClick = {
                                            haptic.clickFeedback()
                                            val current = mutableItems.removeAt(index)
                                            mutableItems.add(index - 1, current)
                                        },
                                        enabled = index > 0,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    
                                    IconButton(
                                        onClick = {
                                            haptic.clickFeedback()
                                            val current = mutableItems.removeAt(index)
                                            mutableItems.add(index + 1, current)
                                        },
                                        enabled = index < mutableItems.size - 1,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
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
                    onConfirm(mutableItems.map { it.mac })
                },
                modifier = Modifier.fillMaxSize()
            ) {
                Text(stringResource(Res.string.save_order), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                haptic.clickFeedback()
                onDismiss()
            }, modifier = Modifier.fillMaxSize()) {
                Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun OneUiSegmentedTabRow(
    selectedTabIndex: Int,
    tabs: List<String>,
    onTabSelected: (Int) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val containerBg = if (isDark) Color(0xFF2A2A2A) else Color(0xFFEBEBEB)
    val activePillBg = MaterialTheme.colorScheme.primary
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .height(52.dp)
            .clip(CircleShape)
            .background(containerBg)
            .padding(4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxSize()
        ) {
            tabs.forEachIndexed { index, title ->
                val isSelected = selectedTabIndex == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(if (isSelected) activePillBg else Color.Transparent)
                        .clickable {
                            haptic.clickFeedback()
                            onTabSelected(index)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        ),
                        color = if (isSelected) Color.White else if (isDark) Color.White.copy(alpha = 0.6f) else Color.Black.copy(alpha = 0.6f)
                    )
                }
            }
        }
    }
}
