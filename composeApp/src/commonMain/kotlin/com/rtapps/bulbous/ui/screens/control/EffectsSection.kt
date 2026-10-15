package com.rtapps.bulbous.ui.screens.control

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rtapps.bulbous.model.Effect
import com.rtapps.bulbous.model.EffectSpeed
import com.rtapps.bulbous.model.RunningEffect
import com.rtapps.bulbous.ui.components.BulbousSlider
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.effect_breathing
import bulbous.composeapp.generated.resources.effect_color_cycle
import bulbous.composeapp.generated.resources.effect_pulse
import bulbous.composeapp.generated.resources.effect_speed
import bulbous.composeapp.generated.resources.effect_stop
import bulbous.composeapp.generated.resources.effects

/**
 * Efectos: the running Effect is the repository engine's state — [running] is app-wide (one
 * Effect at a time, whichever screen started it), so coming back to Control after navigating
 * shows it still playing. Tapping the running chip, or Detener, stops it; the slider adjusts
 * the speed from the next frame on.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EffectsSection(
    running: RunningEffect?,
    enabled: Boolean,
    supportsRgb: Boolean,
    onStart: (Effect) -> Unit,
    onStop: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(Res.string.effects),
                style = MaterialTheme.typography.titleSmall
            )
            if (running != null) {
                TextButton(onClick = {
                    haptic.clickFeedback()
                    onStop()
                }) {
                    Text(
                        text = stringResource(Res.string.effect_stop),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = Spacing.XXS),
            horizontalArrangement = Arrangement.spacedBy(Spacing.XS)
        ) {
            Effect.entries.forEach { effect ->
                ToggleButton(
                    checked = running?.effect == effect,
                    onCheckedChange = { checked ->
                        haptic.clickFeedback()
                        if (checked) onStart(effect) else onStop()
                    },
                    // Color cycling needs an RGB-capable scope; breathing/pulse are brightness-only.
                    enabled = enabled && (effect != Effect.COLOR_CYCLE || supportsRgb)
                ) {
                    Text(
                        text = stringResource(effect.label()),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = Spacing.XXS)
                    )
                }
            }
        }
        if (running != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.XS),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(Res.string.effect_speed),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "${(running.speed * 100).roundToInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            BulbousSlider(
                value = running.speed,
                onValueChange = onSpeedChange,
                valueRange = EffectSpeed.MIN..EffectSpeed.MAX,
                step = EffectSpeed.STEP,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Label of an effect; every value exists in both `values/` and `values-es/`. */
private fun Effect.label(): StringResource = when (this) {
    Effect.BREATHING -> Res.string.effect_breathing
    Effect.COLOR_CYCLE -> Res.string.effect_color_cycle
    Effect.PULSE -> Res.string.effect_pulse
}
