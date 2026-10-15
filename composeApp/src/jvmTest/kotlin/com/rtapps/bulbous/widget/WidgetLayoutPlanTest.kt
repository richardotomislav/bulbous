package com.rtapps.bulbous.widget

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The widget only ever renders whole rows: a half-visible row at the widget's bottom edge was the
 * device-confirmed bug (Galaxy S25 home screen, 4x2). These sizes are the real ones the One UI
 * launcher reports — 94dp per column, 99.2dp per row.
 */
class WidgetLayoutPlanTest {

    private val outer = 8.dp
    private val gap = 4.dp

    private fun plan(width: Double, height: Double) =
        widgetLayoutPlan(width.dp, height.dp, outer, gap)

    @Test
    fun `a one-row widget drops the header rather than clipping a row`() {
        for (width in listOf(188.0, 282.0, 376.0)) {
            val plan = plan(width, 99.2)
            assertTrue(plan.showHeader.not(), "no room for header + row at ${width}x99.2")
            assertEquals(1, plan.rows, "exactly one complete row")
            assertTrue(fits(plan, height = 99.2, cell = RowHeight), "row must fit: $plan")
        }
    }

    @Test
    fun `a 4x2 shows the header plus one complete tile row`() {
        val plan = plan(376.0, 198.4)
        assertEquals(3, plan.columns)
        assertEquals(1, plan.rows)
        assertTrue(plan.showHeader)
        assertTrue(fits(plan, height = 198.4, cell = TileHeight), "tile row must fit: $plan")
    }

    @Test
    fun `tall widgets stack as many complete rows as they fit`() {
        // 4 columns x 3 rows: header + two tile rows of three.
        val plan = plan(376.0, 297.6)
        assertEquals(3, plan.columns)
        assertEquals(2, plan.rows)
        assertTrue(plan.showHeader)
        assertTrue(fits(plan, height = 297.6, cell = TileHeight), "tile rows must fit: $plan")
    }

    @Test
    fun `no size renders a partial row`() {
        for (columns in 2..4) {
            for (rows in 1..4) {
                val width = columns * 94.0
                val height = rows * 99.2
                val plan = plan(width, height)
                val cell = if (plan.columns > 1) TileHeight else RowHeight
                assertTrue(fits(plan, height, cell), "${width}x$height overflows: $plan")
            }
        }
    }

    private fun fits(plan: WidgetLayoutPlan, height: Double, cell: androidx.compose.ui.unit.Dp): Boolean {
        if (plan.rows == 0) return true
        val header = if (plan.showHeader) HeaderHeight + gap else 0.dp
        val used = header + cell * plan.rows + gap * (plan.rows - 1)
        return used <= height.dp - outer * 2
    }
}
