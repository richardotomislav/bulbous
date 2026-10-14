package com.rtapps.bulbous.ui.shell

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Root tabs: 2 tabs plus a center quick-actions button (redesign brief). */
enum class ShellTab { Luces, Ajustes }

/** Pushed (stacked) destinations — never tabs. */
sealed interface ShellRoute {
    /**
     * Control for one or many targets: a bulb's MAC, a Room id, or the MACs/ids of a
     * multi-selection (#11 pushes the list form from the Luces bulk bar).
     */
    data class Control(val macs: List<String>) : ShellRoute {
        constructor(mac: String) : this(listOf(mac))
    }

    /** Stopgap Manage surface until ticket #14; [startOnAddTab] keeps the "Add bulbs" deep link alive. */
    data class Manage(val startOnAddTab: Boolean = false) : ShellRoute
}

/**
 * Shell navigation state: the selected root tab plus the pushed-route stack. One instance
 * per shell (remembered in `AppShell`); screens navigate by calling into it, the ViewModel
 * no longer owns navigation.
 */
@Stable
class ShellNavState {
    var tab: ShellTab by mutableStateOf(ShellTab.Luces)
        private set

    private val stack = mutableStateListOf<ShellRoute>()

    /** Route on top of the stack, or null while a root tab is showing. */
    val current: ShellRoute? get() = stack.lastOrNull()

    /** True while a pushed route covers the tabs (the bottom bar leaves the screen). */
    val isPushed: Boolean get() = stack.isNotEmpty()

    fun selectTab(tab: ShellTab) {
        this.tab = tab
    }

    fun push(route: ShellRoute) {
        stack.add(route)
    }

    /** Pops only when [route] is still on top, so a screen calling back twice cannot pop twice. */
    fun popIfCurrent(route: ShellRoute) {
        if (current == route) stack.removeLastOrNull()
    }
}
