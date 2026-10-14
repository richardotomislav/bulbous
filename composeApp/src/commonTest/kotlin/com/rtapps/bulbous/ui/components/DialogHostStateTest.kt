package com.rtapps.bulbous.ui.components

import androidx.compose.runtime.Composable
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DialogHostStateTest {

    @Test
    fun `a second request replaces the shown dialog instead of stacking`() {
        val host = DialogHostState()
        val first: @Composable () -> Unit = {}
        val second: @Composable () -> Unit = {}

        host.show(host.nextId(), first)
        assertTrue(host.isShowing)
        assertSame(first, host.content)

        host.show(host.nextId(), second)
        assertSame(second, host.content)
    }

    @Test
    fun `dismiss of a request that is no longer shown is ignored`() {
        val host = DialogHostState()
        val replacedId = host.nextId()
        val currentId = host.nextId()
        val current: @Composable () -> Unit = {}

        host.show(replacedId) {}
        host.show(currentId, current)

        host.dismiss(replacedId)

        assertSame(current, host.content)
        assertTrue(host.isShowing)
    }

    @Test
    fun `dismissing the shown request empties the host`() {
        val host = DialogHostState()
        val id = host.nextId()
        host.show(id) {}

        host.dismiss(id)

        assertFalse(host.isShowing)
        assertNull(host.content)
    }
}
