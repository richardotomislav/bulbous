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
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.rtapps.bulbous.model.groups
import com.rtapps.bulbous.model.physical
import com.rtapps.bulbous.ui.components.BulbCard
import com.rtapps.bulbous.ui.components.GroupCardCompact
import com.rtapps.bulbous.ui.components.RenameDialog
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
    onSetupClick: () -> Unit,
    onManageClick: () -> Unit
) {
    val rawBulbs by viewModel.homeFilteredBulbs.collectAsState()
    val settings by viewModel.repository.settings.collectAsState()
    val activeHomeId = settings.activeHomeId
    val activeHome = remember(settings.homes, activeHomeId) { settings.homes.find { it.id == activeHomeId } }
    val activeHomeName = activeHome?.name ?: stringResource(Res.string.my_home)
    val customOrder = activeHome?.customOrder ?: emptyList()
    
    val bulbs = remember(rawBulbs, customOrder) {
        if (customOrder.isEmpty()) {
            rawBulbs.sortedByDescending { it.isOnline }
        } else {
            val orderMap = customOrder.withIndex().associate { it.value to it.index }
            rawBulbs.sortedWith(
                compareBy<WizBulb> { orderMap[it.mac] ?: Int.MAX_VALUE }
                    .thenByDescending { it.isOnline }
                    .thenBy { it.displayName }
            )
        }
    }
    val groupBulbs = remember(bulbs) { bulbs.groups() }
    val physicalBulbs = remember(bulbs) { bulbs.physical() }
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val isInitializing by viewModel.isInitializing.collectAsState()
    val error by viewModel.lastError.collectAsState()
    val renamingBulbMac by viewModel.renamingBulbMac.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val unknownError = stringResource(Res.string.unknown)
    LaunchedEffect(error) {
        error?.let {
            snackbarHostState.showSnackbar(it.message ?: unknownError)
            viewModel.clearError()
        }
    }

    val brightnessInteractionSource = remember { MutableInteractionSource() }
    val isBrightnessDragged by brightnessInteractionSource.collectIsDraggedAsState()
    
    val tempInteractionSource = remember { MutableInteractionSource() }
    val isTempDragged by tempInteractionSource.collectIsDraggedAsState()


    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumTopAppBar(
                title = {
                    val isCollapsed = LocalTextStyle.current.fontSize.let { it.isSp && it.value < 24f }
                    Column(
                        modifier = Modifier.fillMaxWidth().clickable { 
                            haptic.clickFeedback()
                            onManageClick() 
                        },
                        horizontalAlignment = Alignment.Start
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                activeHomeName,
                                fontWeight = FontWeight.Bold
                            )
                            if (!isCollapsed) {
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.padding(start = 4.dp).size(24.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (!isCollapsed) {
                            Text(
                                text = if (bulbs.isNotEmpty()) stringResource(Res.string.bulbs_active, bulbs.count { it.state }, bulbs.size) 
                                       else stringResource(Res.string.manage_lights_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                        Icon(Icons.Filled.MoreVert, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.manage_bulbs)) },
                            onClick = { expanded = false; onManageClick() },
                            leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.setup_bulbs)) },
                            onClick = { expanded = false; onSetupClick() },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.settings)) },
                            onClick = { expanded = false; onSettingsClick() },
                            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) }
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
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.mediumTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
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
                    contentPadding = PaddingValues(bottom = 32.dp, start = 16.dp, end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        GlobalControlsCard(
                            bulbs = bulbs,
                            onGlobalBrightnessChange = { value ->
                                viewModel.setGlobalBrightness(value)
                            },
                            onGlobalToggleAll = { viewModel.toggleAll() }
                        )
                    }

                    if (groupBulbs.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(Res.string.groups),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        
                        val rows = groupBulbs.chunked(2)
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                            ) {
                                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                    rows.forEachIndexed { rowIndex, rowGroups ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            rowGroups.forEachIndexed { colIndex, group ->
                                                GroupCardCompact(
                                                    group = group,
                                                    grouped = true,
                                                    onClick = { onBulbClick(group) },
                                                    onToggle = { viewModel.toggle(group.mac) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (colIndex < rowGroups.size - 1) {
                                                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                                }
                                            }
                                            if (rowGroups.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                        if (rowIndex < rows.size - 1) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (physicalBulbs.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(Res.string.my_bulbs),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }

                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                            ) {
                                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                    physicalBulbs.forEachIndexed { index, bulb ->
                                        BulbCard(
                                            bulb = bulb,
                                            grouped = true,
                                            onToggle = { viewModel.toggle(bulb.mac) },
                                            onClick = { onBulbClick(bulb) },
                                            onBrightnessChange = { viewModel.setBrightness(bulb.mac, it) },
                                            onRename = { mac -> viewModel.requestRename(mac) },
                                            onToggleHidden = { mac -> viewModel.toggleBulbHidden(mac) },
                                            onForget = { mac -> viewModel.removeBulbFromMain(mac) }
                                        )
                                        if (index < physicalBulbs.size - 1) {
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
                    
                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }

        }
    }
    
    // Rename dialog remains same...
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun GlobalControlsCard(
    bulbs: List<WizBulb>,
    onGlobalBrightnessChange: (Int) -> Unit,
    onGlobalToggleAll: () -> Unit
) {
    val anyOn = bulbs.any { it.state }
    val brightnessInteractionSource = remember { MutableInteractionSource() }
    val isBrightnessDragged by brightnessInteractionSource.collectIsDraggedAsState()

    val autoGlobalBrightness = remember(bulbs) {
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

    var localGlobalBrightness by remember(autoGlobalBrightness.value) { mutableIntStateOf(autoGlobalBrightness.value) }

    LaunchedEffect(autoGlobalBrightness.value) {
        if (!isBrightnessDragged) {
            localGlobalBrightness = autoGlobalBrightness.value
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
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
                    text = stringResource(Res.string.global_controls),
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
                Text(text = stringResource(Res.string.brightness), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.weight(1f))
                Text(text = "${localGlobalBrightness}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = localGlobalBrightness.toFloat(),
                onValueChange = { value ->
                    val newValue = value.toInt()
                    if (localGlobalBrightness != newValue) {
                        haptic.lightFeedback()
                    }
                    localGlobalBrightness = newValue
                    onGlobalBrightnessChange(newValue)
                },
                valueRange = 10f..100f,
                interactionSource = brightnessInteractionSource,
                modifier = Modifier.fillMaxWidth(),
                thumb = {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    )
                },
                track = { sliderState ->
                    SliderDefaults.Track(
                        sliderState = sliderState,
                        modifier = Modifier.height(4.dp),
                        colors = SliderDefaults.colors(
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = if (isSystemInDarkTheme()) Color(0xFF3A3A3A) else Color(0xFFC7C7CB)
                        )
                    )
                }
            )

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
        Text(stringResource(Res.string.initializing), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        Text(stringResource(Res.string.no_bulbs_found), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            stringResource(Res.string.no_bulbs_found_description),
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
            Text(stringResource(Res.string.add_first_bulb))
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
        Text(stringResource(Res.string.scanning_network), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(stringResource(Res.string.searching_nearby), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}



