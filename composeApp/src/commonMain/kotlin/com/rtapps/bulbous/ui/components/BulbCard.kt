package com.rtapps.bulbous.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.SignalStrength
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay

/**
 * A card representing a single WiZ bulb in the list.
 * Features animated glow when the bulb is on, signal strength indicator,
 * brightness slider, quick toggle button, and rename menu.
 * Offline bulbs are visually dimmed with disabled controls.
 */
@Composable
fun BulbCard(
    bulb: WizBulb,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onRename: (String) -> Unit,
    onForget: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val sliderInteractionSource = remember { MutableInteractionSource() }
    val isDragged by sliderInteractionSource.collectIsDraggedAsState()
    
    // Local state for smooth slider dragging and to prevent snap-back
    var localDimming by remember(bulb.mac) { mutableIntStateOf(bulb.dimming) }
    var lastInteractionMillis by remember { mutableLongStateOf(0L) }
    
    // Update local state when bulb state changes, but only if not interacting
    LaunchedEffect(bulb.dimming, isDragged) {
        if (!isDragged) {
            // Wait a bit after dragging before accepting remote updates
            // to allow the bulb to process the command and the state to stabilize
            if (lastInteractionMillis > 0L) {
                val timeSinceInteraction = com.rtapps.bulbous.util.currentTimeMillis() - lastInteractionMillis
                if (timeSinceInteraction < 2000L) {
                    delay(2000L - timeSinceInteraction)
                }
            }
            // Re-check after delay
            if (!isDragged) {
                localDimming = bulb.dimming
            }
        }
    }
    
    var showMenu by remember { mutableStateOf(false) }
    
    val glowAlpha by animateFloatAsState(
        targetValue = if (bulb.state) 0.15f else 0f,
        animationSpec = tween(500),
        label = "glow"
    )

    val bulbColor = remember(bulb.state, bulb.r, bulb.g, bulb.b, bulb.temp) {
        getBulbColor(bulb)
    }

    val animatedBulbColor by animateColorAsState(
        targetValue = bulbColor,
        animationSpec = tween(400),
        label = "bulbColor"
    )

    val cardAlpha by animateFloatAsState(
        targetValue = when {
            !bulb.isOnline -> 0.5f
            bulb.state -> 1f
            else -> 0.7f
        },
        animationSpec = tween(300),
        label = "cardAlpha"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .alpha(cardAlpha)
            .shadow(
                elevation = if (bulb.state) 12.dp else 0.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = animatedBulbColor.copy(alpha = glowAlpha * 2),
                spotColor = animatedBulbColor.copy(alpha = glowAlpha * 2)
            )
            .clickable(onClick = {
                haptic.clickFeedback()
                onClick()
            }),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (bulb.state) MaterialTheme.colorScheme.surfaceContainerHigh 
                            else MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Box {
            // Subtle glow overlay when ON
            if (bulb.state) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    animatedBulbColor.copy(alpha = 0.12f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Bulb icon with color preview and soft ring
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(
                                color = if (bulb.state) animatedBulbColor.copy(alpha = 0.15f) 
                                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lightbulb,
                            contentDescription = null,
                            tint = if (bulb.state) animatedBulbColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    // Name + Mode
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = bulb.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = stringResource(Res.string.menu),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.rename)) },
                                    onClick = {
                                        showMenu = false
                                        onRename(bulb.mac)
                                        haptic.lightFeedback()
                                    },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Forget Bulb") },
                                    onClick = {
                                        showMenu = false
                                        onForget(bulb.mac)
                                        haptic.mediumFeedback()
                                    },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) }
                                )
                            }
                        }
                        
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (bulb.state) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(animatedBulbColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = bulb.modeDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (bulb.state) MaterialTheme.colorScheme.primary 
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (bulb.state) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                    }

                    // Power Toggle
                    val toggleInteractionSource = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = { onToggle() },
                        interactionSource = toggleInteractionSource,
                        enabled = bulb.isOnline,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                color = if (!bulb.isOnline) MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                                        else if (bulb.state) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PowerSettingsNew,
                            contentDescription = null,
                            tint = if (bulb.state) MaterialTheme.colorScheme.onPrimary 
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (bulb.isOnline) getSignalIcon(bulb.signalStrength) else Icons.Filled.WifiOff,
                        contentDescription = null,
                        tint = if (bulb.isOnline) getSignalColor(bulb.signalStrength) else Color(0xFF9E9E9E),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (bulb.isOnline) bulb.ip else "Offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (bulb.state) {
                        Text(
                            text = "${localDimming}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Slider(
                    value = localDimming.toFloat(),
                    onValueChange = { value ->
                        val newValue = value.toInt()
                        if (localDimming != newValue) {
                            haptic.lightFeedback()
                        }
                        localDimming = newValue
                        lastInteractionMillis = com.rtapps.bulbous.util.currentTimeMillis()
                        onBrightnessChange(newValue)
                    },
                    valueRange = 10f..100f,
                    enabled = bulb.isOnline && bulb.state,
                    interactionSource = sliderInteractionSource,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Determine the display color for a bulb based on its current state.
 */
private fun getBulbColor(bulb: WizBulb): Color {
    if (!bulb.state) return Color(0xFF9E9E9E) // gray when off

    // RGB mode
    if (bulb.r != null && bulb.g != null && bulb.b != null) {
        return Color((bulb.r!! / 255f).coerceIn(0f, 1f), (bulb.g!! / 255f).coerceIn(0f, 1f), (bulb.b!! / 255f).coerceIn(0f, 1f))
    }

    // Color temperature mode — map kelvin to warm->cool color
    bulb.temp?.let { temp ->
        val t = ((temp - 2200f) / (6500f - 2200f)).coerceIn(0f, 1f)
        return Color(
            red = 1f - t * 0.3f,
            green = 0.8f + t * 0.15f,
            blue = 0.4f + t * 0.6f
        )
    }

    // Default warm amber
    return Color(0xFFFFC107)
}

private fun getSignalIcon(strength: SignalStrength): ImageVector {
    return when (strength) {
        SignalStrength.EXCELLENT -> Icons.Filled.Wifi
        SignalStrength.GOOD -> Icons.Filled.NetworkWifi3Bar
        SignalStrength.FAIR -> Icons.Filled.NetworkWifi1Bar
        SignalStrength.WEAK -> Icons.Filled.WifiOff
    }
}

private fun getSignalColor(strength: SignalStrength): Color {
    return when (strength) {
        SignalStrength.EXCELLENT -> Color(0xFF4CAF50)
        SignalStrength.GOOD -> Color(0xFF8BC34A)
        SignalStrength.FAIR -> Color(0xFF9E9E9E)
        SignalStrength.WEAK -> Color(0xFFF44336)
    }
}



