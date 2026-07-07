package com.rtapps.bulbous.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.rtapps.bulbous.ui.components.BrightnessSliderControl
import com.rtapps.bulbous.ui.components.BulbousSwitch
import com.rtapps.bulbous.ui.components.CollapsingHeader
import com.rtapps.bulbous.ui.components.CollapsingHeaderTitle
import com.rtapps.bulbous.ui.components.GroupCardCompact
import com.rtapps.bulbous.ui.components.RenameDialog
import com.rtapps.bulbous.ui.components.ColorWheel
import com.rtapps.bulbous.ui.components.SquircleIconBox
import com.rtapps.bulbous.ui.components.SquircleIconBoxSize
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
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
    onManageClick: () -> Unit,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 0.dp,
    pillNavConnection: androidx.compose.ui.input.nestedscroll.NestedScrollConnection? = null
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

    val listState = rememberLazyListState()
    val headerSubtitle = if (bulbs.isNotEmpty()) {
        stringResource(Res.string.bulbs_active, bulbs.count { it.state }, bulbs.size)
    } else {
        stringResource(Res.string.manage_lights_hint)
    }

    Scaffold(
        modifier = Modifier
            .then(if (pillNavConnection != null) Modifier.nestedScroll(pillNavConnection) else Modifier),
        floatingActionButton = {
            if (bulbs.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(Res.string.add)) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    onClick = {
                        haptic.mediumFeedback()
                        onSetupClick()
                    },
                    modifier = Modifier.padding(bottom = bottomContentPadding),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = BulbousShapes.pill,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                        focusedElevation = 0.dp,
                        hoveredElevation = 0.dp
                    )
                )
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
            CollapsingHeader(
                title = activeHomeName,
                listState = listState,
                subtitle = headerSubtitle,
                forceCollapsed = isInitializing || bulbs.isEmpty(),
                onTitleClick = {
                    haptic.clickFeedback()
                    onManageClick()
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
                    Box {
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
                    }
                }
            ) {
                if (isInitializing) {
                    InitializingState()
                } else if (bulbs.isEmpty() && !isDiscovering) {
                    EmptyState(onSetupClick)
                } else if (bulbs.isEmpty() && isDiscovering) {
                    DiscoveringState()
                } else {
                    // Rows remembered here (composable scope — remember is illegal inside
                    // LazyListScope) so chunking isn't recomputed per recomposition.
                    val groupRows = remember(groupBulbs) { groupBulbs.chunked(2) }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = Spacing.XL + bottomContentPadding, start = Spacing.MD, end = Spacing.MD),
                        verticalArrangement = Arrangement.spacedBy(Spacing.MD)
                    ) {
                        item {
                            CollapsingHeaderTitle(
                                title = activeHomeName,
                                subtitle = headerSubtitle,
                                onClick = {
                                    haptic.clickFeedback()
                                    onManageClick()
                                }
                            )
                        }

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
                                    modifier = Modifier.padding(top = Spacing.XS, bottom = Spacing.XXS)
                                )
                            }

                            // Kept as ONE card (not per-row lazy items) to preserve the single
                            // grouped-card visual with row dividers; unchanged group rows skip
                            // via stable WizBulb.
                            val rows = groupRows
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = BulbousShapes.card,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(vertical = Spacing.XS)) {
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
                                    modifier = Modifier.padding(top = Spacing.XS, bottom = Spacing.XXS)
                                )
                            }

                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = BulbousShapes.card,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(vertical = Spacing.XS)) {
                                        physicalBulbs.forEachIndexed { index, bulb ->
                                            BulbCard(
                                                bulb = bulb,
                                                grouped = true,
                                                isLoading = isDiscovering && !bulb.isOnline,
                                                onToggle = { viewModel.toggle(bulb.mac) },
                                                onClick = { onBulbClick(bulb) },
                                                onBrightnessChange = { viewModel.setBrightness(bulb.mac, it) },
                                                onRename = { mac -> viewModel.requestRename(mac) },
                                                onToggleHidden = { mac -> viewModel.toggleBulbHidden(mac) },
                                                onForget = { mac -> viewModel.removeBulbFromMain(mac) }
                                            )
                                            if (index < physicalBulbs.size - 1) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(horizontal = Spacing.MD),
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
    }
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

    // Plain remember: `bulbs` is an ordinary parameter, not snapshot state, so derivedStateOf
    // observed nothing here — it only ever recomputed because remember(bulbs) re-ran.
    val autoGlobalBrightness = remember(bulbs) {
        val onBulbs = bulbs.filter { it.isOnline && it.state }
        if (onBulbs.isNotEmpty()) {
            onBulbs.map { it.dimming }.average().toInt().coerceIn(
                WizConstants.MIN_DIMMING,
                WizConstants.MAX_DIMMING
            )
        } else 100
    }

    var localGlobalBrightness by remember(autoGlobalBrightness) { mutableIntStateOf(autoGlobalBrightness) }

    LaunchedEffect(autoGlobalBrightness) {
        if (!isBrightnessDragged) {
            localGlobalBrightness = autoGlobalBrightness
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = BulbousShapes.card,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(Spacing.LG)) {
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

                BulbousSwitch(
                    checked = anyOn,
                    onCheckedChange = { onGlobalToggleAll() }
                )
            }

            Spacer(modifier = Modifier.height(Spacing.LG))

            // Brightness
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Brightness6, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(Spacing.XS))
                Text(text = stringResource(Res.string.brightness), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.weight(1f))
                Text(text = "${localGlobalBrightness}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            BrightnessSliderControl(
                value = localGlobalBrightness,
                onChange = { newValue ->
                    localGlobalBrightness = newValue
                    onGlobalBrightnessChange(newValue)
                },
                interactionSource = brightnessInteractionSource,
                modifier = Modifier.fillMaxWidth()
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
        SquircleIconBox(
            size = 120.dp,
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ) {
            Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(32.dp))
        Text(stringResource(Res.string.no_bulbs_found), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
        Spacer(modifier = Modifier.height(Spacing.XS))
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
            shape = BulbousShapes.pill
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(Spacing.XS))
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



