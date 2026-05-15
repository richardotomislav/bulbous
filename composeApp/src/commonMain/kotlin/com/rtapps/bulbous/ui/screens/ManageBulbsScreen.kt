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
import com.rtapps.bulbous.viewmodel.BulbViewModel
import com.rtapps.bulbous.ui.components.RenameDialog
import com.rtapps.bulbous.network.WifiManager
import androidx.compose.ui.input.nestedscroll.nestedScroll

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
    val settings by viewModel.repository.settings.collectAsState()
    val activeHomeId = settings.activeHomeId
    val homes = settings.homes

    var showCreateHomeDialog by remember { mutableStateOf(false) }
    var editingHome by remember { mutableStateOf<WizHome?>(null) }
    var deletingHome by remember { mutableStateOf<WizHome?>(null) }
    var movingBulb by remember { mutableStateOf<WizBulb?>(null) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { 
                    Text(
                        text = "Manage",
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = { haptic.clickFeedback(); onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                            "Auto-switch home via Wi-Fi",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Automatically switch active home when connecting to a known Wi-Fi BSSID.",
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
                    SectionLabel("Homes", Icons.Default.Home)
                    TextButton(onClick = {
                        haptic.clickFeedback()
                        showCreateHomeDialog = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Home")
                    }
                }
            }

            items(homes, key = { it.id }) { home ->
                val isActive = home.id == activeHomeId
                val bulbCount = bulbs.count { it.homeId == home.id }
                val onlineCount = bulbs.count { it.homeId == home.id && it.isOnline }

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

            // -- Bulbs Section --
            item {
                Spacer(modifier = Modifier.height(8.dp))
                SectionLabel("All Bulbs", Icons.Default.Lightbulb)
            }

            if (bulbs.isEmpty()) {
                item {
                    Text(
                        text = "No bulbs found. Go to Setup to discover bulbs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                items(
                    items = bulbs.sortedWith(
                        compareByDescending<WizBulb> { it.isOnline }
                            .thenBy { it.homeId }
                            .thenBy { it.displayName }
                    ),
                    key = { it.mac }
                ) { bulb ->
                    val homeName = homes.find { it.id == bulb.homeId }?.name ?: "Unknown"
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
                onConfirm = { newName ->
                    viewModel.setNewName(newName)
                },
                onDismiss = {
                    viewModel.cancelRename()
                }
            )
        }
    }

    if (showCreateHomeDialog) {
        HomeDialog(
            title = "Create Home",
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
            title = "Rename Home",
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
            title = { Text("Delete Home") },
            text = {
                val count = bulbs.count { it.homeId == home.id }
                Text("Delete \"${home.name}\"? ${if (count > 0) "$count bulb(s) will be moved to \"My Home\"." else ""}")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteHome(home.id)
                    deletingHome = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingHome = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    movingBulb?.let { bulb ->
        val otherHomes = homes.filter { it.id != bulb.homeId }
        AlertDialog(
            onDismissRequest = { movingBulb = null },
            title = { Text("Move \"${bulb.displayName}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Select a home:", style = MaterialTheme.typography.bodyMedium)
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
                            "No other homes available. Create a new home first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { movingBulb = null }) {
                    Text("Cancel")
                }
            }
        )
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
                    text = "$onlineCount/$bulbCount bulb(s) online",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (home.bssid != null || home.ssid != null) {
                    Text(
                        text = "Auto-switch: ${listOfNotNull(home.ssid, home.bssid).joinToString(" / ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (isActive) {
                Text(
                    text = "Active",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Edit, contentDescription = "Rename", modifier = Modifier.size(18.dp))
            }

            onDelete?.let {
                IconButton(onClick = it, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete",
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
                        text = if (bulb.isOnline) bulb.ip else "Offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = " -- ",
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
                    contentDescription = "Rename bulb",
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
                    contentDescription = "Move to another home",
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
                    contentDescription = "Forget bulb",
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
                    label = { Text("Home name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                
                OutlinedTextField(
                    value = ssid,
                    onValueChange = { ssid = it },
                    label = { Text("Wi-Fi Name / SSID (Optional)") },
                    placeholder = { Text("Home Network") },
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
                            Icon(Icons.Default.Wifi, contentDescription = "Get current Wi-Fi name")
                        }
                    }
                )

                OutlinedTextField(
                    value = bssid,
                    onValueChange = { bssid = it },
                    label = { Text("Wi-Fi BSSID (Optional)") },
                    placeholder = { Text("00:00:00:00:00:00") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = {
                            haptic.clickFeedback()
                            val current = wifiManager.getCurrentBSSID()
                            if (current != null) bssid = current
                        }) {
                            Icon(Icons.Default.Router, contentDescription = "Get current BSSID")
                        }
                    }
                )
                
                if (bssid.isNotBlank() || ssid.isNotBlank()) {
                    Text(
                        "App will switch to this home when this Wi-Fi is detected.",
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
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
