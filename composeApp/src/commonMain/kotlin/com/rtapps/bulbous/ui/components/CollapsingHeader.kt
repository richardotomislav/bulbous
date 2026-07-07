package com.rtapps.bulbous.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing

private val PinnedBarHeight = 56.dp

/**
 * Shared Calm header pattern: a compact pinned bar (title + trailing [actions])
 * whose title fades in as the large in-list title scrolls away. Host the scroll
 * content in [content] and place a [CollapsingHeaderTitle] as the FIRST item of
 * the LazyColumn driving [listState]; the collapse is derived from how far that
 * first item has scrolled. Pass [forceCollapsed] = true whenever [content] is
 * NOT rendering the list attached to [listState] (empty/placeholder states) —
 * a detached LazyListState reports stale layout info, and the pinned bar must
 * show the compact title rather than degrade to floating orphan action icons.
 */
@Composable
fun CollapsingHeader(
    title: String,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    forceCollapsed: Boolean = false,
    onTitleClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit
) {
    val collapseFraction by remember(listState, forceCollapsed) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            when {
                forceCollapsed -> 1f
                layoutInfo.totalItemsCount == 0 -> 1f
                listState.firstVisibleItemIndex > 0 -> 1f
                else -> {
                    val first = layoutInfo.visibleItemsInfo.firstOrNull()
                    val travel = (first?.size ?: 0).coerceAtLeast(1)
                    (listState.firstVisibleItemScrollOffset.toFloat() / travel).coerceIn(0f, 1f)
                }
            }
        }
    }
    // collapseFraction changes on nearly every scroll frame. All reads of it below happen
    // in the DRAW phase (graphicsLayer/drawBehind), so scrolling repaints the header without
    // recomposing it. Only the rarely-flipping clickability boolean stays compositional,
    // wrapped in its own derivedStateOf so it invalidates only at the threshold crossing.
    val pinnedBackground = MaterialTheme.colorScheme.background
    val pinnedSurface = MaterialTheme.colorScheme.surface
    val dividerColor = BulbousTheme.colors.chipBorder
    val titleClickable by remember(listState, forceCollapsed) {
        derivedStateOf { ((collapseFraction - 0.4f) / 0.6f).coerceIn(0f, 1f) > 0f }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(lerp(pinnedBackground, pinnedSurface, collapseFraction))
                }
                .height(PinnedBarHeight)
                .padding(horizontal = Spacing.XXS),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = Spacing.SM)
                    .graphicsLayer { alpha = ((collapseFraction - 0.4f) / 0.6f).coerceIn(0f, 1f) }
                    .then(
                        if (onTitleClick != null) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = titleClickable,
                                onClick = onTitleClick
                            )
                        } else Modifier
                    )
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = BulbousTheme.colors.ink2,
                        maxLines = 1
                    )
                }
            }
            actions()
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(DividerDefaults.Thickness)
                .drawBehind {
                    drawRect(dividerColor.copy(alpha = dividerColor.alpha * collapseFraction))
                }
        )
        content()
    }
}

/**
 * Large expanded title block for [CollapsingHeader]. Place as the first item of
 * the LazyColumn whose [LazyListState] drives the header collapse.
 */
@Composable
fun CollapsingHeaderTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    showChevron: Boolean = onClick != null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            )
            .padding(top = Spacing.XS, bottom = Spacing.XS)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            if (showChevron) {
                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = Spacing.XXS).size(28.dp)
                )
            }
        }
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = BulbousTheme.colors.ink2
            )
        }
    }
}
