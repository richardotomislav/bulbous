package com.rtapps.bulbous.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.rtapps.bulbous.network.WifiManager
import androidx.compose.ui.input.nestedscroll.nestedScroll
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.foundation.border
import bulbous.composeapp.generated.resources.*

/**
 * Screen for managing bulbs and homes.
 * Allows users to:
 * - View all known bulbs (online and offline)
 * - Forget/remove individual bulbs
 * - Create, rename, and delete homes
 * - Move bulbs between homes
 * - Switch the active home
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageBulbsScreen(
    viewModel: BulbViewModel,
    onBack: () -> Unit
) {
    val bulbs by viewModel.bulbs.collectAsState()
    val physicalBulbs = remember(bulbs) { bulbs.filter { !it.mac.startsWith("group_") } }
    val settings by viewModel.repository.settings.collectAsState()
    val activeHomeId = settings.activeHomeId
    val homes = settings.homes

    var showCreateHomeDialog by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var editingHome by remember { mutableStateOf<WizHome?>(null) }
    var deletingHome by remember { mutableStateOf<WizHome?>(null) }
    var deletingGroupId by remember { mutableStateOf<String?>(null) }
    var movingBulb by remember { mutableStateOf<WizBulb?>(null) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { 
                    Text(
                        text = stringResource(Res.string.manage_title),
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = { haptic.clickFeedback(); onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            // One UI Content area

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

            items(homes, key = { it.id }) { home ->
                val isActive = home.id == activeHomeId
                val bulbCount = physicalBulbs.count { it.homeId == home.id }
                val onlineCount = physicalBulbs.count { it.homeId == home.id && it.isOnline }

                HomeCard(
                    home = home,
                    isActive = isActive,
                    bulbCount = bulbCount,
                    onlineCount = onlineCount,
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
            }

            // -- Groups Section --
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
                items(homeGroups, key = { it.id }) { group ->
                    GroupCard(
                        group = group,
                        onDelete = {
                            haptic.mediumFeedback()
                            deletingGroupId = group.id
                        }
                    )
                }
            }

            // -- Bulbs Section --
            item {
                Spacer(modifier = Modifier.height(8.dp))
                SectionLabel(stringResource(Res.string.all_bulbs), Icons.Default.Lightbulb)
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
                items(
                    items = physicalBulbs.sortedWith(
                        compareByDescending<WizBulb> { it.isOnline }
                            .thenBy { it.homeId }
                            .thenBy { it.displayName }
                    ),
                    key = { it.mac }
                ) { bulb ->
                    val homeName = homes.find { it.id == bulb.homeId }?.name ?: stringResource(Res.string.unknown)
                    ManagedBulbCard(
                        bulb = bulb,
                        homeName = homeName,
                        onRename = {
                            haptic.lightFeedback()
                            viewModel.requestRename(bulb.mac)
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
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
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
                onConfirm = { newName, newIcon ->
                    viewModel.setBulbDetails(newName, newIcon)
                },
                onDismiss = {
                    viewModel.cancelRename()
                }
            )
        }
    }

    if (showCreateHomeDialog) {
        HomeDialog(
            title = stringResource(Res.string.create_home),
            initialName = "",
            initialBssid = "",
            initialSsid = "",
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
        AlertDialog(
            onDismissRequest = { deletingHome = null },
            title = { Text(stringResource(Res.string.delete_home)) },
            text = {
                val count = physicalBulbs.count { it.homeId == home.id }
                val moveHint = if (count > 0) stringResource(Res.string.move_bulbs_hint, count, stringResource(Res.string.my_home)) else ""
                Text(stringResource(Res.string.delete_home_confirm, home.name, moveHint))
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteHome(home.id)
                    deletingHome = null
                }) {
                    Text(stringResource(Res.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingHome = null }) {
                    Text(stringResource(Res.string.cancel))
                }
            }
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
            AlertDialog(
                onDismissRequest = { deletingGroupId = null },
                title = { Text(stringResource(Res.string.delete_group)) },
                text = {
                    Text(stringResource(Res.string.delete_home_confirm, group.name, ""))
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.deleteGroup(groupId)
                        deletingGroupId = null
                    }) {
                        Text(stringResource(Res.string.delete), color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deletingGroupId = null }) {
                        Text(stringResource(Res.string.cancel))
                    }
                }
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
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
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
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Active indicator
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
}

@Composable
private fun ManagedBulbCard(
    bulb: WizBulb,
    homeName: String,
    onRename: () -> Unit,
    onForget: () -> Unit,
    onMoveHome: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Online status indicator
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
}

@Composable
private fun HomeDialog(
    title: String,
    initialName: String,
    initialBssid: String,
    initialSsid: String,
    onConfirm: (String, String?, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var bssid by remember { mutableStateOf(initialBssid) }
    var ssid by remember { mutableStateOf(initialSsid) }
    val wifiManager = remember<WifiManager> { WifiManager() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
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
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(Res.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.cancel))
            }
        }
    )
}

@Composable
private fun GroupCard(
    group: com.rtapps.bulbous.model.BulbGroup,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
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
}

@Composable
private fun GroupDialog(
    bulbs: List<WizBulb>,
    onConfirm: (String, List<String>, BulbIconType) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    val selectedBulbMacs = remember { mutableStateListOf<String>() }
    var selectedIcon by remember { mutableStateOf(BulbIconType.CEILING) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(Res.string.new_group),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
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
                enabled = name.isNotBlank() && selectedBulbMacs.isNotEmpty()
            ) {
                Text(stringResource(Res.string.save), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                haptic.clickFeedback()
                onDismiss()
            }) {
                Text(stringResource(Res.string.cancel))
            }
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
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
