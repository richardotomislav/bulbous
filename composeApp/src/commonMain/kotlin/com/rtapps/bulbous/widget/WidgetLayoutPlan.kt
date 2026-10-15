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
 * 376dp x 198.4dp. Cells are planned at [MinCellHeight] - all five entities in two 56dp rows - and
 * then stretched, which is what shows the room and the four bulbs where the old 96dp tile only
 * showed three of them.
 *
 * @param columns entity cells per row: 1 renders full-width cells, 2-3 render tiles.
 * @param rows complete rows the entities need and the widget fits. Never a partial one - trim the
 *   list to `rows * columns` instead of letting the last row run past the widget's edge - and never
 *   a row no entity fills.
 * @param showHeader the header (count + open-app tap) fits above the content.
 * @param cellHeight the height every cell renders at, stretched over the space the rows leave.
 */
internal data class WidgetLayoutPlan(
    val columns: Int,
    val rows: Int,
    val showHeader: Boolean,
    val cellHeight: Dp
) {
    /** A cell below the full tile height reads as the wide shape: icon left, name over state. */
    val compactCells: Boolean get() = cellHeight < MaxCellHeight
}

/** Header height: the 48dp touch-target floor - the whole row opens the app. */
internal val HeaderHeight = Spacing.XXL

/** Shortest cell: the 48dp touch-target floor plus the cell's own padding. Never plan below it. */
internal val MinCellHeight = Spacing.XXL + Spacing.XS

/** Tallest cell: the vertical shape (icon over name over state), with headroom for a larger font scale. */
internal val MaxCellHeight = 96.dp

/** Narrower than this and a cell's name is mostly ellipsis; full-width cells read better. */
internal val CellMinWidth = 92.dp

private const val MaxColumns = 3

/**
 * The plan for the size the launcher handed the widget and the entities there are to show: how
 * many complete cells fit ([MinCellHeight] each), and how tall they may grow to fill the cell.
 */
internal fun widgetLayoutPlan(
    width: Dp,
    height: Dp,
    outerPadding: Dp,
    gap: Dp,
    entityCount: Int
): WidgetLayoutPlan {
    val content = height - outerPadding * 2
    val columns = ((width - outerPadding * 2) / CellMinWidth).toInt().coerceIn(1, MaxColumns)
    val neededRows = ceilDiv(entityCount, columns)
    val contentWithHeader = content - HeaderHeight - gap
    val rowsWithHeader = minOf(rowsThatFit(contentWithHeader, MinCellHeight, gap), neededRows)
    // No room for the header and a row: the rows are what the widget is for, so the header goes.
    val rows = if (rowsWithHeader > 0) {
        rowsWithHeader
    } else {
        minOf(rowsThatFit(content, MinCellHeight, gap), neededRows)
    }
    val available = if (rowsWithHeader > 0) contentWithHeader else content
    return WidgetLayoutPlan(
        columns = columns,
        rows = rows,
        showHeader = rowsWithHeader > 0,
        cellHeight = if (rows == 0) {
            MinCellHeight
        } else {
            ((available - gap * (rows - 1)) / rows).coerceIn(MinCellHeight, MaxCellHeight)
        }
    )
}

/** Whole [cell]s that fit in [available] with a [gap] between them; 0 when not even one fits. */
internal fun rowsThatFit(available: Dp, cell: Dp, gap: Dp): Int =
    if (available < cell) 0 else ((available + gap) / (cell + gap)).toInt()

private fun ceilDiv(count: Int, columns: Int): Int = (count + columns - 1) / columns
