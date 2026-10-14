package com.rtapps.bulbous.ui.screens

import com.rtapps.bulbous.model.WizBulb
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

    @Test
    fun `a pick resolves to physical bulbs, with a Room expanded and deduplicated`() {
        val bulbA = WizBulb(ip = "192.0.2.11", mac = "020000000001")
        val bulbB = WizBulb(ip = "192.0.2.12", mac = "020000000002")
        val bulbC = WizBulb(ip = "192.0.2.10", mac = "020000000003")
        val room = WizBulb(ip = "0.0.0.0", mac = "room_1")
        val visible = listOf(room, bulbA, bulbB, bulbC)
        val roomMembers = mapOf("room_1" to listOf(bulbA, bulbB))

        // A Room pick is its members, not the Room's virtual bulb.
        assertEquals(listOf(bulbA, bulbB), physicalPick(setOf("room_1"), roomMembers, visible))

        // Room + one of its own members + an unrelated bulb: each light once, in pick order.
        assertEquals(
            listOf(bulbA, bulbB, bulbC),
            physicalPick(setOf("room_1", "020000000001", "020000000003"), roomMembers, visible)
        )

        // A pick whose entity is gone (hidden bulb, other home) contributes nothing.
        assertEquals(emptyList(), physicalPick(setOf("f0f0f0f0f0f0"), roomMembers, visible))
    }
}
