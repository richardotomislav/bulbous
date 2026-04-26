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
import com.example.wiztroller.ui.components.ColorWheel
import com.example.wiztroller.viewmodel.BulbViewModel

/**
 * Full control panel for a selected WiZ bulb.
 * Features: power toggle, and control cards for brightness, color temperature,
 * RGB color wheel, and scene selector.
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

    // Local state for sliders (immediate UI feedback before network roundtrip)
    var localBrightness by remember(bulb.mac) { mutableIntStateOf(bulb.dimming) }
    var localTemp by remember(bulb.mac) { mutableIntStateOf(bulb.temp ?: 4000) }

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
                IconButton(
                    onClick = { haptic.mediumFeedback(); viewModel.toggle(bulb.mac) },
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
                }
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
                    maxTemp = bulb.maxTemp
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // RGB card
            if (bulb.supportsRgb) {
                ColorControlCard(
                    bulb = bulb,
                    onColorSelected = { r, g, b ->
                        viewModel.setColor(bulb.mac, r, g, b)
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Scenes card
            SceneControlCard(
                selectedSceneId = bulb.sceneId,
                onSceneSelected = { sceneId ->
                    haptic.clickFeedback()
                    viewModel.setScene(bulb.mac, sceneId)
                }
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun BrightnessControlCard(
    brightness: Int,
    onBrightnessChange: (Int) -> Unit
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
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Brightness",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "${brightness}%",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Slider(
                value = brightness.toFloat(),
                onValueChange = { value -> onBrightnessChange(value.toInt()) },
                valueRange = WizConstants.MIN_DIMMING.toFloat()..WizConstants.MAX_DIMMING.toFloat(),
                steps = 0,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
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
    maxTemp: Int = 6500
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
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Color Temperature",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${temperature}K",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.secondary,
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
                    color = Color(0xFFFF8A65)
                )
                Text(
                    text = "Cool",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF81D4FA)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            // Gradient track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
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
                value = temperature.toFloat(),
                onValueChange = { value -> onTemperatureChange(value.toInt()) },
                valueRange = minTemp.toFloat()..maxTemp.toFloat(),
                steps = (maxTemp - minTemp) / 100 - 1,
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

@Composable
private fun ColorControlCard(
    bulb: WizBulb,
    onColorSelected: (r: Int, g: Int, b: Int) -> Unit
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
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "RGB Color",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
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
                        .background(currentColor, CircleShape)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = if (bulb.r != null) "RGB(${bulb.r}, ${bulb.g}, ${bulb.b})" else "Tap to select",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            ColorWheel(
                selectedColor = currentColor,
                onColorSelected = onColorSelected,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(horizontal = 20.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SceneControlCard(
    selectedSceneId: Int,
    onSceneSelected: (Int) -> Unit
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
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier
                    .size(24.dp)
                    .align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Scenes",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(16.dp))
            FlowRow(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WizScene.selectable.forEach { scene ->
                    val isSelected = selectedSceneId == scene.id
                    Button(
                        onClick = { onSceneSelected(scene.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .widthIn(min = 100.dp)
                    ) {
                        Text(
                            text = scene.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
