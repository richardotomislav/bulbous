package com.rtapps.bulbous.ui.screens.control

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.turn_off
import bulbous.composeapp.generated.resources.turn_on

@Composable
fun PowerSection(
    isOn: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glowAlpha by animateFloatAsState(
        targetValue = if (isOn) 1f else 0f,
        animationSpec = tween(400),
        label = "powerGlow"
    )
    val fillColor by animateColorAsState(
        targetValue = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(400),
        label = "powerFill"
    )
    val glyphColor by animateColorAsState(
        targetValue = if (isOn) MaterialTheme.colorScheme.onPrimary else BulbousTheme.colors.ink2,
        animationSpec = tween(400),
        label = "powerGlyph"
    )
    val glowColor = BulbousTheme.colors.glow

    val interactionSource = remember { MutableInteractionSource() }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> haptic.mediumFeedback()
                is PressInteraction.Release -> haptic.lightFeedback()
                is PressInteraction.Cancel -> haptic.lightFeedback()
            }
        }
    }

    Box(
        modifier = modifier.size(168.dp),
        contentAlignment = Alignment.Center
    ) {
        // Brush remembered and alpha applied in the draw phase (graphicsLayer) so the 400ms
        // glow tween doesn't recompose this scope or reallocate the gradient per frame.
        val glowBrush = remember(glowColor) { Brush.radialGradient(listOf(glowColor, Color.Transparent)) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = glowAlpha }
                .background(brush = glowBrush, shape = CircleShape)
        )
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(fillColor),
            contentAlignment = Alignment.Center
        ) {
            IconButton(
                onClick = onToggle,
                interactionSource = interactionSource,
                modifier = Modifier.fillMaxSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.PowerSettingsNew,
                    contentDescription = stringResource(if (isOn) Res.string.turn_off else Res.string.turn_on),
                    tint = glyphColor,
                    modifier = Modifier.size(56.dp)
                )
            }
        }
    }
}
