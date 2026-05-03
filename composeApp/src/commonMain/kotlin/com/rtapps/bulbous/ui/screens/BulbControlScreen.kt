package com.rtapps.bulbous.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizScene
import com.rtapps.bulbous.ui.components.ColorWheel
import com.rtapps.bulbous.viewmodel.BulbViewModel
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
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

    val currentBulb = bulb!!
    val isNightLightActive = WizScene.isNightLight(currentBulb.sceneId)

    val brightnessInteractionSource = remember { MutableInteractionSource() }
    val isBrightnessDragged by brightnessInteractionSource.collectIsDraggedAsState()

    var localBrightness by remember(currentBulb.mac) { mutableIntStateOf(currentBulb.dimming) }
    var lastBrightnessInteractionMillis by remember { mutableLongStateOf(0L) }

    LaunchedEffect(currentBulb.dimming, isBrightnessDragged) {
        if (!isBrightnessDragged) {
            if (lastBrightnessInteractionMillis > 0) {
                val timeSinceInteraction = com.rtapps.bulbous.util.currentTimeMillis() - lastBrightnessInteractionMillis
                if (timeSinceInteraction < 2000L) {
                    delay(2000L - timeSinceInteraction)
                }
            }
            if (!isBrightnessDragged) {
                localBrightness = currentBulb.dimming
            }
        }
    }

    val tempInteractionSource = remember { MutableInteractionSource() }
    val isTempDragged by tempInteractionSource.collectIsDraggedAsState()

    var localTemp by remember(currentBulb.mac) { mutableIntStateOf(currentBulb.temp ?: 4000) }
    var lastTempInteractionMillis by remember { mutableLongStateOf(0L) }

    LaunchedEffect(currentBulb.temp, isTempDragged) {
        if (!isTempDragged && currentBulb.temp != null) {
            if (lastTempInteractionMillis > 0) {
                val timeSinceInteraction = com.rtapps.bulbous.util.currentTimeMillis() - lastTempInteractionMillis
                if (timeSinceInteraction < 2000L) {
                    delay(2000L - timeSinceInteraction)
                }
            }
            if (!isTempDragged && currentBulb.temp != null) {
                localTemp = currentBulb.temp!!
            }
        }
    }

    val powerScale by animateFloatAsState(
        targetValue = if (currentBulb.state) 1.1f else 1f,
        animationSpec = tween(200),
        label = "powerScale"
    )

    val powerColor by animateColorAsState(
        targetValue = if (currentBulb.state) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(300),
        label = "powerColor"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = currentBulb.displayName,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = currentBulb.modeDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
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

            Box(
                modifier = Modifier
                    .size(100.dp)
                    .shadow(
                        elevation = if (currentBulb.state) 20.dp else 4.dp,
                        shape = CircleShape,
                        ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = if (currentBulb.state) 0.3f else 0f),
                        spotColor = MaterialTheme.colorScheme.primary.copy(alpha = if (currentBulb.state) 0.3f else 0f)
                    )
                    .background(
                        brush = if (currentBulb.state) {
                            Brush.radialGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        } else {
                            Brush.radialGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.surfaceContainer
                                )
                            )
                        },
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
                    modifier = Modifier.size(100.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = if (currentBulb.state) stringResource(Res.string.turn_off) else stringResource(Res.string.turn_on),
                        tint = if (currentBulb.state) MaterialTheme.colorScheme.onPrimary else powerColor,
                        modifier = Modifier
                            .size(48.dp)
                            .scale(powerScale)
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            BrightnessControlCard(
                brightness = localBrightness,
                onBrightnessChange = { value ->
                    localBrightness = value
                    lastBrightnessInteractionMillis = com.rtapps.bulbous.util.currentTimeMillis()
                    viewModel.setBrightness(currentBulb.mac, value)
                },
                enabled = !isNightLightActive,
                interactionSource = brightnessInteractionSource
            )

            Spacer(modifier = Modifier.height(16.dp))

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
                    enabled = !isNightLightActive,
                    interactionSource = tempInteractionSource
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (currentBulb.supportsRgb) {
                ColorControlCard(
                    bulb = currentBulb,
                    onColorSelected = { r, g, b ->
                        viewModel.setColor(currentBulb.mac, r, g, b)
                    },
                    enabled = !isNightLightActive
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            val nightLightInteractionSource = remember { MutableInteractionSource() }
            LaunchedEffect(nightLightInteractionSource) {
                nightLightInteractionSource.interactions.collect { interaction ->
                    when (interaction) {
                        is PressInteraction.Press -> haptic.mediumFeedback()
                        is PressInteraction.Release -> haptic.lightFeedback()
                        is PressInteraction.Cancel -> haptic.lightFeedback()
                    }
                }
            }
            
            NightLightToggleCard(
                isNightLightActive = isNightLightActive,
                interactionSource = nightLightInteractionSource,
                onNightLightToggle = { isEnabled ->
                    val targetSceneId = if (isEnabled) WizScene.NIGHT_LIGHT_ID else 0
                    viewModel.setScene(currentBulb.mac, targetSceneId)
                }
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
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
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(Res.string.brightness),
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "${brightness}%",
                style = MaterialTheme.typography.displayLarge,
                color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
             Slider(
                 value = brightness.toFloat(),
                 onValueChange = { value -> 
                     val newValue = value.toInt()
                     if (brightness != newValue) {
                         haptic.lightFeedback()
                     }
                     onBrightnessChange(newValue) 
                 },
                 valueRange = WizConstants.MIN_DIMMING.toFloat()..WizConstants.MAX_DIMMING.toFloat(),
                 steps = 89,
                 enabled = enabled,
                 interactionSource = interactionSource,
                 colors = SliderDefaults.colors(
                     thumbColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                     activeTrackColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                     inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                     disabledThumbColor = MaterialTheme.colorScheme.outlineVariant,
                     disabledActiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                 ),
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
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Thermostat,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(Res.string.color_temperature),
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${temperature}K",
                style = MaterialTheme.typography.displayMedium,
                color = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.warm),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) Color(0xFFFF8A65) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                )
                Text(
                    text = stringResource(Res.string.cool),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) Color(0xFF81D4FA) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

             val gradientColors = remember {
                 listOf(
                     Color(0xFFFF8A65),
                     Color(0xFFFFCC80),
                     Color(0xFFFFF9C4),
                     Color(0xFFE1F5FE),
                     Color(0xFF81D4FA)
                 )
             }
             Box(
                 modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(
                         brush = Brush.horizontalGradient(colors = gradientColors)
                     )
             )
            Spacer(modifier = Modifier.height(4.dp))
             Slider(
                 value = temperature.toFloat(),
                 onValueChange = { value -> 
                     val newValue = value.toInt()
                     if (temperature != newValue) {
                         haptic.lightFeedback()
                     }
                     onTemperatureChange(newValue) 
                 },
                 valueRange = minTemp.toFloat()..maxTemp.toFloat(),
                 steps = maxOf(0, ((maxTemp - minTemp) / 100) - 1),
                 enabled = enabled,
                 interactionSource = interactionSource,
                 colors = SliderDefaults.colors(
                     thumbColor = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                     activeTrackColor = Color.Transparent,
                     inactiveTrackColor = Color.Transparent,
                     disabledThumbColor = MaterialTheme.colorScheme.outlineVariant
                 ),
                 modifier = Modifier.fillMaxWidth()
             )
        }
    }
}

@Composable
private fun ColorControlCard(
    bulb: WizBulb,
    onColorSelected: (r: Int, g: Int, b: Int) -> Unit,
    enabled: Boolean = true
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Palette,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(Res.string.rgb_color),
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            val currentColor = if (bulb.r != null && bulb.g != null && bulb.b != null) {
                Color((bulb.r!! / 255f).coerceIn(0f, 1f), (bulb.g!! / 255f).coerceIn(0f, 1f), (bulb.b!! / 255f).coerceIn(0f, 1f))
            } else {
                MaterialTheme.colorScheme.primary
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Box(
                    modifier = Modifier.size(32.dp).background(
                            if (enabled) currentColor else currentColor.copy(alpha = 0.5f),
                            CircleShape
                        )
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = if (bulb.r != null) "RGB(${bulb.r}, ${bulb.g}, ${bulb.b})" else stringResource(Res.string.tap_to_select),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            ColorWheel(
                selectedColor = currentColor,
                onColorSelected = onColorSelected,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).padding(horizontal = 20.dp)
            )
        }
    }
}

@Composable
private fun NightLightToggleCard(
    isNightLightActive: Boolean,
    onNightLightToggle: (Boolean) -> Unit,
    interactionSource: MutableInteractionSource
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.LightMode,
                contentDescription = null,
                tint = if (isNightLightActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp).align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(Res.string.night_light),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (isNightLightActive) stringResource(Res.string.bulb_state_on) else stringResource(Res.string.bulb_state_off),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isNightLightActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(16.dp))
                Switch(
                    checked = isNightLightActive,
                    onCheckedChange = { newValue ->
                        onNightLightToggle(newValue)
                    },
                    interactionSource = interactionSource,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
                        uncheckedThumbColor = MaterialTheme.colorScheme.outlineVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                )
            }
            if (isNightLightActive) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(Res.string.night_light_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}



