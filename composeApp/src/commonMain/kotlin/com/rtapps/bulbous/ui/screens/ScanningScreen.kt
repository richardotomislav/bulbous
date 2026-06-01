package com.rtapps.bulbous.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Lightbulb
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.ui.components.RenameDialog
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

@Composable
fun ScanningScreen(
    viewModel: BulbViewModel,
    onComplete: () -> Unit
) {
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val logs by viewModel.discoveryLogs.collectAsState()
    val currentIp by viewModel.currentScanningIp.collectAsState()
    val bulbs by viewModel.discoveredSetupBulbs.collectAsState()
    val settings by viewModel.repository.settings.collectAsState()

    val listState = rememberLazyListState()

    // Start discovery when entering the screen
    LaunchedEffect(Unit) {
        viewModel.startDeepScan()
    }

    // Auto-scroll logs to bottom
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.size - 1)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(Res.string.discovery_progress),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isDiscovering && currentIp != null)
                    stringResource(Res.string.scanning_with_ip, currentIp!!)
                else if (isDiscovering)
                    stringResource(Res.string.scanning_network)
                else
                    stringResource(Res.string.discovery_complete),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Progress Indicator
            Box(
                modifier = Modifier.size(80.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isDiscovering) {
                    CircularProgressIndicator(
                        modifier = Modifier.fillMaxSize(),
                        strokeWidth = 6.dp
                    )
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Log Terminal or Discovered Bulb List
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(12.dp)
            ) {
                if (isDiscovering) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(logs) { log ->
                            Text(
                                text = log,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                } else {
                    // Show discovered bulbs list so the user can rename/flash them before finishing
                    if (bulbs.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(Res.string.no_bulbs_discovered),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        var renamingBulb by remember { mutableStateOf<WizBulb?>(null) }
                        
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(bulbs, key = { it.mac }) { bulb ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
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
                                                viewModel.flashBulb(bulb.ip)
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
                                                renamingBulb = bulb
                                            },
                                            shape = CircleShape
                                        ) {
                                            Text(stringResource(Res.string.rename))
                                        }
                                    }
                                }
                            }
                        }

                        renamingBulb?.let { bulb ->
                            RenameDialog(
                                initialName = bulb.alias.ifBlank { bulb.displayName },
                                initialIconType = bulb.iconType,
                                isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
                                onConfirm = { newName, iconType ->
                                    viewModel.renameSetupBulb(bulb.mac, newName, iconType)
                                    renamingBulb = null
                                },
                                onDismiss = { renamingBulb = null }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(Res.string.bulbs_found_count, bulbs.size.toString()),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    haptic.clickFeedback()
                    onComplete()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                enabled = !isDiscovering || bulbs.isNotEmpty(), // Allow finishing if bulbs found or scan done
                shape = CircleShape
            ) {
                Text(
                    text = if (isDiscovering) stringResource(Res.string.finish) else stringResource(Res.string.continue_to_app),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (isDiscovering) {
                TextButton(
                    onClick = onComplete,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(stringResource(Res.string.skip_onboarding))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}



