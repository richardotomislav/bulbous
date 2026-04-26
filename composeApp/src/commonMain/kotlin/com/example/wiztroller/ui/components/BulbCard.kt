package com.example.wiztroller.ui.components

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
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.wiztroller.model.SignalStrength
import com.example.wiztroller.model.WizBulb
import com.example.wiztroller.haptic

import androidx.compose.runtime.rememberCoroutineScope
import com.example.wiztroller.twoStepToggle
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.LaunchedEffect

/**
 * A card representing a single WiZ bulb in the list.
 * Features animated glow when the bulb is on, signal strength indicator,
 * brightness slider, quick toggle button, and rename menu.
 */
@Composable
fun BulbCard(
    bulb: WizBulb,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onRename: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    // Local state for smooth slider dragging
    var localDimming by remember(bulb.mac) { mutableStateOf(bulb.dimming) }
    var previousDimming by remember(bulb.mac) { mutableStateOf(bulb.dimming) }
    
    // Update local state only when bulb state changes from the outside
    // This ensures slider syncs but doesn't snap back while dragging
    if (previousDimming != bulb.dimming) {
        localDimming = bulb.dimming
        previousDimming = bulb.dimming
    }
    
    var showMenu by remember { mutableStateOf(false) }
    
    val glowAlpha by animateFloatAsState(
        targetValue = if (bulb.state) 0.15f else 0f,
        animationSpec = tween(500),
        label = "glow"
    )

    val bulbColor = getBulbColor(bulb)

    val animatedBulbColor by animateColorAsState(
        targetValue = bulbColor,
        animationSpec = tween(400),
        label = "bulbColor"
    )

    val cardAlpha by animateFloatAsState(
        targetValue = if (bulb.state) 1f else 0.7f,
        animationSpec = tween(300),
        label = "cardAlpha"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .alpha(cardAlpha)
            .shadow(
                elevation = if (bulb.state) 12.dp else 2.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = animatedBulbColor.copy(alpha = glowAlpha),
                spotColor = animatedBulbColor.copy(alpha = glowAlpha)
            )
            .clickable(onClick = {
                haptic.clickFeedback()
                onClick()
            }),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Box {
             // Subtle gradient glow overlay when ON
             if (bulb.state) {
                 Box(
                     modifier = Modifier
                         .fillMaxWidth()
                         .height(100.dp) // Allow it to be larger since it's an overlay now
                         .background(
                             brush = Brush.verticalGradient(
                                 colors = listOf(
                                     animatedBulbColor.copy(alpha = glowAlpha),
                                     Color.Transparent
                                 )
                             ),
                             shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                         )
                 )
             }

            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Bulb icon with color preview
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = animatedBulbColor.copy(alpha = if (bulb.state) 0.2f else 0.08f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lightbulb,
                        contentDescription = null,
                        tint = if (bulb.state) animatedBulbColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Name + mode info + menu
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bulb.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            
                            // Menu button for rename
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "More options",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            
                            // Dropdown menu
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Rename") },
                                    onClick = {
                                        showMenu = false
                                        onRename(bulb.mac)
                                    haptic.lightFeedback()
                                    }
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bulb.modeDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = " · ${bulb.dimming}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = getSignalIcon(bulb.signalStrength),
                                contentDescription = "Signal: ${bulb.signalStrength}",
                                tint = getSignalColor(bulb.signalStrength),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = bulb.ip,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                    }
                }

                // Power toggle button
                val toggleInteractionSource = remember { MutableInteractionSource() }
                LaunchedEffect(toggleInteractionSource) {
                    toggleInteractionSource.interactions.collect { interaction ->
                        when (interaction) {
                            is PressInteraction.Press -> haptic.mediumFeedback()
                            is PressInteraction.Release -> haptic.lightFeedback()
                            is PressInteraction.Cancel -> haptic.lightFeedback()
                        }
                    }
                }
                
                IconButton(
                    onClick = { onToggle() },
                    interactionSource = toggleInteractionSource,
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            color = if (bulb.state)
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            else
                                MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = if (bulb.state) "Turn off" else "Turn on",
                        tint = if (bulb.state)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant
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
                     onBrightnessChange(newValue)
                 },
                 valueRange = 10f..100f,
                 steps = 89, // 89 steps for smooth 1% increments (90 segments)
                 enabled = bulb.state,
                 modifier = Modifier
                     .fillMaxWidth()
                     .padding(horizontal = 24.dp, vertical = 8.dp)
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
        return Color(bulb.r!! / 255f, bulb.g!! / 255f, bulb.b!! / 255f)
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
        SignalStrength.GOOD -> Icons.Filled.Wifi
        SignalStrength.FAIR -> Icons.Filled.Wifi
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
