package com.rtapps.bulbous.ui.screens

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rtapps.bulbous.model.WizBulb

/**
 * Multi-selection on the Luces surface: the MACs of the picked Room cards and Bulb rows. Non-empty
 * means selection mode is on and the bulk bar is showing.
 *
 * Lives in the shell, not inside `LucesScreen`, so a push to Control and back keeps the selection
 * and Android back can leave selection mode before it leaves anything else.
 */
@Stable
class LucesSelectionState {
    var macs by mutableStateOf(emptySet<String>())
        private set

    val isActive: Boolean get() = macs.isNotEmpty()

    /** Tap in selection mode, or long-press to enter it. */
    fun toggle(mac: String) {
        macs = if (mac in macs) macs - mac else macs + mac
    }

    /** The explicit `Seleccionar` affordance: selection mode with everything the surface lists. */
    fun selectAll(visible: List<String>) {
        macs = visible.toSet()
    }

    /** Drops picks that left the surface (home switch, bulb hidden or forgotten) — no ghost counts. */
    fun retain(visible: List<String>) {
        val shown = visible.toSet()
        if (!shown.containsAll(macs)) macs = macs intersect shown
    }

    fun clear() {
        macs = emptySet()
    }
}

/**
 * The physical bulbs a pick stands for: a Room pick expands to its visible members, and a pick
 * holding both a Room and one of its members still counts that bulb once — so the bulk bar neither
 * reads as twice the lights nor fans a command out twice.
 */
fun physicalPick(
    pick: Set<String>,
    roomMembers: Map<String, List<WizBulb>>,
    visibleBulbs: List<WizBulb>
): List<WizBulb> {
    val visible = visibleBulbs.associateBy { it.mac }
    return pick
        .flatMap { mac -> roomMembers[mac].orEmpty().map { it.mac }.ifEmpty { listOf(mac) } }
        .distinct()
        .mapNotNull { visible[it] }
}
