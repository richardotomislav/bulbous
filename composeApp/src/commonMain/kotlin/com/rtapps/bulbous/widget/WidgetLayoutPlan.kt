package com.rtapps.bulbous.widget

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.theme.Spacing

/**
 * How many whole cells of the home-screen widget fit in the size the launcher handed it.
 *
 * `commonMain`, no Android imports: this is the arithmetic that used to be spread over
 * width/height thresholds in the Glance composable, and jvmTest pins it without an Android host.
 * The device bug it replaces: a row rendered half-visible at the widget's bottom edge, because the
 * layout took a fixed set of rows instead of asking how many fit.
 *
 * Measured sizes (Galaxy S25, One UI): 94dp per column, 99.2dp per row, so a 4x2 widget is
 * 376dp x 198.4dp — header plus one tile row fits there, and a second tile row would be cut off.
 *
 * @param columns entity cells per row: 1 renders full-width rows, 2-3 render tiles.
 * @param rows complete rows that fit. Never a partial one - trim the list to
 *   `rows * columns` instead of letting the last row run past the widget's edge.
 * @param showHeader the header (count + open-app tap) fits above the content.
 */
internal data class WidgetLayoutPlan(
    val columns: Int,
    val rows: Int,
    val showHeader: Boolean
)

/** Header height: the 48dp touch-target floor - the whole row opens the app. */
internal val HeaderHeight = Spacing.XXL

/** Row height: 48dp touch-target floor plus the two-line row's own padding. */
internal val RowHeight = Spacing.XXL + Spacing.Tight

/** Tile height: icon + name + state line + padding, with headroom for a larger font scale. */
internal val TileHeight = 96.dp

/** Narrower than this and a tile's name is mostly ellipsis; full-width rows read better. */
internal val TileMinWidth = 92.dp

private const val MaxColumns = 3

internal fun widgetLayoutPlan(width: Dp, height: Dp, outerPadding: Dp, gap: Dp): WidgetLayoutPlan {
    val content = height - outerPadding * 2
    val columns = (width / TileMinWidth).toInt().coerceIn(1, MaxColumns)
    // Tiles only when a whole tile row fits: the same width is served by rows of half the height.
    if (columns > 1 && rowsThatFit(content, TileHeight, gap) > 0) {
        return plan(columns, content, TileHeight, gap)
    }
    return plan(1, content, RowHeight, gap)
}

private fun plan(columns: Int, content: Dp, cell: Dp, gap: Dp): WidgetLayoutPlan {
    val contentWithHeader = content - HeaderHeight - gap
    val rowsWithHeader = rowsThatFit(contentWithHeader, cell, gap)
    return if (rowsWithHeader > 0) {
        WidgetLayoutPlan(columns, rowsWithHeader, showHeader = true)
    } else {
        // No room for the header and a row: the rows are what the widget is for.
        WidgetLayoutPlan(columns, rowsThatFit(content, cell, gap), showHeader = false)
    }
}

/** Whole [cell]s that fit in [available] with a [gap] between them; 0 when not even one fits. */
internal fun rowsThatFit(available: Dp, cell: Dp, gap: Dp): Int =
    if (available < cell) 0 else ((available + gap) / (cell + gap)).toInt()
