package com.rtapps.bulbous.ui.screens.control

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.components.BulbousSwitch
import com.rtapps.bulbous.ui.components.SquircleIconBox
import com.rtapps.bulbous.ui.components.SquircleIconBoxSize
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.dim_to_warm
import bulbous.composeapp.generated.resources.dim_to_warm_short_description
import bulbous.composeapp.generated.resources.minimal_energy_mode
import bulbous.composeapp.generated.resources.modes
import bulbous.composeapp.generated.resources.night_light

@Composable
fun ModesSection(
    nightLightActive: Boolean,
    dimToWarmActive: Boolean,
    enabled: Boolean,
    onNightLightChange: (Boolean) -> Unit,
    onDimToWarmChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    ControlSectionCard(
        title = stringResource(Res.string.modes),
        modifier = modifier
    ) {
        ModeRow(
            icon = Icons.Default.NightsStay,
            title = stringResource(Res.string.night_light),
            subtitle = stringResource(Res.string.minimal_energy_mode),
            checked = nightLightActive,
            enabled = enabled,
            onCheckedChange = onNightLightChange
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = Spacing.XS),
            color = BulbousTheme.colors.chipBorder
        )
        ModeRow(
            icon = Icons.Default.WbTwilight,
            title = stringResource(Res.string.dim_to_warm),
            subtitle = stringResource(Res.string.dim_to_warm_short_description),
            checked = dimToWarmActive,
            enabled = enabled,
            onCheckedChange = onDimToWarmChange
        )
    }
}

@Composable
private fun ModeRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.XS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SquircleIconBox(
            size = SquircleIconBoxSize.Small,
            containerColor = if (checked) BulbousTheme.colors.accentWeak else MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) MaterialTheme.colorScheme.primary else BulbousTheme.colors.ink2,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(Spacing.SM))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = BulbousTheme.colors.ink2
            )
        }
        Spacer(modifier = Modifier.width(Spacing.SM))
        BulbousSwitch(
            checked = checked,
            onCheckedChange = { newValue ->
                haptic.clickFeedback()
                onCheckedChange(newValue)
            },
            enabled = enabled
        )
    }
}
