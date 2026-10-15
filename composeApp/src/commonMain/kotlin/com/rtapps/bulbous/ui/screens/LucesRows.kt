package com.rtapps.bulbous.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.ui.components.BulbGlowDot
import com.rtapps.bulbous.ui.components.BulbousSwitch
import com.rtapps.bulbous.ui.components.LiveBrightnessBar
import com.rtapps.bulbous.ui.components.SelectedCheck
import com.rtapps.bulbous.ui.components.bulbTint
import com.rtapps.bulbous.ui.components.selectionClickable
import com.rtapps.bulbous.ui.components.selectionContainer
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.bulb_offline
import bulbous.composeapp.generated.resources.bulbs_active

/**
 * A Room on the Luces surface: master switch, the visible-member counts and the aggregate
 * brightness bar (one Room = the same lights as its members, so it is always one row).
 *
 * [glowModifier] is the row end of the Luces-to-Control hero morph; pass `Modifier` when nothing
 * should morph.
 */
@Composable
internal fun RoomCard(
    room: WizBulb,
    memberCount: Int,
    memberOnCount: Int,
    isOnline: Boolean,
    isSelected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggle: () -> Unit,
    onDimmingChange: (Int) -> Unit,
    glowModifier: Modifier = Modifier
) {
    val tint = bulbTint(room)
    val subtitle = if (!isOnline) {
        stringResource(Res.string.bulb_offline)
    } else {
        stringResource(Res.string.bulbs_active, memberOnCount, memberCount)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isOnline) 1f else 0.6f)
            .selectionClickable(isSelected, selecting, onClick, onLongClick),
        shape = BulbousShapes.card,
        colors = CardDefaults.cardColors(
            containerColor = selectionContainer(isSelected, MaterialTheme.colorScheme.surfaceContainerHigh)
        )
    ) {
        Column(
            modifier = Modifier.padding(Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.XS)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BulbGlowDot(
                    on = room.state,
                    dimming = room.dimming,
                    color = tint,
                    iconType = room.iconType,
                    size = 44.dp,
                    modifier = glowModifier
                )
                Spacer(modifier = Modifier.width(Spacing.SM))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = BulbousTheme.colors.ink2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isSelected) SelectedCheck()
                BulbousSwitch(
                    checked = room.state,
                    onCheckedChange = {
                        haptic.clickFeedback()
                        onToggle()
                    },
                    enabled = isOnline,
                    contentDescription = room.displayName
                )
            }

            LiveBrightnessBar(
                dimming = room.dimming,
                on = room.state,
                color = tint,
                enabled = isOnline && room.state,
                onDimmingChange = onDimmingChange,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
