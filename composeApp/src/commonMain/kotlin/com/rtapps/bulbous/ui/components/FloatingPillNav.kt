package com.rtapps.bulbous.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

/** The 3 top-level destinations behind the floating pill. Scenes dropped deliberately (per-bulb, not global). */
enum class PillNavTab { Lights, Manage, Settings }

private data class PillNavItem(
    val tab: PillNavTab,
    val icon: ImageVector,
    val label: String
)

/**
 * Height of the pill itself. Callers combine this with margins to compute the
 * bottom content-clearance for scrollable tab content (see [FloatingPillNavClearance]).
 */
val FloatingPillNavHeight: Dp = 64.dp
private val PillBottomMargin: Dp = 16.dp

/**
 * Total bottom padding tab screens should reserve so their content never sits
 * behind the floating pill: nav height + bottom margin + breathing room.
 */
val FloatingPillNavClearance: Dp = FloatingPillNavHeight + PillBottomMargin + 16.dp

/**
 * Scroll distance (px) over which the pill fully transitions from shown to hidden.
 * Exposed so callers can normalize the raw offset returned by
 * [rememberPillNavScrollConnection] into a 0f..1f `hideProgress`.
 */
const val PillNavHideTravelPx: Float = 300f

/**
 * Remember-able hide-on-scroll-down / reveal-on-scroll-up controller for [FloatingPillNav].
 * Wrap a scrollable tab's own [NestedScrollConnection] chain with the returned connection
 * (or attach it directly via `Modifier.nestedScroll(...)` on the scroll container) so downward
 * drags hide the pill and upward drags reveal it. The returned lambda yields the raw pixel
 * offset in `0f..[PillNavHideTravelPx]`; divide by [PillNavHideTravelPx] for a 0f..1f progress.
 */
@Composable
fun rememberPillNavScrollConnection(): Pair<NestedScrollConnection, () -> Float> {
    var offsetPx by remember { mutableFloatStateOf(0f) }
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: androidx.compose.ui.geometry.Offset,
                source: NestedScrollSource
            ): androidx.compose.ui.geometry.Offset {
                val delta = available.y
                // delta < 0 -> scrolling content up (finger moves up) -> hide pill
                // delta > 0 -> scrolling content down (finger moves down) -> reveal pill
                val newOffset = (offsetPx - delta).coerceIn(0f, PillNavHideTravelPx)
                offsetPx = newOffset
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    return connection to { offsetPx }
}

/**
 * Frosted floating pill navigation bar. Reuses the app-wide glass mechanism
 * (`LocalHazeState` + `Modifier.hazeEffect`, see `OneUiDialog.kt`): real backdrop
 * blur when a [HazeState] is available and glassmorphism is enabled, translucent
 * `surface`-alpha + `chipBorder` fallback otherwise (also used while the pill is
 * actively animating its hide/reveal offset, to avoid blur cost during motion).
 *
 * @param visible false hides the pill entirely (e.g. on detail/control screens).
 * @param hideProgress 0f = fully shown, 1f = fully hidden (driven by scroll offset).
 */
@Composable
fun FloatingPillNav(
    selectedTab: PillNavTab,
    onTabSelected: (PillNavTab) -> Unit,
    visible: Boolean,
    labelLights: String,
    labelManage: String,
    labelSettings: String,
    modifier: Modifier = Modifier,
    hideProgress: Float = 0f,
    isGlassmorphismEnabled: Boolean = true
) {
    val hazeState = LocalHazeState.current
    val clampedHideProgress = hideProgress.coerceIn(0f, 1f)
    val isAnimating = clampedHideProgress > 0.001f && clampedHideProgress < 0.999f

    val alpha by animateFloatAsState(
        targetValue = if (visible) (1f - clampedHideProgress) else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "pillNavAlpha"
    )
    // Slides the pill down by its own travel distance as it hides; fully visible = 0 offset.
    val travel by animateDpAsState(
        targetValue = if (visible) (FloatingPillNavHeight + PillBottomMargin) * clampedHideProgress else FloatingPillNavHeight + PillBottomMargin,
        animationSpec = tween(durationMillis = 200),
        label = "pillNavTravel"
    )

    if (alpha <= 0f && travel >= FloatingPillNavHeight + PillBottomMargin) return

    val items = remember(labelLights, labelManage, labelSettings) {
        listOf(
            PillNavItem(PillNavTab.Lights, Icons.Filled.Lightbulb, labelLights),
            PillNavItem(PillNavTab.Manage, Icons.Filled.Home, labelManage),
            PillNavItem(PillNavTab.Settings, Icons.Filled.Settings, labelSettings)
        )
    }

    val borderColor = BulbousTheme.colors.chipBorder
    val fallbackSurface = BulbousTheme.colors.glassFill

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = PillBottomMargin)
            .alpha(alpha.coerceIn(0f, 1f)),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(horizontal = Spacing.LG)
                .offset(y = travel)
                .height(FloatingPillNavHeight)
                .clip(BulbousShapes.pill)
                .then(
                    if (isGlassmorphismEnabled && hazeState != null && !isAnimating) {
                        Modifier.hazeEffect(state = hazeState, style = HazeStyle.Unspecified) {
                            backgroundColor = fallbackSurface
                            tints = listOf(HazeTint(fallbackSurface))
                            blurRadius = 24.dp
                            noiseFactor = 0.05f
                        }
                    } else {
                        Modifier
                            .background(fallbackSurface)
                            .background(BulbousTheme.colors.glow.copy(alpha = 0.04f))
                    }
                )
                .border(1.dp, borderColor, BulbousShapes.pill),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                PillNavItemView(
                    item = item,
                    isSelected = item.tab == selectedTab,
                    onClick = {
                        if (item.tab != selectedTab) {
                            haptic.clickFeedback()
                            onTabSelected(item.tab)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PillNavItemView(
    item: PillNavItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val backgroundColor = if (isSelected) BulbousTheme.colors.accentWeak else Color.Transparent
    val contentColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .padding(vertical = Spacing.XS, horizontal = Spacing.XXS)
            .clip(BulbousShapes.pill)
            .background(backgroundColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = Spacing.SM, vertical = Spacing.XS),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = contentColor,
                modifier = Modifier
            )
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = contentColor
            )
        }
    }
}

@Composable
private fun MaterialThemeIsDark(): Boolean {
    // Local helper mirroring OneUiDialog's isSystemInDarkTheme() fallback check,
    // kept self-contained so this file doesn't need extra imports wired in App.kt.
    return androidx.compose.foundation.isSystemInDarkTheme()
}
