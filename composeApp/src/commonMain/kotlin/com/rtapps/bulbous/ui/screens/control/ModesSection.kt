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
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.LightMode
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.modes
import bulbous.composeapp.generated.resources.light_mode_daylight
import bulbous.composeapp.generated.resources.dim_to_warm
import bulbous.composeapp.generated.resources.light_mode_focus
import bulbous.composeapp.generated.resources.night_light
import bulbous.composeapp.generated.resources.rhythm_preset_chip
import bulbous.composeapp.generated.resources.light_mode_relax
import bulbous.composeapp.generated.resources.light_mode_warm_white

/**
 * Modos de luz: one-tap protocol presets. The highlighted chip is derived from the scope's live
 * state ([LightMode.matches]), so a mode applied from anywhere else lights up here too.
 *
 * [onReactivateRhythm] is non-null only when the scope's bulbs all report the same manufacturer
 * Rhythm preset, and then it is one more chip in the same row — no disabled placeholder when they
 * do not, since a bulb without a preset has nothing to re-activate. Its label names the
 * manufacturer so it never reads as one of the app's modes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ModesSection(
    activeMode: LightMode?,
    enabled: Boolean,
    onModeSelected: (LightMode) -> Unit,
    onReactivateRhythm: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(Res.string.modes),
            style = MaterialTheme.typography.titleSmall
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = Spacing.XXS),
            horizontalArrangement = Arrangement.spacedBy(Spacing.XS)
        ) {
            LightMode.entries.forEach { mode ->
                ToggleButton(
                    checked = mode == activeMode,
                    onCheckedChange = {
                        haptic.clickFeedback()
                        onModeSelected(mode)
                    },
                    enabled = enabled
                ) {
                    Text(
                        text = stringResource(mode.label()),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = Spacing.XXS)
                    )
                }
            }
            onReactivateRhythm?.let { reactivate ->
                ToggleButton(
                    // Never "checked": the bulb reports which preset it follows, not whether it is
                    // following it right now — re-activating is the only thing this chip can say.
                    checked = false,
                    onCheckedChange = {
                        haptic.clickFeedback()
                        reactivate()
                    },
                    enabled = enabled
                ) {
                    Text(
                        text = stringResource(Res.string.rhythm_preset_chip),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = Spacing.XXS)
                    )
                }
            }
        }
    }
}

/** Label of a mode; every value exists in both `values/` and `values-es/`. Shared with Schedules. */
internal fun LightMode.label(): StringResource = when (this) {
    LightMode.WARM_WHITE -> Res.string.light_mode_warm_white
    LightMode.DAYLIGHT -> Res.string.light_mode_daylight
    LightMode.RELAX -> Res.string.light_mode_relax
    LightMode.FOCUS -> Res.string.light_mode_focus
    LightMode.NIGHT -> Res.string.night_light
    LightMode.DIM_TO_WARM -> Res.string.dim_to_warm
}
