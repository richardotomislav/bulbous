package com.rtapps.bulbous.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.SignalStrength
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.painterResource
import bulbous.composeapp.generated.resources.*

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
    grouped: Boolean = false,
    isLoading: Boolean = false,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onRename: (String) -> Unit,
    onToggleHidden: (String) -> Unit = {},
    onForget: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var showMenu by remember { mutableStateOf(false) }
    val pressInteractionSource = remember { MutableInteractionSource() }
    val isPressed by pressInteractionSource.collectIsPressedAsState()

    val glowAlpha by animateFloatAsState(
        targetValue = if (bulb.state) 1f else 0f,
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
        targetValue = if (bulb.isOnline) 1f else 0.6f,
        animationSpec = tween(300),
        label = "cardAlpha"
    )

    val onWashColor by animateColorAsState(
        targetValue = if (bulb.state) BulbousTheme.colors.accentWeak else Color.Transparent,
        animationSpec = tween(300),
        label = "onWash"
    )
    val rowColor = if (isPressed) MaterialTheme.colorScheme.surfaceContainerHigh else onWashColor

    val baseModifier = modifier
        .fillMaxWidth()
        .alpha(cardAlpha)
        .clickable(
            interactionSource = pressInteractionSource,
            indication = null
        ) {
            haptic.clickFeedback()
            onClick()
        }

    if (grouped) {
        Box(modifier = baseModifier.background(rowColor)) {
            BulbCardContent(
                bulb = bulb,
                isLoading = isLoading,
                animatedBulbColor = animatedBulbColor,
                glowAlpha = glowAlpha,
                showMenu = showMenu,
                onShowMenuChange = { showMenu = it },
                onToggle = onToggle,
                onRename = onRename,
                onToggleHidden = onToggleHidden,
                onForget = onForget,
                onBrightnessChange = onBrightnessChange
            )
        }
    } else {
        Card(
            modifier = baseModifier,
            shape = BulbousShapes.card,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Box(modifier = Modifier.background(rowColor)) {
                BulbCardContent(
                    bulb = bulb,
                    isLoading = isLoading,
                    animatedBulbColor = animatedBulbColor,
                    glowAlpha = glowAlpha,
                    showMenu = showMenu,
                    onShowMenuChange = { showMenu = it },
                    onToggle = onToggle,
                    onRename = onRename,
                    onToggleHidden = onToggleHidden,
                    onForget = onForget,
                    onBrightnessChange = onBrightnessChange
                )
            }
        }
    }
}

@Composable
private fun BulbCardContent(
    bulb: WizBulb,
    isLoading: Boolean,
    animatedBulbColor: Color,
    glowAlpha: Float,
    showMenu: Boolean,
    onShowMenuChange: (Boolean) -> Unit,
    onToggle: () -> Unit,
    onRename: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onForget: (String) -> Unit,
    onBrightnessChange: (Int) -> Unit
) {
    Box {
            Column(
                modifier = Modifier.fillMaxWidth().padding(Spacing.MD)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        // Brush remembered and alpha applied in the draw phase (graphicsLayer)
                        // so the 500ms glow tween doesn't recompose this row or reallocate
                        // the gradient per frame while a bulb toggles.
                        val glowColor = BulbousTheme.colors.glow
                        val glowBrush = remember(glowColor) {
                            Brush.radialGradient(colors = listOf(glowColor, Color.Transparent))
                        }
                        Box(
                            modifier = Modifier
                                .requiredSize(SquircleIconBoxSize.Large + Spacing.MD)
                                .graphicsLayer { alpha = glowAlpha }
                                .background(brush = glowBrush)
                        )
                        SquircleIconBox(
                            size = SquircleIconBoxSize.Large,
                            containerColor = if (bulb.state) animatedBulbColor.copy(alpha = 0.15f)
                                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Icon(
                                painter = getBulbIcon(bulb.iconType),
                                contentDescription = null,
                                tint = if (bulb.state) animatedBulbColor else BulbousTheme.colors.ink3,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(SquircleIconBoxSize.Large - Spacing.XS),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(Spacing.MD))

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
                                onClick = { onShowMenuChange(true) },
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
                                onDismissRequest = { onShowMenuChange(false) }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.rename)) },
                                    onClick = {
                                        onShowMenuChange(false)
                                        onRename(bulb.mac)
                                        haptic.lightFeedback()
                                    },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (bulb.isHidden) stringResource(Res.string.unhide_bulb) else stringResource(Res.string.hide_bulb)) },
                                    onClick = {
                                        onShowMenuChange(false)
                                        onToggleHidden(bulb.mac)
                                        haptic.lightFeedback()
                                    },
                                    leadingIcon = { 
                                        Icon(
                                            if (bulb.isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.forget_bulb)) },
                                    onClick = {
                                        onShowMenuChange(false)
                                        onForget(bulb.mac)
                                        haptic.mediumFeedback()
                                    },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) }
                                )
                            }
                        }
                        
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (bulb.state || !bulb.isOnline) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (bulb.isOnline) animatedBulbColor
                                            else BulbousTheme.colors.statusOffline
                                        )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = getModeDescription(bulb),
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    !bulb.isOnline -> BulbousTheme.colors.statusOffline
                                    bulb.state -> MaterialTheme.colorScheme.primary
                                    else -> BulbousTheme.colors.ink2
                                },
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

                Spacer(modifier = Modifier.height(Spacing.SM))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.XS),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (bulb.isOnline) getSignalIcon(bulb.signalStrength) else Icons.Filled.WifiOff,
                        contentDescription = null,
                        tint = if (bulb.isOnline) getSignalColor(bulb.signalStrength) else BulbousTheme.colors.statusOffline,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (bulb.isOnline) bulb.ip else stringResource(Res.string.bulb_offline),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
                
                androidx.compose.animation.AnimatedVisibility(
                    visible = bulb.isOnline && bulb.state,
                    enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
                ) {
                    BulbBrightnessSlider(
                        bulbDimming = bulb.dimming,
                        isOnline = bulb.isOnline,
                        isStateOn = bulb.state,
                        onBrightnessChange = onBrightnessChange
                    )
                }
            }
        }
    }

/**
 * Returns a localized description of the bulb's current state.
 */
@Composable
fun getModeDescription(bulb: WizBulb): String {
    if (!bulb.isOnline) return stringResource(Res.string.bulb_offline)
    if (!bulb.state) return stringResource(Res.string.bulb_state_off)
    
    if (bulb.sceneId > 0) {
        return when (bulb.sceneId) {
            14 -> stringResource(Res.string.scene_night_light)
            40 -> stringResource(Res.string.scene_dim_to_warm)
            else -> com.rtapps.bulbous.model.WizScene.nameForId(bulb.sceneId)
        }
    }
    
    if (bulb.r != null && bulb.g != null && bulb.b != null) {
        return stringResource(Res.string.rgb_values, bulb.r!!, bulb.g!!, bulb.b!!)
    }
    
    if (bulb.temp != null) {
        return "${bulb.temp}K"
    }
    
    return stringResource(Res.string.bulb_state_on)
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

@Composable
private fun getBulbIcon(iconType: BulbIconType) = when (iconType) {
    BulbIconType.STANDARD -> painterResource(Res.drawable.ic_bulb_standard)
    BulbIconType.CEILING -> painterResource(Res.drawable.ic_bulb_ceiling)
    BulbIconType.FLOOR -> painterResource(Res.drawable.ic_bulb_floor)
    BulbIconType.DESK -> painterResource(Res.drawable.ic_bulb_desk)
    BulbIconType.WALL -> painterResource(Res.drawable.ic_bulb_wall)
    BulbIconType.STRIP -> painterResource(Res.drawable.ic_bulb_strip)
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
@Composable
private fun BulbBrightnessSlider(
    bulbDimming: Int,
    isOnline: Boolean,
    isStateOn: Boolean,
    onBrightnessChange: (Int) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isDragged by interactionSource.collectIsDraggedAsState()
    var localDimming by remember(bulbDimming) { mutableIntStateOf(bulbDimming) }

    LaunchedEffect(bulbDimming) {
        if (!isDragged) {
            localDimming = bulbDimming
        }
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.XS),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.weight(1f))
            if (isStateOn) {
                Text(
                    text = "${localDimming}%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        BrightnessSliderControl(
            value = localDimming,
            onChange = { newValue ->
                if (localDimming != newValue) {
                    haptic.lightFeedback()
                }
                localDimming = newValue
                onBrightnessChange(newValue)
            },
            enabled = isOnline && isStateOn,
            interactionSource = interactionSource,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun GroupCardCompact(
    group: WizBulb,
    grouped: Boolean = false,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val groupColor = remember(group.state, group.r, group.g, group.b, group.temp) {
        getBulbColor(group)
    }

    val animatedColor by animateColorAsState(
        targetValue = groupColor,
        animationSpec = tween(400),
        label = "groupColor"
    )

    val pressInteractionSource = remember { MutableInteractionSource() }
    val isPressed by pressInteractionSource.collectIsPressedAsState()

    val onWashColor by animateColorAsState(
        targetValue = if (group.state) BulbousTheme.colors.accentWeak else Color.Transparent,
        animationSpec = tween(300),
        label = "groupWash"
    )
    val rowColor = if (isPressed) MaterialTheme.colorScheme.surfaceContainerHigh else onWashColor

    val baseModifier = modifier
        .height(72.dp)
        .clickable(
            interactionSource = pressInteractionSource,
            indication = null
        ) {
            haptic.clickFeedback()
            onClick()
        }

    if (grouped) {
        Box(modifier = baseModifier.background(rowColor)) {
            GroupCardCompactContent(group, groupColor, animatedColor, onToggle)
        }
    } else {
        Card(
            modifier = baseModifier,
            shape = BulbousShapes.card,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Box(modifier = Modifier.background(rowColor)) {
                GroupCardCompactContent(group, groupColor, animatedColor, onToggle)
            }
        }
    }
}

@Composable
private fun GroupCardCompactContent(
    group: WizBulb,
    groupColor: Color,
    animatedColor: Color,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.SM),
        verticalAlignment = Alignment.CenterVertically
    ) {
            SquircleIconBox(
                size = SquircleIconBoxSize.Small,
                containerColor = if (group.state) animatedColor.copy(alpha = 0.2f)
                                else MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                Icon(
                    painter = getBulbIcon(group.iconType),
                    contentDescription = null,
                    tint = if (group.state) animatedColor else BulbousTheme.colors.ink3,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(Spacing.XS))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = if (group.state) stringResource(Res.string.bulb_state_on) else stringResource(Res.string.bulb_state_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (group.state) MaterialTheme.colorScheme.primary else BulbousTheme.colors.ink2,
                    maxLines = 1
                )
            }
            
            IconButton(
                onClick = { 
                    haptic.clickFeedback()
                    onToggle() 
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PowerSettingsNew,
                    contentDescription = null,
                    tint = if (group.state) MaterialTheme.colorScheme.primary 
                           else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
}
