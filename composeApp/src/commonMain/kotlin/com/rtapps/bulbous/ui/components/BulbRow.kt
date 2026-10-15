package com.rtapps.bulbous.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.select
import org.jetbrains.compose.resources.stringResource

/**
 * The app's one Bulb row: status glow, name, live state line, inline brightness reading, the
 * selection check, the power switch and the row's own streaming brightness bar.
 *
 * It lives beside the other shared controls rather than inside a screen because every surface
 * listing controllable bulbs renders this row; the Manage surface shows an admin row instead
 * (overflow menu, Hidden marker, IP) and that one is a different component, `ManageBulbRow`.
 *
 * [glowModifier] is the row end of the Luces-to-Control hero morph; pass `Modifier` when nothing
 * should morph.
 */
@Composable
internal fun BulbRow(
    bulb: WizBulb,
    isSelected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggle: () -> Unit,
    onDimmingChange: (Int) -> Unit,
    glowModifier: Modifier = Modifier
) {
    val tint = bulbTint(bulb)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (bulb.isOnline) 1f else 0.6f)
            .selectionClickable(isSelected, selecting, onClick, onLongClick),
        shape = BulbousShapes.card,
        colors = CardDefaults.cardColors(
            containerColor = selectionContainer(isSelected, MaterialTheme.colorScheme.surfaceContainer)
        )
    ) {
        Column(
            modifier = Modifier.padding(Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.XS)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BulbGlowDot(
                    on = bulb.state,
                    dimming = bulb.dimming,
                    color = tint,
                    iconType = bulb.iconType,
                    size = 40.dp,
                    modifier = glowModifier
                )
                Spacer(modifier = Modifier.width(Spacing.SM))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bulb.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = getModeDescription(bulb),
                        style = MaterialTheme.typography.bodySmall,
                        color = BulbousTheme.colors.ink2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (bulb.isOnline && bulb.state) {
                    Text(
                        text = "${bulb.dimming}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(Spacing.XS))
                }
                if (isSelected) SelectedCheck()
                BulbousSwitch(
                    checked = bulb.state,
                    onCheckedChange = {
                        haptic.clickFeedback()
                        onToggle()
                    },
                    enabled = bulb.isOnline,
                    contentDescription = bulb.displayName
                )
            }

            LiveBrightnessBar(
                dimming = bulb.dimming,
                on = bulb.state,
                color = tint,
                enabled = bulb.isOnline && bulb.state,
                onDimmingChange = onDimmingChange,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Shared-element key for the Luces-to-Control hero morph (ADR-0001: "hero morph from a bulb row
 * to the Control screen"). A row registers it on its status glow, Control registers it on its
 * hero; the two ends only have to agree on the key, never on the shape of the screen.
 */
internal fun heroGlowKey(mac: String): String = "hero-glow-$mac"

/**
 * The morph end for one entity: the row's glow shares its bounds with the Control hero for the
 * same [mac]. Returns plain [Modifier] when motion is reduced, so the screen transition still
 * runs but nothing shared animates.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun SharedTransitionScope.heroMorphModifier(
    mac: String,
    animatedVisibilityScope: AnimatedVisibilityScope,
    reduceMotion: Boolean
): Modifier = if (reduceMotion) {
    Modifier
} else {
    Modifier.sharedElement(
        sharedContentState = rememberSharedContentState(heroGlowKey(mac)),
        animatedVisibilityScope = animatedVisibilityScope
    )
}

/** Pick tint + the a11y `selected` state that selection mode gives every row. */
@Composable
internal fun selectionContainer(isSelected: Boolean, rest: Color): Color =
    if (isSelected) MaterialTheme.colorScheme.primaryContainer else rest

@Composable
internal fun SelectedCheck() {
    Icon(
        imageVector = Icons.Filled.Check,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.padding(end = Spacing.XS)
    )
}

/**
 * Tap opens Control — or toggles the pick while selecting; long-press starts selecting
 * (the `Seleccionar` header button is the visible way in, this is the fast one).
 */
@Composable
internal fun Modifier.selectionClickable(
    isSelected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
): Modifier {
    val longPressLabel = stringResource(Res.string.select)
    return this
        .then(if (selecting) Modifier.semantics { selected = isSelected } else Modifier)
        .combinedClickable(
            onLongClickLabel = longPressLabel,
            onClick = {
                haptic.clickFeedback()
                onClick()
            },
            onLongClick = {
                haptic.mediumFeedback()
                onLongClick()
            }
        )
}
