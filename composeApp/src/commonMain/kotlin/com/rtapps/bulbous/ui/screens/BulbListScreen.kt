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
    val bulbs by viewModel.bulbs.collectAsState()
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
            val onBulbs = bulbs.filter { it.state }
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
            val onBulbs = bulbs.filter { it.state }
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
            TopAppBar(
                title = {
                    Text(
                        stringResource(Res.string.app_name),
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                actions = {
                    var expanded by remember { mutableStateOf(false) }
                    IconButton(onClick = { expanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(Res.string.menu))
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.setup_bulbs)) },
                            onClick = {
                                expanded = false
                                onSetupClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.settings)) },
                            onClick = {
                                expanded = false
                                onSettingsClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.export_logs)) },
                            onClick = {
                                expanded = false
                                coroutineScope.launch {
                                    val logsResult = viewModel.getLogsForExport()
                                    logsResult.onSuccess { exportLogs(it) }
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
                                contentDescription = stringResource(Res.string.refresh),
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
                text = { Text(stringResource(Res.string.discover)) },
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
            if (isInitializing) {
                InitializingState()
            } else if (bulbs.isEmpty() && !isDiscovering) {
                EmptyState(onSetupClick)
            } else if (bulbs.isEmpty() && isDiscovering) {
                DiscoveringState()
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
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
                                },
                                brightnessInteractionSource = brightnessInteractionSource,
                                tempInteractionSource = tempInteractionSource
                            )
                        }

                        item {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                            )
                        }
                    }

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
                            text = stringResource(Res.string.global_color),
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
                            Text(stringResource(Res.string.close))
                        }
                    }
                }
            }
        }
    }
    
    val renamingBulbMac by viewModel.renamingBulbMac.collectAsState()
    var renameDialogValue by remember { mutableStateOf("") }
    
    renamingBulbMac?.let { mac ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelRename() },
            title = { Text(stringResource(Res.string.rename_bulb)) },
            text = {
                OutlinedTextField(
                    value = renameDialogValue,
                    onValueChange = { renameDialogValue = it },
                    label = { Text(stringResource(Res.string.new_name)) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setNewName(renameDialogValue)
                    renameDialogValue = ""
                }) {
                    Text(stringResource(Res.string.rename))
                }
            },
            dismissButton = {
                TextButton(onClick = { haptic.lightFeedback()
                viewModel.cancelRename() }) {
                    Text(stringResource(Res.string.cancel))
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
    onGlobalColorClick: () -> Unit,
    brightnessInteractionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    tempInteractionSource: MutableInteractionSource = remember { MutableInteractionSource() }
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
                text = stringResource(Res.string.global_controls),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(Res.string.bulbs_active, onBulbsCount, totalBulbs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                        containerColor = if (anyOn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.height(48.dp).weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = if (anyOn) stringResource(Res.string.turn_all_off) else stringResource(Res.string.turn_all_on)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (anyOn) stringResource(Res.string.all_off) else stringResource(Res.string.all_on),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                val hasRgbBulbs = bulbs.any { it.supportsRgb }
                if (hasRgbBulbs) {
                    Button(
                        onClick = onGlobalColorClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier.height(48.dp).weight(0.5f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = stringResource(Res.string.set_global_color)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(Res.string.color),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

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
                        text = stringResource(Res.string.global_brightness),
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
                     steps = 89,
                     interactionSource = brightnessInteractionSource,
                     colors = SliderDefaults.colors(
                         thumbColor = MaterialTheme.colorScheme.primary,
                         activeTrackColor = MaterialTheme.colorScheme.primary,
                         inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                     ),
                     modifier = Modifier.fillMaxWidth()
                 )
            }

            Spacer(modifier = Modifier.height(16.dp))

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
                        Box(modifier = Modifier.size(24.dp).background(Color(0xFFFF8A65), CircleShape))
                        Text(
                            text = stringResource(Res.string.color_temperature),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(modifier = Modifier.size(24.dp).background(Color(0xFF81D4FA), CircleShape))
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${globalTemp}K",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Box(
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFFFF8A65),
                                        Color(0xFFFFCC80),
                                        Color(0xFFFFF9C4),
                                        Color(0xFFE1F5FE),
                                        Color(0xFF81D4FA)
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
                         steps = ((6500 - 2700) / 100) - 1,
                         interactionSource = tempInteractionSource,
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
private fun InitializingState() {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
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
            text = stringResource(Res.string.loading),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun EmptyState(onSetupClick: () -> Unit) {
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
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Lightbulb,
            contentDescription = null,
            modifier = Modifier.size(80.dp).alpha(alpha),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(Res.string.no_bulbs_found),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(Res.string.no_bulbs_found_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = { 
                haptic.mediumFeedback()
                onSetupClick() 
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(56.dp).fillMaxWidth(0.7f)
        ) {
            Icon(Icons.Default.Settings, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(Res.string.setup_bulbs))
        }
    }
}

@Composable
private fun DiscoveringState() {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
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
            text = stringResource(Res.string.discovering_bulbs),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(Res.string.scanning_network),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}



