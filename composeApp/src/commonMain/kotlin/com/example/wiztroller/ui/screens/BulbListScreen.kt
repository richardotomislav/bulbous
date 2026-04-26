package com.example.wiztroller.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.Palette
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.example.wiztroller.haptic
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.wiztroller.model.WizBulb
import com.example.wiztroller.model.WizConstants
import com.example.wiztroller.model.WizScene
import com.example.wiztroller.ui.components.BulbCard
import com.example.wiztroller.ui.components.ColorWheel
import com.example.wiztroller.ui.theme.WizTrollerTheme
import com.example.wiztroller.twoStepToggle
import com.example.wiztroller.exportLogs
import com.example.wiztroller.viewmodel.BulbViewModel
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction

/**
 * Main screen showing all discovered WiZ bulbs.
 * Features global controls at the top (toggle all, brightness, color temperature),
 * a separator, and per-bulb cards below.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulbListScreen(
    viewModel: BulbViewModel,
    onBulbClick: (WizBulb) -> Unit
) {
    val bulbs by viewModel.bulbs.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val isInitializing by viewModel.isInitializing.collectAsState()
    val error by viewModel.error.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()

    // Show error as snackbar
    LaunchedEffect(error) {
        error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    // Auto-discover on first launch, only after initialization
    LaunchedEffect(isInitializing) {
        if (!isInitializing && bulbs.isEmpty()) {
            viewModel.discover()
        }
    }

    // Local state for global sliders
    var globalBrightness by remember { mutableIntStateOf(100) }
    var globalTemp by remember { mutableIntStateOf(4000) }
    var showGlobalColorPicker by remember { mutableStateOf(false) }
    var globalColor by remember { mutableStateOf(Color(0xFFFFC107)) }

    // Update global sliders when bulbs change
    LaunchedEffect(bulbs) {
        val onBulbs = bulbs.filter { it.state }
        if (onBulbs.isNotEmpty()) {
            globalBrightness = onBulbs.map { it.dimming }.average().toInt().coerceIn(
                WizConstants.MIN_DIMMING,
                WizConstants.MAX_DIMMING
            )
            globalTemp = onBulbs.mapNotNull { it.temp }.average().toInt().coerceIn(
                2700,
                6500
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "WiZ Controller",
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                actions = {
                    var expanded by remember { mutableStateOf(false) }
                    IconButton(onClick = { expanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Menu")
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Export Logs") },
                            onClick = {
                                expanded = false
                                coroutineScope.launch {
                                    val logs = viewModel.getLogsForExport()
                                    exportLogs(logs)
                                    // Removed clipboard logic as we now export
                                }
                            }
                        )
                    }
                    IconButton(
                        onClick = { haptic.clickFeedback()
                        viewModel.discover() },
                        enabled = !isDiscovering
                    ) {
                        if (isDiscovering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { 
                    haptic.clickFeedback()
                    viewModel.discover() 
                },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null
                    )
                },
                text = { Text("Discover") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (bulbs.isEmpty() && !isDiscovering) {
                // Empty state
                EmptyState()
            } else if (bulbs.isEmpty() && isDiscovering) {
                // Discovering state
                DiscoveringState()
            } else {
                // Main content with global controls + bulb list
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 88.dp // space for FAB
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // ── GLOBAL CONTROLS ────────────────────────────────────
                    if (bulbs.isNotEmpty()) {
                        item {
                            GlobalControlsCard(
                                bulbs = bulbs,
                                globalBrightness = globalBrightness,
                                onGlobalBrightnessChange = { value ->
                                    globalBrightness = value
                                    viewModel.setGlobalBrightness(value)
                                },
                                globalTemp = globalTemp,
                                onGlobalTempChange = { value ->
                                    globalTemp = value
                                    viewModel.setGlobalTemperature(value)
                                },
                                onGlobalToggleAll = { 
                                    viewModel.toggleAll() 
                                },
                                onGlobalColorClick = { 
                                    haptic.clickFeedback()
                                    showGlobalColorPicker = true 
                                }
                            )
                        }

                        item {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                            )
                        }
                    }

                    // ── INDIVIDUAL BULB CARDS ──────────────────────────────
                    itemsIndexed(
                        items = bulbs,
                        key = { _, bulb -> bulb.mac }
                    ) { index, bulb ->
                        AnimatedVisibility(
                            visible = true,
                            enter = slideInVertically(
                                initialOffsetY = { it },
                                animationSpec = tween(
                                    durationMillis = 300,
                                    delayMillis = index * 50
                                )
                            ) + fadeIn(
                                animationSpec = tween(
                                    durationMillis = 300,
                                    delayMillis = index * 50
                                )
                            )
                        ) {
                            BulbCard(
                                bulb = bulb,
                                onToggle = { viewModel.toggle(bulb.mac) },
                                onClick = { onBulbClick(bulb) },
                                onBrightnessChange = { viewModel.setBrightness(bulb.mac, it) },
                                onRename = { mac -> viewModel.requestRename(mac) }
                            )
                        }
                    }
                }
            }

            // Global color picker dialog/hash overlay
            if (showGlobalColorPicker) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.8f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainer,
                                RoundedCornerShape(20.dp)
                            )
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Global Color",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        ColorWheel(
                            selectedColor = globalColor,
                            onColorSelected = { r, g, b ->
                                globalColor = Color(r, g, b)
                                viewModel.setGlobalColor(r, g, b)
                            },
                            modifier = Modifier.size(280.dp)
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = { 
                                haptic.clickFeedback()
                                showGlobalColorPicker = false 
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }
    // Rename bulb dialog
    val renamingBulbMac by viewModel.renamingBulbMac.collectAsState()
    var renameDialogValue by remember { mutableStateOf("") }
    
    renamingBulbMac?.let { mac ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelRename() },
            title = { Text("Rename Bulb") },
            text = {
                OutlinedTextField(
                    value = renameDialogValue,
                    onValueChange = { renameDialogValue = it },
                    label = { Text("New name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setNewName(renameDialogValue)
                    renameDialogValue = ""
                }) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { haptic.lightFeedback()
                viewModel.cancelRename() }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun GlobalControlsCard(
    bulbs: List<WizBulb>,
    globalBrightness: Int,
    onGlobalBrightnessChange: (Int) -> Unit,
    globalTemp: Int,
    onGlobalTempChange: (Int) -> Unit,
    onGlobalToggleAll: () -> Unit,
    onGlobalColorClick: () -> Unit
) {
    val onBulbsCount = bulbs.count { it.state }
    val totalBulbs = bulbs.size
    val anyOn = onBulbsCount > 0

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Global Controls",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$onBulbsCount/$totalBulbs bulbs active",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Power toggle row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Global toggle all button
                val globalToggleInteractionSource = remember { MutableInteractionSource() }
                LaunchedEffect(globalToggleInteractionSource) {
                    globalToggleInteractionSource.interactions.collect { interaction ->
                        when (interaction) {
                            is PressInteraction.Press -> haptic.mediumFeedback()
                            is PressInteraction.Release -> haptic.lightFeedback()
                            is PressInteraction.Cancel -> haptic.lightFeedback()
                        }
                    }
                }
                
                Button(
                    onClick = onGlobalToggleAll,
                    interactionSource = globalToggleInteractionSource,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (anyOn) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = if (anyOn) "Turn all off" else "Turn all on"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (anyOn) "All Off" else "All On",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                // Global color button (only for RGB bulbs)
                val hasRgbBulbs = bulbs.any { it.supportsRgb }
                if (hasRgbBulbs) {
                    Button(
                        onClick = onGlobalColorClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .weight(0.5f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = "Set global color"
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Color",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Brightness slider
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Global Brightness",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${globalBrightness}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                 Slider(
                     value = globalBrightness.toFloat(),
                     onValueChange =  { value -> 
                         val newValue = value.toInt()
                         if (globalBrightness != newValue) haptic.lightFeedback()
                         onGlobalBrightnessChange(newValue) 
                     } ,
                     valueRange = WizConstants.MIN_DIMMING.toFloat()..WizConstants.MAX_DIMMING.toFloat(),
                     steps = 89, // 89 steps for smooth 1% increments (90 segments)
                     colors = SliderDefaults.colors(
                         thumbColor = MaterialTheme.colorScheme.primary,
                         activeTrackColor = MaterialTheme.colorScheme.primary,
                         inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                     ),
                     modifier = Modifier.fillMaxWidth()
                 )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Temperature slider (only for bulbs with temp support)
            // Always show temperature slider
            if (bulbs.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(Color(0xFFFF8A65), CircleShape)
                        )
                        Text(
                            text = "Color Temperature",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(Color(0xFF81D4FA), CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${globalTemp}K",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Gradient track
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFFFF8A65), // warm (2700K)
                                        Color(0xFFFFCC80),
                                        Color(0xFFFFF9C4),
                                        Color(0xFFE1F5FE),
                                        Color(0xFF81D4FA)  // cool (6500K)
                                    )
                                )
                            )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                     Slider(
                         value = globalTemp.toFloat(),
                         onValueChange =  { value -> 
                             val newValue = value.toInt()
                             if (globalTemp != newValue) haptic.lightFeedback()
                             onGlobalTempChange(newValue) 
                         } ,
                         valueRange = 2700f..6500f,
                         steps = ((6500 - 2700) / 100) - 1, // Smooth 100K steps
                         colors = SliderDefaults.colors(
                             thumbColor = MaterialTheme.colorScheme.secondary,
                             activeTrackColor = Color.Transparent,
                             inactiveTrackColor = Color.Transparent
                         ),
                         modifier = Modifier.fillMaxWidth()
                     )
                }
            }
        }
    }
}

@Composable
private fun EmptyState() {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Lightbulb,
            contentDescription = null,
            modifier = Modifier
                .size(80.dp)
                .alpha(alpha),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "No Bulbs Found",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Make sure your WiZ bulbs are on the same\nWi-Fi network, then tap Discover.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DiscoveringState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(56.dp),
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 4.dp
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Discovering Bulbs…",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Scanning your local network",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

