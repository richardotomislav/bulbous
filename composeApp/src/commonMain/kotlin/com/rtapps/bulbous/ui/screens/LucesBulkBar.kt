package com.rtapps.bulbous.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.ui.components.LiveBrightnessBar
import com.rtapps.bulbous.ui.components.bulbTint
import com.rtapps.bulbous.ui.screens.control.ColorWheelDialog
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.capture_scene_hint
import bulbous.composeapp.generated.resources.color
import bulbous.composeapp.generated.resources.control
import bulbous.composeapp.generated.resources.exit_selection
import bulbous.composeapp.generated.resources.scene
import bulbous.composeapp.generated.resources.scene_saved
import bulbous.composeapp.generated.resources.selected_lights
import bulbous.composeapp.generated.resources.turn_off
import bulbous.composeapp.generated.resources.turn_on

/**
 * The bulk bar for a multi-selection: count, open Control for the whole pick, leave selection,
 * and the operations that don't need a screen of their own — power, brightness, color and Scene
 * capture (spec story 10). Applying a saved Scene to the pick stays on the Control screen this
 * bar feeds, so multi-selection Scene application has exactly one source of truth.
 *
 * It is laid out under the list, never over it, so the root error surface (which takes space in
 * the shell's column) can shrink the list but never cover the bar or its buttons.
 */
@Composable
internal fun BulkSelectionBar(
    selected: List<WizBulb>,
    isCaptured: Boolean,
    isGlassmorphismEnabled: Boolean,
    onControl: () -> Unit,
    onClear: () -> Unit,
    onPower: (Boolean) -> Unit,
    onBrightness: (Int) -> Unit,
    onColor: (Int, Int, Int) -> Unit,
    onCapture: () -> Unit
) {
    val averageDimming = if (selected.isEmpty()) 0 else selected.sumOf { it.dimming } / selected.size
    val tint = selected.firstOrNull()?.let { bulbTint(it) } ?: MaterialTheme.colorScheme.primary
    var showWheelDialog by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = Spacing.RaisedElevation
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.MD, vertical = Spacing.SM),
            verticalArrangement = Arrangement.spacedBy(Spacing.SM)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.selected_lights, selected.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        haptic.mediumFeedback()
                        onControl()
                    },
                    shape = BulbousShapes.pill
                ) {
                    Text(stringResource(Res.string.control))
                }
                IconButton(onClick = { haptic.clickFeedback(); onClear() }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(Res.string.exit_selection)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.SM)) {
                FilledTonalButton(
                    onClick = {
                        haptic.clickFeedback()
                        onPower(true)
                    },
                    modifier = Modifier.weight(1f).height(Spacing.XXL),
                    shape = BulbousShapes.pill
                ) {
                    Text(stringResource(Res.string.turn_on))
                }
                FilledTonalButton(
                    onClick = {
                        haptic.clickFeedback()
                        onPower(false)
                    },
                    modifier = Modifier.weight(1f).height(Spacing.XXL),
                    shape = BulbousShapes.pill
                ) {
                    Text(stringResource(Res.string.turn_off))
                }
            }

            LiveBrightnessBar(
                dimming = averageDimming,
                on = selected.any { it.state },
                color = tint,
                enabled = selected.isNotEmpty(),
                onDimmingChange = onBrightness,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.SM)) {
                FilledTonalButton(
                    onClick = {
                        haptic.clickFeedback()
                        showWheelDialog = true
                    },
                    modifier = Modifier.weight(1f).height(Spacing.XXL),
                    shape = BulbousShapes.pill
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(Spacing.XXS))
                    Text(stringResource(Res.string.color))
                }
                FilledTonalButton(
                    onClick = {
                        haptic.mediumFeedback()
                        onCapture()
                    },
                    modifier = Modifier.weight(1f).height(Spacing.XXL),
                    shape = BulbousShapes.pill
                ) {
                    Icon(
                        imageVector = if (isCaptured) Icons.Filled.Check else Icons.Filled.PhotoCamera,
                        contentDescription = if (isCaptured) {
                            null
                        } else {
                            stringResource(Res.string.capture_scene_hint)
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(Spacing.XXS))
                    Text(
                        text = stringResource(if (isCaptured) Res.string.scene_saved else Res.string.scene)
                    )
                }
            }
        }
    }

    if (showWheelDialog) {
        ColorWheelDialog(
            selectedColor = tint,
            enabled = selected.isNotEmpty(),
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onColorSelected = onColor,
            onDismiss = { showWheelDialog = false }
        )
    }
}
