package com.rtapps.bulbous.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.ui.components.RenameDialog
import com.rtapps.bulbous.ui.components.SquircleIconBox
import com.rtapps.bulbous.ui.components.SquircleIconBoxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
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
    var showDebugLog by remember { mutableStateOf(false) }

    // Start discovery when entering the screen
    LaunchedEffect(Unit) {
        viewModel.startDeepScan()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .padding(Spacing.LG)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(Res.string.discovery_progress),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(Spacing.XS))

                Text(
                    text = if (isDiscovering && currentIp != null)
                        stringResource(Res.string.scanning_with_ip, currentIp!!)
                    else if (isDiscovering)
                        stringResource(Res.string.scanning_network)
                    else
                        stringResource(Res.string.discovery_complete),
                    style = MaterialTheme.typography.bodyMedium,
                    color = BulbousTheme.colors.ink2,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(Spacing.SM))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                ) {
                    if (isDiscovering) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(BulbousShapes.pill),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.LG)
            ) {
                if (isDiscovering) {
                    if (showDebugLog && logs.isNotEmpty()) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = Spacing.SM),
                            shape = BulbousShapes.card,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f)
                            )
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 120.dp)
                                    .padding(Spacing.SM)
                            ) {
                                items(logs) { log ->
                                    Text(
                                        text = log,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BulbousTheme.colors.ink3,
                                        modifier = Modifier.padding(vertical = Spacing.Hairline)
                                    )
                                }
                            }
                        }

                        TextButton(
                            onClick = { showDebugLog = false },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = stringResource(Res.string.show_debug_details),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        TextButton(
                            onClick = { showDebugLog = true },
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(vertical = Spacing.MD)
                        ) {
                            Text(
                                text = stringResource(Res.string.show_debug_details),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else {
                    if (bulbs.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(Res.string.no_bulbs_discovered),
                                style = MaterialTheme.typography.bodyLarge,
                                color = BulbousTheme.colors.ink2,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        var renamingBulb by remember { mutableStateOf<WizBulb?>(null) }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = Spacing.SM),
                            verticalArrangement = Arrangement.spacedBy(Spacing.XS)
                        ) {
                            items(bulbs, key = { it.mac }) { bulb ->
                                AnimatedVisibility(
                                    visible = true,
                                    enter = slideInVertically() + fadeIn(),
                                    exit = slideOutVertically() + fadeOut()
                                ) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = BulbousShapes.card,
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(Spacing.SM),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(Spacing.SM)
                                        ) {
                                            SquircleIconBox(
                                                size = SquircleIconBoxSize.Medium,
                                                containerColor = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Lightbulb,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(24.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = bulb.alias.ifBlank { stringResource(Res.string.default_bulb_name) },
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = bulb.ip,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = BulbousTheme.colors.ink2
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

                                            Button(
                                                onClick = {
                                                    haptic.clickFeedback()
                                                    renamingBulb = bulb
                                                },
                                                shape = BulbousShapes.pill,
                                                contentPadding = PaddingValues(horizontal = Spacing.MD)
                                            ) {
                                                Text(stringResource(Res.string.rename))
                                            }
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

            Column(
                modifier = Modifier
                    .padding(Spacing.LG)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(Res.string.bulbs_found_count, bulbs.size.toString()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(Spacing.LG))

                Button(
                    onClick = {
                        haptic.clickFeedback()
                        onComplete()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = !isDiscovering || bulbs.isNotEmpty(),
                    shape = BulbousShapes.pill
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
                        modifier = Modifier.padding(top = Spacing.XS)
                    ) {
                        Text(stringResource(Res.string.skip_onboarding))
                    }
                }
            }
        }
    }
}



