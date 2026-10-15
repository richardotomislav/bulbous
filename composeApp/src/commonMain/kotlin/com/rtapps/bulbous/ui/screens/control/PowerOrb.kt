package com.rtapps.bulbous.ui.screens.control

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.LocalReduceMotion
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.bulb_off
import bulbous.composeapp.generated.resources.bulb_on
import bulbous.composeapp.generated.resources.turn_off
import bulbous.composeapp.generated.resources.turn_on

/**
 * The power orb: one tap toggles the whole scope. The circle springs between on and off (M3E
 * spatial spring, collapsed to a short tween under reduced motion) and confirms with a haptic;
 * the optimistic state + rollback itself lives in the repository.
 */
@Composable
internal fun PowerOrb(
    isOn: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (isOn) 1f else 0.9f,
        animationSpec = if (reduceMotion) tween(120) else MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "powerOrbScale"
    )

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = {
                haptic.mediumFeedback()
                onToggle()
            },
            modifier = Modifier
                .size(128.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            shape = CircleShape,
            color = if (isOn) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            },
            contentColor = if (isOn) MaterialTheme.colorScheme.primary else BulbousTheme.colors.ink2,
            tonalElevation = Spacing.RaisedElevation
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.PowerSettingsNew,
                    contentDescription = stringResource(
                        if (isOn) Res.string.turn_off else Res.string.turn_on
                    ),
                    modifier = Modifier.size(48.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(Spacing.XS))
        Text(
            text = stringResource(if (isOn) Res.string.bulb_on else Res.string.bulb_off),
            style = MaterialTheme.typography.labelLarge,
            color = BulbousTheme.colors.ink2
        )
    }
}
