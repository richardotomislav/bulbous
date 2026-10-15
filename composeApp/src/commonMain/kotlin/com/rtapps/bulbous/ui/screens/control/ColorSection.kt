package com.rtapps.bulbous.ui.screens.control

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.components.BulbousGradientSlider
import com.rtapps.bulbous.ui.components.ColorWheel
import com.rtapps.bulbous.ui.components.OneUiDialog
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.close
import bulbous.composeapp.generated.resources.color
import bulbous.composeapp.generated.resources.color_swatch_label
import bulbous.composeapp.generated.resources.color_temperature
import bulbous.composeapp.generated.resources.cool
import bulbous.composeapp.generated.resources.more_colors
import bulbous.composeapp.generated.resources.pick_a_color
import bulbous.composeapp.generated.resources.warm

/** Perceived-luminance cutoff (0-255) above which a swatch needs a dark check glyph. */
private const val LightSwatchLuminance = 186

/** Spoken swatch name: #RRGGBB reads the same in every locale. */
private fun swatchHex(r: Int, g: Int, b: Int): String =
    "#" + listOf(r, g, b).joinToString("") { it.toString(16).uppercase().padStart(2, '0') }

private val PresetColors = listOf(
    Triple(255, 82, 82),
    Triple(255, 152, 0),
    Triple(255, 235, 59),
    Triple(76, 175, 80),
    Triple(33, 150, 243),
    Triple(156, 39, 176)
)

private val ColorWheelSwatchBrush = Brush.sweepGradient(
    listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
)

/** Colored-white half of the Color section: the warm-to-cool ramp on the protocol's 100K step. */
@Composable
internal fun ColorTemperatureBlock(
    temperature: Int,
    minTemp: Int,
    maxTemp: Int,
    enabled: Boolean,
    onTemperatureChange: (Int) -> Unit,
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.color_temperature),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${temperature}K",
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.primary else BulbousTheme.colors.ink3
            )
        }
        BulbousGradientSlider(
            value = temperature.toFloat(),
            onValueChange = { onTemperatureChange(it.toInt()) },
            valueRange = minTemp.toFloat()..maxTemp.toFloat(),
            enabled = enabled,
            interactionSource = interactionSource,
            step = 100f,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.XXS),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(Res.string.warm),
                style = MaterialTheme.typography.labelSmall,
                color = BulbousTheme.colors.ink3
            )
            Text(
                text = stringResource(Res.string.cool),
                style = MaterialTheme.typography.labelSmall,
                color = BulbousTheme.colors.ink3
            )
        }
    }
}

/**
 * RGB half of the Color section: preset swatches plus the wheel for anything else.
 *
 * A [unavailableReason] (a bulb that reports no colour) keeps the section in place, disabled and
 * explained — the caller's [enabled] is ignored in that case.
 */
@Composable
internal fun ColorPresetsBlock(
    red: Int?,
    green: Int?,
    blue: Int?,
    enabled: Boolean,
    isGlassmorphismEnabled: Boolean,
    onColorSelected: (r: Int, g: Int, b: Int) -> Unit,
    modifier: Modifier = Modifier,
    unavailableReason: String? = null
) {
    val active = enabled && unavailableReason == null
    var showWheelDialog by remember { mutableStateOf(false) }
    val currentColor = if (red != null && green != null && blue != null) {
        Color((red / 255f).coerceIn(0f, 1f), (green / 255f).coerceIn(0f, 1f), (blue / 255f).coerceIn(0f, 1f))
    } else {
        MaterialTheme.colorScheme.primary
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(Res.string.color),
            style = MaterialTheme.typography.titleSmall
        )
        unavailableReason?.let { reason ->
            Text(
                text = reason,
                style = MaterialTheme.typography.bodySmall,
                color = BulbousTheme.colors.ink3,
                modifier = Modifier.padding(top = Spacing.XXS)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.XS),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PresetColors.forEach { (r, g, b) ->
                val color = Color(r / 255f, g / 255f, b / 255f)
                val isSelected = red == r && green == g && blue == b
                val swatchLabel = stringResource(Res.string.color_swatch_label, swatchHex(r, g, b))
                // 48dp target around the 40dp circle: the visible size stays as designed.
                Box(
                    modifier = Modifier
                        .size(Spacing.XXL)
                        .selectable(
                            selected = isSelected,
                            enabled = active,
                            role = Role.RadioButton,
                            onClick = {
                                haptic.clickFeedback()
                                onColorSelected(r, g, b)
                            }
                        )
                        .semantics { contentDescription = swatchLabel },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (active) color else color.copy(alpha = 0.3f))
                            .border(
                                width = if (isSelected) 3.dp else 0.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = if (r * 0.299 + g * 0.587 + b * 0.114 > LightSwatchLuminance) Color.Black else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(Spacing.XXL)
                    .clickable(enabled = active) {
                        haptic.clickFeedback()
                        showWheelDialog = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .alpha(if (active) 1f else 0.3f)
                        .clip(CircleShape)
                        .background(ColorWheelSwatchBrush)
                        .border(1.dp, BulbousTheme.colors.chipBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = stringResource(Res.string.more_colors),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    if (showWheelDialog) {
        ColorWheelDialog(
            selectedColor = currentColor,
            enabled = active,
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onColorSelected = onColorSelected,
            onDismiss = { showWheelDialog = false }
        )
    }
}

/**
 * The wheel in a dialog: the "anything else" path of the preset swatches, shared with the Luces
 * bulk bar. Stays open while the color changes (the caller applies live) and is dismissed by the
 * user or by the dialog's own close action.
 */
@Composable
internal fun ColorWheelDialog(
    selectedColor: Color,
    enabled: Boolean,
    isGlassmorphismEnabled: Boolean,
    onColorSelected: (r: Int, g: Int, b: Int) -> Unit,
    onDismiss: () -> Unit
) {
    OneUiDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.pick_a_color),
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ColorWheel(
                    selectedColor = selectedColor,
                    onColorSelected = onColorSelected,
                    enabled = enabled
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(Res.string.close),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    )
}
