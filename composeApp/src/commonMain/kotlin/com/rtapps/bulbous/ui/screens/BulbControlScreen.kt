package com.rtapps.bulbous.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizScene
import com.rtapps.bulbous.ui.components.ColorWheel
import com.rtapps.bulbous.ui.components.RenameDialog
import com.rtapps.bulbous.viewmodel.BulbViewModel
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.delay
import com.rtapps.bulbous.model.BulbIconType
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.painterResource
import bulbous.composeapp.generated.resources.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BulbControlScreen(
    viewModel: BulbViewModel,
    bulbMac: String,
    onBack: () -> Unit
) {
    val bulb by viewModel.selectedBulb.collectAsState()

    if (bulb == null || bulb?.mac != bulbMac) {
        SideEffect {
            onBack()
        }
        return
    }

    val settings by viewModel.repository.settings.collectAsState()
    val currentBulb = bulb!!
    val isNightLightActive = WizScene.isNightLight(currentBulb.sceneId)
    val isDimToWarmActive = WizScene.isDimToWarm(currentBulb.sceneId)
    val isSpecialSceneActive = isNightLightActive || isDimToWarmActive

    val bulbColor = remember(currentBulb.state, currentBulb.r, currentBulb.g, currentBulb.b, currentBulb.temp) {
        if (!currentBulb.state) Color(0xFF9E9E9E)
        else if (currentBulb.r != null && currentBulb.g != null && currentBulb.b != null) {
            Color((currentBulb.r!! / 255f).coerceIn(0f, 1f), (currentBulb.g!! / 255f).coerceIn(0f, 1f), (currentBulb.b!! / 255f).coerceIn(0f, 1f))
        } else if (currentBulb.temp != null) {
            val t = ((currentBulb.temp!! - 2200f) / (6500f - 2200f)).coerceIn(0f, 1f)
            Color(
                red = 1f - t * 0.3f,
                green = 0.8f + t * 0.15f,
                blue = 0.4f + t * 0.6f
            )
        } else {
            AmberColor
        }
    }
    val animatedBulbColor by animateColorAsState(
        targetValue = bulbColor,
        animationSpec = tween(400),
        label = "bulbColor"
    )

    val brightnessInteractionSource = remember { MutableInteractionSource() }
    val isBrightnessDragged by brightnessInteractionSource.collectIsDraggedAsState()

    var localBrightness by remember(currentBulb.mac) { mutableIntStateOf(currentBulb.dimming) }
    var lastBrightnessInteractionMillis by remember { mutableLongStateOf(0L) }

    LaunchedEffect(currentBulb.dimming) {
        if (!isBrightnessDragged) {
            localBrightness = currentBulb.dimming
        }
    }

    val tempInteractionSource = remember { MutableInteractionSource() }
    val isTempDragged by tempInteractionSource.collectIsDraggedAsState()

    var localTemp by remember(currentBulb.mac) { mutableIntStateOf(currentBulb.temp ?: 4000) }
    var lastTempInteractionMillis by remember { mutableLongStateOf(0L) }

    LaunchedEffect(currentBulb.temp) {
        if (!isTempDragged && currentBulb.temp != null) {
            localTemp = currentBulb.temp!!
        }
    }

    val powerScale by animateFloatAsState(
        targetValue = if (currentBulb.state) 1.15f else 1f,
        animationSpec = tween(400),
        label = "powerScale"
    )

    val powerColor by animateColorAsState(
        targetValue = if (currentBulb.state) animatedBulbColor else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(400),
        label = "powerColor"
    )
    var showMoreMenu by remember { mutableStateOf(false) }
    val renamingBulbMac by viewModel.renamingBulbMac.collectAsState()

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    val isCollapsed = LocalTextStyle.current.fontSize.let { it.isSp && it.value < 24f }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = if (isCollapsed) 0.dp else 12.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        if (!isCollapsed) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (currentBulb.state) animatedBulbColor.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = getBulbIcon(currentBulb.iconType),
                                    contentDescription = null,
                                    tint = if (currentBulb.state) animatedBulbColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isCollapsed) {
                                Icon(
                                    painter = getBulbIcon(currentBulb.iconType),
                                    contentDescription = null,
                                    tint = if (currentBulb.state) animatedBulbColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = currentBulb.displayName,
                                style = LocalTextStyle.current.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                        
                        if (!isCollapsed) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = com.rtapps.bulbous.ui.components.getModeDescription(currentBulb),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { haptic.clickFeedback(); onBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.back)
                        )
                    }
                },
                actions = {
                    val collapsedFraction = scrollBehavior.state.collapsedFraction
                    val powerAlpha = ((collapsedFraction - 0.5f) * 2f).coerceIn(0f, 1f)
                    if (powerAlpha > 0f) {
                        IconButton(
                            modifier = Modifier.graphicsLayer { alpha = powerAlpha },
                            onClick = { 
                                haptic.mediumFeedback()
                                viewModel.toggle(currentBulb.mac) 
                            }
                        ) {
                            Icon(
                                Icons.Default.PowerSettingsNew,
                                contentDescription = stringResource(if (currentBulb.state) Res.string.turn_off else Res.string.turn_on),
                                tint = if (currentBulb.state) AmberColor else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.more_options))
                        }
                        
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.rename)) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.requestRename(currentBulb.mac)
                                },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.forget_bulb)) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.removeBulbFromMain(currentBulb.mac)
                                    onBack()
                                },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                            )
                        }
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // Offline warning banner
            if (!currentBulb.isOnline) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(Res.string.bulb_offline_warning_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = stringResource(Res.string.bulb_offline_warning_message),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            // Main Power Button with Glow Effect
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .scale(powerScale)
                    .shadow(
                        elevation = if (currentBulb.state) 30.dp else 0.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = animatedBulbColor,
                        spotColor = animatedBulbColor
                    )
                    .background(
                        brush = Brush.radialGradient(
                            colors = if (currentBulb.state) {
                                listOf(
                                    animatedBulbColor.copy(alpha = 0.9f),
                                    animatedBulbColor.copy(alpha = 0.4f)
                                )
                            } else {
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.surfaceContainer
                                )
                            }
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                val powerInteractionSource = remember { MutableInteractionSource() }
                LaunchedEffect(powerInteractionSource) {
                    powerInteractionSource.interactions.collect { interaction ->
                        when (interaction) {
                            is PressInteraction.Press -> haptic.mediumFeedback()
                            is PressInteraction.Release -> haptic.lightFeedback()
                            is PressInteraction.Cancel -> haptic.lightFeedback()
                        }
                    }
                }
                
                IconButton(
                    onClick = { 
                        viewModel.toggle(currentBulb.mac) 
                    },
                    interactionSource = powerInteractionSource,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = if (currentBulb.state) stringResource(Res.string.turn_off) else stringResource(Res.string.turn_on),
                        tint = if (currentBulb.state) MaterialTheme.colorScheme.onPrimary else powerColor,
                        modifier = Modifier.size(56.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            // Brightness Section
            SectionHeader(stringResource(Res.string.brightness), Icons.Default.Brightness6)
            Spacer(modifier = Modifier.height(12.dp))
            BrightnessControlCard(
                brightness = localBrightness,
                onBrightnessChange = { value ->
                    localBrightness = value
                    lastBrightnessInteractionMillis = com.rtapps.bulbous.util.currentTimeMillis()
                    viewModel.setBrightness(currentBulb.mac, value)
                },
                enabled = currentBulb.state && !isNightLightActive,
                interactionSource = brightnessInteractionSource
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Light Quality Section (Temperature or RGB)
            if (currentBulb.supportsTemp || currentBulb.supportsRgb) {
                SectionHeader(stringResource(Res.string.color), Icons.Default.Palette)
                Spacer(modifier = Modifier.height(12.dp))
                
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (currentBulb.supportsTemp) {
                        TemperatureControlCard(
                            temperature = localTemp,
                            onTemperatureChange = { value ->
                                localTemp = value
                                lastTempInteractionMillis = com.rtapps.bulbous.util.currentTimeMillis()
                                viewModel.setTemperature(currentBulb.mac, value)
                            },
                            minTemp = currentBulb.minTemp,
                            maxTemp = currentBulb.maxTemp,
                            enabled = currentBulb.state && !isSpecialSceneActive,
                            interactionSource = tempInteractionSource
                        )
                    }

                    if (currentBulb.supportsRgb) {
                        ColorControlCard(
                            bulb = currentBulb,
                            onColorSelected = { r, g, b ->
                                viewModel.setColor(currentBulb.mac, r, g, b)
                            },
                            enabled = currentBulb.state && !isSpecialSceneActive
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Scenes Section
            SectionHeader(stringResource(Res.string.scene), Icons.Default.ColorLens)
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Box(modifier = Modifier.padding(16.dp)) {
                    SceneSelectionList(
                        currentSceneId = currentBulb.sceneId,
                        onSceneSelected = { sceneId ->
                            viewModel.setScene(currentBulb.mac, sceneId)
                        },
                        enabled = currentBulb.state
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Special Modes Section
            SectionHeader(stringResource(Res.string.modes), Icons.Default.SettingsSuggest)
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column {
                    // Night Light Row
                    Row(
                        modifier = Modifier.padding(20.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isNightLightActive) Icons.Default.Nightlight else Icons.Default.NightsStay,
                                contentDescription = null,
                                tint = if (isNightLightActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = stringResource(Res.string.night_light),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(Res.string.minimal_energy_mode),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        
                        Switch(
                            checked = isNightLightActive,
                            onCheckedChange = { newValue ->
                                haptic.clickFeedback()
                                if (newValue) {
                                    viewModel.setScene(currentBulb.mac, WizScene.NIGHT_LIGHT_ID)
                                } else {
                                    viewModel.setTemperature(currentBulb.mac, 4000)
                                }
                            },
                            enabled = currentBulb.state,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = if (isSystemInDarkTheme()) Color(0xFF767577) else Color(0xFFC7C7CB),
                                uncheckedBorderColor = Color.Transparent
                            )
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outline
                    )

                    // Dim to Warm Row
                    Row(
                        modifier = Modifier.padding(20.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.WbTwilight,
                                contentDescription = null,
                                tint = if (isDimToWarmActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = stringResource(Res.string.dim_to_warm),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(Res.string.dim_to_warm_short_description),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        
                        Switch(
                            checked = isDimToWarmActive,
                            onCheckedChange = { newValue ->
                                haptic.clickFeedback()
                                if (newValue) {
                                    viewModel.setScene(currentBulb.mac, WizScene.DIM_TO_WARM_ID)
                                } else {
                                    viewModel.setTemperature(currentBulb.mac, 4000)
                                }
                            },
                            enabled = currentBulb.state,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MaterialTheme.colorScheme.tertiary,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = if (isSystemInDarkTheme()) Color(0xFF767577) else Color(0xFFC7C7CB),
                                uncheckedBorderColor = Color.Transparent
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }

    // Rename Dialog observation
    renamingBulbMac?.let { mac ->
        if (mac == currentBulb.mac) {
            RenameDialog(
                initialName = currentBulb.displayName,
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
}

@Composable
private fun SectionHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SceneSelectionList(
    currentSceneId: Int,
    onSceneSelected: (Int) -> Unit,
    enabled: Boolean
) {
    val scenes = remember { WizScene.values().filter { it.id > 0 && it.id != WizScene.NIGHT_LIGHT_ID } }
    
    androidx.compose.foundation.layout.ContextualFlowRow(
        modifier = Modifier.fillMaxWidth(),
        itemCount = scenes.size,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 3
    ) { index ->
        val scene = scenes[index]
        val isSelected = currentSceneId == scene.id
        
        FilterChip(
            selected = isSelected,
            onClick = { if (enabled) onSceneSelected(scene.id) },
            label = { 
                Text(
                    text = scene.displayName,
                    style = MaterialTheme.typography.bodySmall
                ) 
            },
            enabled = enabled,
            leadingIcon = if (isSelected) {
                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
            } else null,
            shape = RoundedCornerShape(12.dp),
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        )
    }
}

@Composable
private fun BrightnessControlCard(
    brightness: Int,
    onBrightnessChange: (Int) -> Unit,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${brightness}%",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Black
                )
                
                Icon(
                    imageVector = if (brightness < 30) Icons.Default.BrightnessLow 
                                 else if (brightness < 70) Icons.Default.BrightnessMedium 
                                 else Icons.Default.BrightnessHigh,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            HapticControlSlider(
                value = brightness.toFloat(),
                onValueChange = { newValue -> 
                    onBrightnessChange(newValue.toInt()) 
                },
                valueRange = WizConstants.MIN_DIMMING.toFloat()..WizConstants.MAX_DIMMING.toFloat(),
                enabled = enabled,
                interactionSource = interactionSource,
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TemperatureControlCard(
    temperature: Int,
    onTemperatureChange: (Int) -> Unit,
    minTemp: Int = 2700,
    maxTemp: Int = 6500,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${temperature}K",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Black
                )
                
                Icon(
                    imageVector = Icons.Default.DeviceThermostat,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))

            val gradientColors = remember {
                listOf(
                    Color(0xFFFF8A65),
                    Color(0xFFFFCC80),
                    Color(0xFFFFF9C4),
                    Color(0xFFE1F5FE),
                    Color(0xFF81D4FA)
                )
            }
            
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush = Brush.horizontalGradient(colors = gradientColors))
                )
                
                HapticControlSlider(
                    value = temperature.toFloat(),
                    onValueChange = { newValue -> 
                        onTemperatureChange(newValue.toInt()) 
                    },
                    valueRange = minTemp.toFloat()..maxTemp.toFloat(),
                    enabled = enabled,
                    interactionSource = interactionSource,
                    thumbColor = MaterialTheme.colorScheme.secondary,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                    step = 100f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(Res.string.warm),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(Res.string.cool),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun HapticControlSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    interactionSource: MutableInteractionSource,
    thumbColor: Color,
    activeTrackColor: Color,
    inactiveTrackColor: Color,
    step: Float? = null,
    modifier: Modifier = Modifier
) {
    Slider(
        value = value,
        onValueChange = { valRaw ->
            val newValue = if (step != null) {
                (Math.round(valRaw / step) * step).toFloat().coerceIn(valueRange)
            } else {
                Math.round(valRaw).toFloat().coerceIn(valueRange)
            }
            if (value != newValue) {
                haptic.tickFeedback()
            }
            onValueChange(newValue)
        },
        valueRange = valueRange,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier,
        thumb = {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(2.dp, if (enabled) thumbColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f), CircleShape)
            )
        },
        track = { sliderState ->
            SliderDefaults.Track(
                sliderState = sliderState,
                modifier = Modifier.height(4.dp),
                colors = SliderDefaults.colors(
                    activeTrackColor = activeTrackColor,
                    inactiveTrackColor = if (inactiveTrackColor == Color.Transparent) Color.Transparent else if (isSystemInDarkTheme()) Color(0xFF3A3A3A) else Color(0xFFC7C7CB)
                )
            )
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorControlCard(
    bulb: WizBulb,
    onColorSelected: (r: Int, g: Int, b: Int) -> Unit,
    enabled: Boolean = true
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val currentColor = if (bulb.r != null && bulb.g != null && bulb.b != null) {
                Color((bulb.r!! / 255f).coerceIn(0f, 1f), (bulb.g!! / 255f).coerceIn(0f, 1f), (bulb.b!! / 255f).coerceIn(0f, 1f))
            } else {
                MaterialTheme.colorScheme.primary
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (enabled) currentColor else currentColor.copy(alpha = 0.3f))
                            .shadow(if (enabled) 8.dp else 0.dp, CircleShape, spotColor = currentColor)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (bulb.r != null) stringResource(Res.string.rgb_values, bulb.r!!, bulb.g!!, bulb.b!!) else stringResource(Res.string.pick_a_color),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                Icon(
                    imageVector = Icons.Default.ColorLens,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            val presetColors = listOf(
                Triple(255, 82, 82),    // Red
                Triple(255, 152, 0),   // Orange
                Triple(255, 235, 59),  // Yellow
                Triple(76, 175, 80),   // Green
                Triple(0, 188, 212),   // Teal
                Triple(33, 150, 243),  // Blue
                Triple(63, 81, 181),   // Indigo
                Triple(156, 39, 176),  // Purple
                Triple(233, 30, 99),   // Pink
                Triple(0, 229, 255),   // Cyan
                Triple(174, 234, 0),   // Lime
                Triple(255, 193, 7)    // Amber
            )

            androidx.compose.foundation.layout.ContextualFlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                itemCount = presetColors.size,
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                maxItemsInEachRow = 6
            ) { index ->
                val (r, g, b) = presetColors[index]
                val color = Color(r / 255f, g / 255f, b / 255f)
                val isSelected = bulb.r == r && bulb.g == g && bulb.b == b

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (enabled) color else color.copy(alpha = 0.3f))
                        .clickable(enabled = enabled) {
                            haptic.clickFeedback()
                            onColorSelected(r, g, b)
                        }
                        .border(
                            width = if (isSelected) 3.dp else 0.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = if (r * 0.299 + g * 0.587 + b * 0.114 > 186) Color.Black else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

private val AmberColor = Color(0xFFFFC107)

@Composable
private fun getBulbIcon(iconType: BulbIconType) = when (iconType) {
    BulbIconType.STANDARD -> painterResource(Res.drawable.ic_bulb_standard)
    BulbIconType.CEILING -> painterResource(Res.drawable.ic_bulb_ceiling)
    BulbIconType.FLOOR -> painterResource(Res.drawable.ic_bulb_floor)
    BulbIconType.DESK -> painterResource(Res.drawable.ic_bulb_desk)
    BulbIconType.WALL -> painterResource(Res.drawable.ic_bulb_wall)
    BulbIconType.STRIP -> painterResource(Res.drawable.ic_bulb_strip)
}
