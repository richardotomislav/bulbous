package com.example.wiztroller.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import com.example.wiztroller.haptic
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.wiztroller.model.WizBulb
import com.example.wiztroller.model.WizConstants
import com.example.wiztroller.model.WizScene
import com.example.wiztroller.twoStepToggle
import com.example.wiztroller.ui.components.ColorWheel
import com.example.wiztroller.viewmodel.BulbViewModel
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.LaunchedEffect

/**
 * Full control panel for a selected WiZ bulb.
 * Features: power toggle, and control cards for brightness, color temperature,
 * RGB color wheel, and Night Light toggle.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BulbControlScreen(
    viewModel: BulbViewModel,
    bulbMac: String,
    onBack: () -> Unit
) {
    val bulbs by viewModel.bulbs.collectAsState()
    val bulb = bulbs.find { it.mac == bulbMac } ?: run {
        onBack()
        return
    }

    // Check if Night Light is active
    val isNightLightActive = WizScene.isNightLight(bulb.sceneId)
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // Local state for sliders (immediate UI feedback before network roundtrip)
    var localBrightness by remember(bulb.mac) { mutableIntStateOf(bulb.dimming) }
    var previousBrightness by remember(bulb.mac) { mutableIntStateOf(bulb.dimming) }
    
    if (previousBrightness != bulb.dimming) {
        localBrightness = bulb.dimming
        previousBrightness = bulb.dimming
    }

    var localTemp by remember(bulb.mac) { mutableIntStateOf(bulb.temp ?: 4000) }
    var previousTemp by remember(bulb.mac) { mutableIntStateOf(bulb.temp ?: 4000) }

    if (bulb.temp != null && previousTemp != bulb.temp) {
        localTemp = bulb.temp!!
        previousTemp = bulb.temp!!
    }

    val powerScale by animateFloatAsState(
        targetValue = if (bulb.state) 1.1f else 1f,
        animationSpec = tween(200),
        label = "powerScale"
    )

    val powerColor by animateColorAsState(
        targetValue = if (bulb.state) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(300),
        label = "powerColor"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = bulb.displayName,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = bulb.modeDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { haptic.clickFeedback(); onBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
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

            // Power Button
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .shadow(
                        elevation = if (bulb.state) 20.dp else 4.dp,
                        shape = CircleShape,
                        ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = if (bulb.state) 0.3f else 0f),
                        spotColor = MaterialTheme.colorScheme.primary.copy(alpha = if (bulb.state) 0.3f else 0f)
                    )
                    .background(
                        brush = if (bulb.state) {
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
                        viewModel.toggle(bulb.mac) 
                    },
                    interactionSource = powerInteractionSource,
                    modifier = Modifier.size(100.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = if (bulb.state) "Turn off" else "Turn on",
                        tint = if (bulb.state) MaterialTheme.colorScheme.onPrimary else powerColor,
                        modifier = Modifier
                            .size(48.dp)
                            .scale(powerScale)
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Control Cards

            // Brightness card
            BrightnessControlCard(
                brightness = localBrightness,
                onBrightnessChange = { value ->
                    localBrightness = value
                    viewModel.setBrightness(bulb.mac, value)
                },
                enabled = !isNightLightActive
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Temperature card
            if (bulb.supportsTemp) {
                TemperatureControlCard(
                    temperature = localTemp,
                    onTemperatureChange = { value ->
                        localTemp = value
                        viewModel.setTemperature(bulb.mac, value)
                    },
                    minTemp = bulb.minTemp,
                    maxTemp = bulb.maxTemp,
                    enabled = !isNightLightActive
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // RGB card
            if (bulb.supportsRgb) {
                ColorControlCard(
                    bulb = bulb,
                    onColorSelected = { r, g, b ->
                        viewModel.setColor(bulb.mac, r, g, b)
                    },
                    enabled = !isNightLightActive
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Night Light toggle card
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
                    viewModel.setScene(bulb.mac, targetSceneId)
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
                imageVector = Icons.Filled.Tune,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Brightness",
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
                 steps = 89, // 89 steps for smooth 1% increments (90 segments)
                 enabled = enabled,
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
                imageVector = Icons.Filled.Thermostat,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Color Temperature",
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

            // Warm-Cool indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Warm",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) Color(0xFFFF8A65) else Color.Gray
                )
                Text(
                    text = "Cool",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) Color(0xFF81D4FA) else Color.Gray
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

             // Gradient track - pre-calculated colors for better performance
             val gradientColors = remember {
                 listOf(
                     Color(0xFFFF8A65), // warm (2700K)
                     Color(0xFFFFCC80),
                     Color(0xFFFFF9C4),
                     Color(0xFFE1F5FE),
                     Color(0xFF81D4FA)  // cool (6500K)
                 )
             }
             Box(
                 modifier = Modifier
                     .fillMaxWidth()
                     .height(8.dp)
                     .clip(RoundedCornerShape(4.dp))
                     .background(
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
                 steps = maxOf(0, ((maxTemp - minTemp) / 100) - 1), // Smooth 100K steps
                 enabled = enabled,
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
                text = "RGB Color",
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Current color preview
            val currentColor = if (bulb.r != null && bulb.g != null && bulb.b != null) {
                Color(bulb.r!! / 255f, bulb.g!! / 255f, bulb.b!! / 255f)
            } else {
                MaterialTheme.colorScheme.primary
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(
                            if (enabled) currentColor else currentColor.copy(alpha = 0.5f),
                            CircleShape
                        )
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = if (bulb.r != null) "RGB(${bulb.r}, ${bulb.g}, ${bulb.b})" else "Tap to select",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            ColorWheel(
                selectedColor = currentColor,
                onColorSelected = onColorSelected,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(horizontal = 20.dp)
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
                modifier = Modifier
                    .size(24.dp)
                    .align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Night Light",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (isNightLightActive) "ON" else "OFF",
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
                    text = "Other controls are disabled while Night Light is active",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}


