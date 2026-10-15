package com.rtapps.bulbous.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.theme.BulbousTheme

/**
 * Shared One UI 8.5 switch: 51x31dp track, 27dp thumb (One UI spec 2.13 anatomy).
 * Colors come exclusively from the theme (`primary` checked, `switchOff` unchecked)
 * so no call site needs its own `SwitchDefaults.colors(...)` block.
 */
@Composable
fun BulbousSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
    checkedTrackColor: Color = MaterialTheme.colorScheme.primary,
    uncheckedTrackColor: Color = BulbousTheme.colors.switchOff
) {
    // SwitchDefaults.colors(overrides) allocates a fresh SwitchColors on every recomposition
    // of every switch; copy from the theme-cached defaults inside remember instead.
    val baseColors = SwitchDefaults.colors()
    val switchColors = remember(baseColors, checkedTrackColor, uncheckedTrackColor) {
        baseColors.copy(
            checkedThumbColor = Color.White,
            checkedTrackColor = checkedTrackColor,
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = uncheckedTrackColor,
            uncheckedBorderColor = Color.Transparent
        )
    }
    Box(modifier = modifier.size(width = 51.dp, height = 31.dp)) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = switchColors,
            // A switch whose label is a sibling (card row, settings row) is otherwise announced
            // as a bare "switch"; name it with the row's own label.
            modifier = if (contentDescription == null) {
                Modifier
            } else {
                Modifier.semantics { this.contentDescription = contentDescription }
            }
        )
    }
}
