package com.rtapps.bulbous.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.util.haptic
import kotlin.math.roundToInt

private val TrackHeight = 14.dp

/** Touch strip around the 14dp track: keeps a comfortable target without a thumbed slider. */
private val TouchHeight = 32.dp

/**
 * Inline gradient brightness bar (official-app inspired): tap or drag anywhere on the track to set
 * the level. The fill tracks the finger while dragging and settles on the live value with the
 * expressive motion spring; an entity that is off shows an empty track.
 *
 * The local level is kept here so dragging never fights the repository's throttled flow — the
 * value resumes following [dimming] as soon as the gesture ends.
 */
@Composable
fun LiveBrightnessBar(
    dimming: Int,
    on: Boolean,
    color: Color,
    enabled: Boolean,
    onDimmingChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    var localDimming by remember { mutableIntStateOf(dimming) }
    LaunchedEffect(dimming) {
        if (!dragging) localDimming = dimming
    }

    var trackWidth by remember { mutableFloatStateOf(1f) }
    val fill by animateFloatAsState(
        targetValue = if (on) (localDimming.toFloat() / WizConstants.MAX_DIMMING).coerceIn(0f, 1f) else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "brightnessFill"
    )

    val setLevel: (Int) -> Unit = { level ->
        val snapped = level.coerceIn(WizConstants.MIN_DIMMING, WizConstants.MAX_DIMMING)
        if (snapped != localDimming) {
            haptic.lightFeedback()
            localDimming = snapped
            onDimmingChange(snapped)
        }
    }
    val levelAtX: (Float) -> Unit = { x ->
        setLevel((x / trackWidth * WizConstants.MAX_DIMMING).roundToInt())
    }

    Box(
        modifier = modifier
            .height(TouchHeight)
            .onSizeChanged { trackWidth = it.width.toFloat().coerceAtLeast(1f) }
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = if (on) localDimming.toFloat() else 0f,
                    range = WizConstants.MIN_DIMMING.toFloat()..WizConstants.MAX_DIMMING.toFloat()
                )
                if (enabled) {
                    setProgress { target -> setLevel(target.roundToInt()); true }
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset -> levelAtX(offset.x) }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        levelAtX(offset.x)
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false }
                ) { change, _ ->
                    change.consume()
                    levelAtX(change.position.x)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(TrackHeight)
                .clip(CircleShape)
                .background(BulbousTheme.colors.trackInactive)
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fill)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                color.copy(alpha = 0.45f),
                                color,
                                Color.White.copy(alpha = 0.85f)
                            )
                        )
                    )
            )
        }
    }
}
