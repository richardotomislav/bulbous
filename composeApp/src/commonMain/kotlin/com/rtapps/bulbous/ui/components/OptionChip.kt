package com.rtapps.bulbous.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic

/**
 * One pickable option in a chip row — the same ToggleButton the Modos de luz presets use, shared so
 * the light-mode presets, the Schedule editor's pickers and the Timer presets cannot drift apart.
 * Selection is the caller's: this tells it what was tapped, never what is selected.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    ToggleButton(
        checked = selected,
        onCheckedChange = {
            haptic.clickFeedback()
            onClick()
        },
        modifier = modifier,
        enabled = enabled
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(Spacing.XXS))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = Spacing.XXS)
        )
    }
}
