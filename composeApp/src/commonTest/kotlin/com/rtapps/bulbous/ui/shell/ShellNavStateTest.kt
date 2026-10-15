package com.rtapps.bulbous.ui.shell

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShellNavStateTest {

    @Test
    fun `pushed route covers the tab and pops back to it`() {
        val nav = ShellNavState()
        assertEquals(ShellTab.Luces, nav.tab)
        assertFalse(nav.isPushed)

        nav.selectTab(ShellTab.Ajustes)
        nav.push(ShellRoute.Control("a8bb50a4f94d"))

        assertEquals(ShellRoute.Control("a8bb50a4f94d"), nav.current)
        assertTrue(nav.isPushed)

        nav.popIfCurrent(ShellRoute.Control("a8bb50a4f94d"))

        assertNull(nav.current)
        assertEquals(ShellTab.Ajustes, nav.tab)
    }

    @Test
    fun `popping a route that is not on top is ignored`() {
        val nav = ShellNavState()
        nav.push(ShellRoute.Manage())
        nav.push(ShellRoute.Control("a8bb50a4f94d"))

        // A stale back press for another Manage section must not pop anything either.
        nav.popIfCurrent(ShellRoute.Manage(ManageSection.AddBulbs))
        nav.popIfCurrent(ShellRoute.Manage())
        assertEquals(ShellRoute.Control("a8bb50a4f94d"), nav.current)

        nav.popIfCurrent(ShellRoute.Control("a8bb50a4f94d"))
        assertEquals(ShellRoute.Manage(), nav.current)

        nav.popIfCurrent(ShellRoute.Manage())
        assertFalse(nav.isPushed)
    }
}
