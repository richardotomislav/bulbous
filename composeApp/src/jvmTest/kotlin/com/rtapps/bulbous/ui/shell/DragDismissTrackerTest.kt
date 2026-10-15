package com.rtapps.bulbous.ui.shell

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The quick-actions sheet dismisses from the drag it applies itself (see [DragDismissTracker]).
 * The threshold here is the sheet's 32.dp at the S25's density: 84px.
 */
class DragDismissTrackerTest {

    @Test
    fun `short drag leaves the sheet open`() {
        val drag = DragDismissTracker(thresholdPx = 84f)

        assertFalse(drag.dragBy(60f), "60px is under the threshold")
        assertEquals(60f, drag.offsetPx, 0f, "the sheet follows the drag by what it has travelled")
        assertFalse(drag.dragBy(20f), "80px is still under the threshold")
        assertEquals(80f, drag.offsetPx, 0f)
    }

    @Test
    fun `drag past the threshold dismisses once`() {
        val drag = DragDismissTracker(thresholdPx = 84f)

        assertTrue(drag.dragBy(84f), "reaching the threshold dismisses")
        assertFalse(drag.dragBy(400f), "the same drag must not dismiss twice")
    }

    @Test
    fun `dragging back up undoes the travel`() {
        val drag = DragDismissTracker(thresholdPx = 84f)
        drag.dragBy(60f)

        assertFalse(drag.dragBy(-200f), "back at rest is not a dismissal")
        assertEquals(0f, drag.offsetPx, 0f, "the sheet never rides above its resting position")
        assertTrue(drag.dragBy(84f), "…and the whole threshold is needed again")
    }

    @Test
    fun `a released drag does not carry into the next one`() {
        val drag = DragDismissTracker(thresholdPx = 84f)
        drag.dragBy(80f)
        drag.release()

        assertEquals(0f, drag.offsetPx, 0f, "the sheet is back at rest")
        assertFalse(drag.dragBy(20f), "20px of travel is not a dismissal")
        assertTrue(drag.dragBy(64f), "the second drag needs its own threshold")
    }

    @Test
    fun `a dismissed sheet keeps the drag it left with`() {
        val drag = DragDismissTracker(thresholdPx = 84f)

        assertTrue(drag.dragBy(90f))
        drag.release()

        assertEquals(90f, drag.offsetPx, 0f, "the sheet leaves from where the finger left it")
        assertFalse(drag.dragBy(90f), "and it is already on its way out")
    }
}
