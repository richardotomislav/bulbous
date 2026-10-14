package com.rtapps.bulbous.ui.screens

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LucesSelectionStateTest {

    @Test
    fun `toggle adds a pick then removes it, and empty means not selecting`() {
        val selection = LucesSelectionState()
        assertFalse(selection.isActive)

        selection.toggle("a8bb50a4f94d")
        selection.toggle("020000000003")
        assertTrue(selection.isActive)
        assertEquals(setOf("a8bb50a4f94d", "020000000003"), selection.macs)

        selection.toggle("020000000003")
        assertEquals(setOf("a8bb50a4f94d"), selection.macs)

        selection.toggle("a8bb50a4f94d")
        assertFalse(selection.isActive)
    }

    @Test
    fun `selectAll picks every entity the surface lists`() {
        val selection = LucesSelectionState()
        selection.selectAll(listOf("room_1", "a8bb50a4f94d", "020000000003"))
        assertEquals(setOf("room_1", "a8bb50a4f94d", "020000000003"), selection.macs)

        // Calling it again with a shorter list must not keep the dropped pick around.
        selection.selectAll(listOf("a8bb50a4f94d"))
        assertEquals(setOf("a8bb50a4f94d"), selection.macs)
    }

    @Test
    fun `retain drops picks that left the surface`() {
        val selection = LucesSelectionState()
        selection.selectAll(listOf("a8bb50a4f94d", "020000000003"))

        // Hide/forget one bulb, or switch to a home that does not contain it.
        selection.retain(listOf("020000000003"))
        assertEquals(setOf("020000000003"), selection.macs)

        // An empty surface (home with no visible entity) leaves nothing to act on.
        selection.retain(emptyList())
        assertFalse(selection.isActive)

        // clear() is the explicit exit, not a side effect of retaining.
        selection.selectAll(listOf("a8bb50a4f94d"))
        selection.clear()
        assertFalse(selection.isActive)
    }
}
