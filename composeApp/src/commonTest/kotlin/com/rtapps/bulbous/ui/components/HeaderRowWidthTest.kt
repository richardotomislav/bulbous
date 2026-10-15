package com.rtapps.bulbous.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The widths a header row splits between its leading label and its trailing action (#37). The
 * numbers are the ones the two failing headers measured on the device at One UI's maximum font
 * scale (360dp wide, 16dp of side padding, so a 328dp row): chip 199 + refresh-and-label 151, and
 * "Todas las bombillas" 209 + "Reordenar bombillas" 137. Whether the labels then *render* on those
 * widths is a device fact — the layout test beside this one measures it.
 */
class HeaderRowWidthTest {

    @Test
    fun `with room for both, the leading label keeps its one line`() {
        // Default scale: chip 163dp, refresh and Gestionar 137dp.
        assertEquals(163, leadingWidth(available = 328, leadingOneLine = 163, trailingNeeds = 137))
    }

    @Test
    fun `the trailing action keeps the width its own longest word needs`() {
        // Maximum scale, Luces: the chip yields the 151dp the refresh and "Gestionar" need.
        assertEquals(177, leadingWidth(available = 328, leadingOneLine = 199, trailingNeeds = 151))
        // Maximum scale, Manage: the heading yields the 137dp "Reordenar bombillas" needs.
        assertEquals(191, leadingWidth(available = 328, leadingOneLine = 209, trailingNeeds = 137))
    }

    @Test
    fun `a row narrower than the two labels still hands the action its minimum`() {
        val leading = leadingWidth(available = 260, leadingOneLine = 209, trailingNeeds = 137)
        assertEquals(123, leading)
        assertTrue(260 - leading >= 137, "the action keeps its own width even in a cramped row")
    }

    @Test
    fun `a row too narrow for either label never asks for a negative width`() {
        assertEquals(0, leadingWidth(available = 100, leadingOneLine = 209, trailingNeeds = 137))
    }
}
