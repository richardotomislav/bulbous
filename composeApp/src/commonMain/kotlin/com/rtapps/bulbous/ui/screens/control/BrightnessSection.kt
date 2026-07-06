package com.rtapps.bulbous.ui.screens.control

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.rtapps.bulbous.ui.components.BrightnessSliderControl
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.brightness

/**
 * Shared card scaffold for every control-screen section: one header-row rhythm
 * (ink2 label, optional value text), `card` radius, Spacing-token padding.
 */
@Composable
internal fun ControlSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    valueText: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = BulbousShapes.card,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(modifier = Modifier.padding(Spacing.MD)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = BulbousTheme.colors.ink2
                )
                if (valueText != null) {
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = valueColor
                    )
                }
            }
            Spacer(modifier = Modifier.height(Spacing.SM))
            content()
        }
    }
}

@Composable
fun BrightnessSection(
    brightness: Int,
    onBrightnessChange: (Int) -> Unit,
    enabled: Boolean,
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier
) {
    ControlSectionCard(
        title = stringResource(Res.string.brightness),
        valueText = "$brightness%",
        valueColor = if (enabled) MaterialTheme.colorScheme.primary else BulbousTheme.colors.ink3,
        modifier = modifier
    ) {
        BrightnessSliderControl(
            value = brightness,
            onChange = onBrightnessChange,
            enabled = enabled,
            interactionSource = interactionSource,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
