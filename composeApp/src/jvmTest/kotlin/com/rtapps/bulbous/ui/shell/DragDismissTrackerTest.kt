package com.rtapps.bulbous.ui.shell

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The quick-actions sheet decides dismissal from the sheet's drag offset (see
 * [DragDismissTracker]). Thresholds here are in px at the S25's density: 32.dp is 84px.
 */
class DragDismissTrackerTest {

    @Test
    fun `a short drag leaves the sheet open`() {
        val drag = DragDismissTracker(thresholdPx = 84f)

        assertFalse(drag.accepts(0f), "resting offset is not a dismissal")
        assertFalse(drag.accepts(60f), "60px is under the threshold")
        assertFalse(drag.accepts(20f), "a drag back up is not a dismissal")
    }

    @Test
    fun `a drag past the threshold dismisses once`() {
        val drag = DragDismissTracker(thresholdPx = 84f)
        drag.accepts(0f)

        assertTrue(drag.accepts(84f), "reaching the threshold dismisses")
        assertFalse(drag.accepts(900f), "the same drag must not dismiss twice")
    }

    @Test
    fun `the resting offset is learned while the sheet opens`() {
        val drag = DragDismissTracker(thresholdPx = 84f)

        assertFalse(drag.accepts(2000f), "hidden anchor")
        assertFalse(drag.accepts(1500f), "still animating in")
        assertFalse(drag.accepts(0f), "expanded: this is where the sheet rests")
        assertTrue(drag.accepts(84f), "…and the threshold is measured from there")
    }
}
