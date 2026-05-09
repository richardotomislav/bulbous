package com.rtapps.bulbous.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.util.exportLogs
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.ui.components.BulbCard
import com.rtapps.bulbous.ui.components.ColorWheel
import com.rtapps.bulbous.viewmodel.BulbViewModel
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulbListScreen(
    viewModel: BulbViewModel,
    onBulbClick: (WizBulb) -> Unit,
    onSettingsClick: () -> Unit,
    onSetupClick: () -> Unit
) {
    val rawBulbs by viewModel.bulbs.collectAsState()
    // Sort: online bulbs first, then offline
    val bulbs = remember(rawBulbs) {
        rawBulbs.sortedByDescending { it.isOnline }
    }
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val isInitializing by viewModel.isInitializing.collectAsState()
    val error by viewModel.lastError.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(error) {
        error?.let {
            snackbarHostState.showSnackbar(it.message ?: "Unknown error")
            viewModel.clearError()
        }
    }

    val brightnessInteractionSource = remember { MutableInteractionSource() }
    val isBrightnessDragged by brightnessInteractionSource.collectIsDraggedAsState()
    
    val tempInteractionSource = remember { MutableInteractionSource() }
    val isTempDragged by tempInteractionSource.collectIsDraggedAsState()

    var globalBrightness by remember { mutableIntStateOf(100) }
    var globalTemp by remember { mutableIntStateOf(4000) }
    var showGlobalColorPicker by remember { mutableStateOf(false) }
    var globalColor by remember { mutableStateOf(Color(0xFFFFC107)) }

    val autoGlobalBrightness by remember(bulbs) {
        derivedStateOf {
            val onBulbs = bulbs.filter { it.isOnline && it.state }
            if (onBulbs.isNotEmpty()) {
                onBulbs.map { it.dimming }.average().toInt().coerceIn(
                    WizConstants.MIN_DIMMING,
                    WizConstants.MAX_DIMMING
                )
            } else 100
        }
    }

    val autoGlobalTemp by remember(bulbs) {
        derivedStateOf {
            val onBulbs = bulbs.filter { it.isOnline && it.state }
            if (onBulbs.isNotEmpty()) {
                onBulbs.mapNotNull { it.temp }.average().toInt().coerceIn(2700, 6500)
            } else 4000
        }
    }

    LaunchedEffect(autoGlobalBrightness, isBrightnessDragged) {
        if (!isBrightnessDragged) {
            globalBrightness = autoGlobalBrightness
        }
    }

    LaunchedEffect(autoGlobalTemp, isTempDragged) {
        if (!isTempDragged) {
            globalTemp = autoGlobalTemp
        }
    }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text(
                            stringResource(Res.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = if (bulbs.isNotEmpty()) "${bulbs.count { it.state }}/${bulbs.size} bulbs active" 
                                   else "Manage your WiZ lights",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { 
                            haptic.clickFeedback()
                            viewModel.discover() 
                        },
                        enabled = !isDiscovering
                    ) {
                        if (isDiscovering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    
                    var expanded by remember { mutableStateOf(false) }
                    IconButton(onClick = { expanded = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.setup_bulbs)) },
                            onClick = { expanded = false; onSetupClick() },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.settings)) },
                            onClick = { expanded = false; onSettingsClick() },
                            leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.export_logs)) },
                            onClick = {
                                expanded = false
                                coroutineScope.launch {
                                    val logsResult = viewModel.getLogsForExport()
                                    logsResult.onSuccess { exportLogs(it) }
                                }
                            },
                            leadingIcon = { Icon(Icons.Default.History, contentDescription = null) }
                        )
                    }
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            if (bulbs.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { 
                        haptic.mediumFeedback()
                        onSetupClick() 
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isInitializing) {
                InitializingState()
            } else if (bulbs.isEmpty() && !isDiscovering) {
                EmptyState(onSetupClick)
            } else if (bulbs.isEmpty() && isDiscovering) {
                DiscoveringState()
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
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
                            onGlobalToggleAll = { viewModel.toggleAll() },
                            onGlobalColorClick = { 
                                haptic.clickFeedback()
                                showGlobalColorPicker = true 
                            },
                            brightnessInteractionSource = brightnessInteractionSource,
                            tempInteractionSource = tempInteractionSource
                        )
                    }

                    item {
                        Text(
                            text = "Your Bulbs",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                        )
                    }

                    itemsIndexed(
                        items = bulbs,
                        key = { _, bulb -> bulb.mac }
                    ) { index, bulb ->
                        BulbCard(
                            bulb = bulb,
                            onToggle = { viewModel.toggle(bulb.mac) },
                            onClick = { onBulbClick(bulb) },
                            onBrightnessChange = { viewModel.setBrightness(bulb.mac, it) },
                            onRename = { mac -> viewModel.requestRename(mac) },
                            onForget = { mac -> viewModel.removeBulbFromMain(mac) }
                        )
                    }
                    
                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }

            if (showGlobalColorPicker) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.7f))
                        .clickable { showGlobalColorPicker = false },
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .clickable(enabled = false) {},
                        shape = RoundedCornerShape(32.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(Res.string.global_color),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            ColorWheel(
                                selectedColor = globalColor,
                                onColorSelected = { r, g, b ->
                                    globalColor = Color(r, g, b)
                                    viewModel.setGlobalColor(r, g, b)
                                },
                                modifier = Modifier.size(240.dp)
                            )
                            Spacer(modifier = Modifier.height(32.dp))
                            Button(
                                onClick = { showGlobalColorPicker = false },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(stringResource(Res.string.close))
                            }
                        }
                    }
                }
            }
        }
    }
    
    // Rename dialog remains same...
}

@Composable
private fun GlobalControlsCard(
    bulbs: List<WizBulb>,
    globalBrightness: Int,
    onGlobalBrightnessChange: (Int) -> Unit,
    globalTemp: Int,
    onGlobalTempChange: (Int) -> Unit,
    onGlobalToggleAll: () -> Unit,
    onGlobalColorClick: () -> Unit,
    brightnessInteractionSource: MutableInteractionSource,
    tempInteractionSource: MutableInteractionSource
) {
    val anyOn = bulbs.any { it.state }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Global Controls",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                
                Switch(
                    checked = anyOn,
                    onCheckedChange = { onGlobalToggleAll() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Brightness
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Brightness6, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Brightness", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.weight(1f))
                Text(text = "${globalBrightness}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = globalBrightness.toFloat(),
                onValueChange = { onGlobalBrightnessChange(it.toInt()) },
                valueRange = 10f..100f,
                interactionSource = brightnessInteractionSource,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Temperature / Color row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Color Picker Button
                Button(
                    onClick = onGlobalColorClick,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                ) {
                    Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Global Color")
                }
            }
        }
    }
}

@Composable
private fun InitializingState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(modifier = Modifier.size(48.dp), strokeWidth = 3.dp)
        Spacer(modifier = Modifier.height(16.dp))
        Text("Initializing...", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyState(onSetupClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(120.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(32.dp))
        Text("No Bulbs Found", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Make sure your WiZ bulbs are powered on and connected to the same Wi-Fi network.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(40.dp))
        Button(
            onClick = { onSetupClick() },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Add Your First Bulb")
        }
    }
}

@Composable
private fun DiscoveringState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(100.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(32.dp))
        Text("Scanning Network...", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Searching for WiZ devices nearby", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}



