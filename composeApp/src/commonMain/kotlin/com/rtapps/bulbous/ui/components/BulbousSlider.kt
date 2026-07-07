package com.rtapps.bulbous.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.TemperatureGradientStops
import com.rtapps.bulbous.util.haptic

private val TrackHeight = 5.dp
private val ThumbSize = 24.dp
private val ThumbBorderWidth = 2.dp

/**
 * Shared One UI 8.5 slider: 5dp pill track, ringed circular thumb.
 * Absorbs the haptic snap/tick logic previously duplicated as
 * `HapticControlSlider` (BulbControlScreen) and the inline sliders in
 * BulbCard/BulbListScreen — value is rounded to the nearest step (or int)
 * and a tick haptic fires only when the rounded value actually changes.
 *
 * Uses M3 `Slider` with custom `thumb`/`track` composables (not full custom
 * gesture handling) to preserve accessibility and the existing
 * InteractionSource snap-back behavior.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulbousSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    step: Float? = null,
    thumbColor: Color = MaterialTheme.colorScheme.primary,
    activeTrackColor: Color = MaterialTheme.colorScheme.primary,
    inactiveTrackColor: Color = BulbousTheme.colors.trackInactive,
    trackBrush: Brush? = null
) {
    Slider(
        value = value,
        onValueChange = { rawValue ->
            val snapped = if (step != null) {
                (kotlin.math.round(rawValue / step) * step).coerceIn(valueRange)
            } else {
                kotlin.math.round(rawValue).coerceIn(valueRange)
            }
            if (value != snapped) {
                haptic.tickFeedback()
            }
            onValueChange(snapped)
        },
        valueRange = valueRange,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier,
        thumb = {
            Box(
                modifier = Modifier
                    .size(ThumbSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        ThumbBorderWidth,
                        if (enabled) thumbColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                        CircleShape
                    )
            )
        },
        track = { sliderState ->
            if (trackBrush != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(TrackHeight)
                        .clip(CircleShape)
                        .background(brush = trackBrush)
                )
            } else {
                SliderDefaults.Track(
                    sliderState = sliderState,
                    modifier = Modifier.height(TrackHeight),
                    colors = SliderDefaults.colors(
                        activeTrackColor = activeTrackColor,
                        inactiveTrackColor = inactiveTrackColor
                    )
                )
            }
        }
    )
}

/**
 * Gradient-track variant for color-temperature control: draws a fixed
 * warm-to-cool gradient (theme [TemperatureGradientStops]) instead of the
 * active/inactive two-tone track, matching the design mock.
 */
@Composable
fun BulbousGradientSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    step: Float? = null,
    thumbColor: Color = MaterialTheme.colorScheme.secondary,
    gradientStops: List<Color> = TemperatureGradientStops
) {
    val trackBrush = remember(gradientStops) { Brush.horizontalGradient(colors = gradientStops) }
    BulbousSlider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        modifier = modifier,
        enabled = enabled,
        interactionSource = interactionSource,
        step = step,
        thumbColor = thumbColor,
        trackBrush = trackBrush
    )
}

/**
 * Shared brightness control built on [BulbousSlider], used by both BulbCard
 * and BulbControlScreen's BrightnessControlCard to eliminate the duplicated
 * brightness-slider implementations.
 */
@Composable
fun BrightnessSliderControl(
    value: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    thumbColor: Color = MaterialTheme.colorScheme.primary,
    activeTrackColor: Color = MaterialTheme.colorScheme.primary,
    inactiveTrackColor: Color = BulbousTheme.colors.trackInactive
) {
    BulbousSlider(
        value = value.toFloat(),
        onValueChange = { onChange(it.toInt()) },
        valueRange = WizConstants.MIN_DIMMING.toFloat()..WizConstants.MAX_DIMMING.toFloat(),
        modifier = modifier,
        enabled = enabled,
        interactionSource = interactionSource,
        thumbColor = thumbColor,
        activeTrackColor = activeTrackColor,
        inactiveTrackColor = inactiveTrackColor
    )
}
