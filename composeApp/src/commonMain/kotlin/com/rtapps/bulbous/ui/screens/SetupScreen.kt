package com.rtapps.bulbous.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    viewModel: BulbViewModel,
    onBack: () -> Unit
) {
    val bulbs by viewModel.bulbs.collectAsState()
    val discoveredBulbs by viewModel.discoveredSetupBulbs.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    
    var manualIp by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.setup_bulbs)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            // My Bulbs Section
            item {
                SectionHeader(stringResource(Res.string.my_bulbs), Icons.Default.Lightbulb)
            }
            
            if (bulbs.isEmpty()) {
                item {
                    Text(
                        text = stringResource(Res.string.no_bulbs_added),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                items(bulbs, key = { it.mac }) { bulb ->
                    SetupBulbItem(
                        bulb = bulb,
                        isAdded = true,
                        onAction = { viewModel.removeBulbFromMain(bulb.mac) }
                    )
                }
            }

            // Manual Add Section
            item {
                Spacer(modifier = Modifier.height(8.dp))
                SectionHeader(stringResource(Res.string.manual_add), Icons.Default.Add)
            }
            
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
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
                            shape = RoundedCornerShape(8.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = { 
                                haptic.clickFeedback()
                                viewModel.addBulbByIp(manualIp)
                                manualIp = ""
                            },
                            enabled = manualIp.isNotBlank() && !isDiscovering,
                            shape = RoundedCornerShape(8.dp)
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

            // Discovery Section
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(stringResource(Res.string.discovered_bulbs), Icons.Default.Search)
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
                items(discoveredBulbs, key = { it.mac }) { bulb ->
                    SetupBulbItem(
                        bulb = bulb,
                        isAdded = false,
                        onAction = { viewModel.addBulbToMain(bulb) }
                    )
                }
            }
            
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun SectionHeader(title: String, icon: ImageVector) {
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
private fun SetupBulbItem(
    bulb: WizBulb,
    isAdded: Boolean,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isAdded) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface
        )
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
                    text = "${bulb.ip} â€¢ ${bulb.mac}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            IconButton(
                onClick = { 
                    haptic.clickFeedback()
                    onAction() 
                },
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = if (isAdded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = if (isAdded) Icons.Default.Delete else Icons.Default.Add,
                    contentDescription = null
                )
            }
        }
    }
}



