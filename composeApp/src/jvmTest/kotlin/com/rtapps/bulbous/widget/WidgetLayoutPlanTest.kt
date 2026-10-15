package com.rtapps.bulbous.widget

import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.theme.Spacing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The widget only ever renders whole rows, never a row no entity fills, and stretches its cells
 * over the height the rows leave. The sizes are the real ones the One UI launcher reports on the
 * Galaxy S25 (94dp per column, 99.2dp per row) with the active home's five entities: one room and
 * four bulbs.
 */
class WidgetLayoutPlanTest {

    private val outer = Spacing.XS // 8dp, what a widget 120dp wide or more gets
    private val gap = Spacing.XXS // 4dp
    private val entities = 5

    private fun plan(width: Double, height: Double, count: Int = entities) =
        widgetLayoutPlan(width.dp, height.dp, outer, gap, count)

    @Test
    fun `a 4x2 shows all five entities as three columns over two rows`() {
        val plan = plan(376.0, 198.4)
        assertEquals(3, plan.columns)
        assertEquals(2, plan.rows)
        assertTrue(plan.showHeader, "the header must survive at 4x2")
        assertTrue(plan.columns * plan.rows >= entities, "six slots for five entities: $plan")
        assertTrue(plan.compactCells, "a cell this short renders the wide shape: $plan")
        assertFits(plan, height = 198.4)
    }

    @Test
    fun `a 4x3 shows all five entities without opening a third row`() {
        val plan = plan(376.0, 297.6)
        assertEquals(3, plan.columns)
        assertEquals(2, plan.rows)
        assertTrue(plan.showHeader)
        assertFits(plan, height = 297.6)
    }

    @Test
    fun `a 4x4 caps its rows at the ones the entities need`() {
        val plan = plan(376.0, 396.8)
        assertEquals(3, plan.columns)
        assertEquals(2, plan.rows)
        assertFits(plan, height = 396.8)
    }

    @Test
    fun `a 2x2 stacks two full-width compact cells under the header`() {
        val plan = plan(188.0, 198.4)
        assertEquals(1, plan.columns)
        assertEquals(2, plan.rows)
        assertTrue(plan.showHeader)
        assertTrue(plan.compactCells)
        assertFits(plan, height = 198.4)
    }

    @Test
    fun `cells stretch over the space the rows leave and stop at the cap`() {
        // 198.4 - 16 outer - 48 header - 4 gap = 130.4 over two rows with a 4dp gap between them.
        assertEquals(63.2f, plan(376.0, 198.4).cellHeight.value, 0.05f)
        // 4x3 and 4x4 hold more than two 96dp rows need: the cap holds instead of stretching on.
        assertEquals(MaxCellHeight, plan(376.0, 297.6).cellHeight)
        assertEquals(MaxCellHeight, plan(376.0, 396.8).cellHeight)
    }

    @Test
    fun `no size renders a partial row, an empty row, or a cell under the touch floor`() {
        for (columns in 2..4) {
            for (rows in 1..4) {
                for (count in 1..entities) {
                    val width = columns * 94.0
                    val height = rows * 99.2
                    val plan = plan(width, height, count)
                    assertTrue(
                        plan.rows <= (count + plan.columns - 1) / plan.columns,
                        "a row no entity fills: $plan for $count entities"
                    )
                    assertTrue(plan.cellHeight >= Spacing.XXL, "under the 48dp touch floor: $plan")
                    assertTrue(plan.cellHeight <= MaxCellHeight, "over the tile cap: $plan")
                    assertFits(plan, height)
                }
            }
        }
    }

    @Test
    fun `a one-row widget drops the header rather than clipping a row`() {
        for (width in listOf(188.0, 282.0, 376.0)) {
            val plan = plan(width, 99.2)
            assertTrue(plan.showHeader.not(), "no room for header + row at ${width}x99.2")
            assertEquals(1, plan.rows, "exactly one complete row")
            assertFits(plan, height = 99.2)
        }
    }

    /** The block a plan renders - header, cells and the gaps between them - fits the widget. */
    private fun assertFits(plan: WidgetLayoutPlan, height: Double) {
        if (plan.rows == 0) return
        val header = if (plan.showHeader) HeaderHeight + gap else 0.dp
        val used = header + plan.cellHeight * plan.rows + gap * (plan.rows - 1)
        assertTrue(used.value <= height - outer.value * 2 + 0.1f, "$plan overflows ${height}dp")
    }
}
