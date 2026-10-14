package com.rtapps.bulbous.ui.screens.control

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.LocalReduceMotion

/**
 * The Control hero: a glow tinted with the light's own output and scaled by its brightness, so the
 * screen shows what the target is emitting rather than decorating it. The gradient is keyed on the
 * emitted color and the animation only touches layer alpha, so a streaming brightness never
 * reallocates a brush or recomposes the glow scope.
 */
@Composable
internal fun HeroGlow(
    isOn: Boolean,
    brightness: Int,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 190.dp
) {
    val reduceMotion = LocalReduceMotion.current
    val lightColor = if (isOn) color else BulbousTheme.colors.ink3
    val glow = remember(lightColor) {
        Brush.radialGradient(
            listOf(
                lightColor.copy(alpha = 0.85f),
                lightColor.copy(alpha = 0.25f),
                Color.Transparent
            )
        )
    }
    val intensity by animateFloatAsState(
        targetValue = if (isOn) 0.35f + 0.65f * (brightness.coerceIn(0, 100) / 100f) else 0.35f,
        animationSpec = if (reduceMotion) tween(200) else MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "heroGlowIntensity"
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer { alpha = intensity }
                .background(brush = glow, shape = CircleShape)
        )
        Icon(
            imageVector = Icons.Filled.Lightbulb,
            contentDescription = null,
            tint = if (isOn) MaterialTheme.colorScheme.onSurface else BulbousTheme.colors.ink3,
            modifier = Modifier.size(size * 0.3f)
        )
    }
}
