package com.rtapps.bulbous.ui.screens.control

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.rtapps.bulbous.ui.components.BrightnessSliderControl
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.brightness

/**
 * Streaming brightness for the Control scope: the percentage under the thumb is local state, the
 * repository call is throttled to ~100ms, and the fill is tinted with what the scope is emitting.
 */
@Composable
internal fun BrightnessSection(
    brightness: Int,
    color: Color,
    onBrightnessChange: (Int) -> Unit,
    enabled: Boolean,
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(Res.string.brightness),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "$brightness%",
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.primary else BulbousTheme.colors.ink3
            )
        }
        BrightnessSliderControl(
            value = brightness,
            onChange = onBrightnessChange,
            enabled = enabled,
            interactionSource = interactionSource,
            thumbColor = color,
            activeTrackColor = color,
            inactiveTrackColor = BulbousTheme.colors.trackInactive,
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.XXS)
        )
    }
}
