package com.example.wiztroller.tile

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.wiztroller.WizApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Quick Settings TileService for toggling ALL WiZ bulbs.
 * Appears in the notification shade as a quick toggle tile.
 * When tapped, toggles ALL discovered bulbs on/off.
 *
 * API Level: 24+ (TileService)
 */
class WizTileService : TileService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val repository get() = WizApplication.instance.repository

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()

        val bulbs = repository.bulbs.value
        serviceScope.launch {
            if (bulbs.isEmpty()) {
                // No bulbs discovered — try discovery first
                repository.discoverBulbs()
            }
            
            // Toggle all discovered bulbs
            val currentBulbs = repository.bulbs.value
            if (currentBulbs.isNotEmpty()) {
                currentBulbs.forEach { bulb ->
                    repository.toggleBulb(bulb.mac)
                }
            }
            updateTileState()
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val bulbs = repository.bulbs.value

        if (bulbs.isEmpty()) {
            tile.state = Tile.STATE_INACTIVE
            tile.label = "WiZ Lights"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "No bulbs discovered"
            }
        } else {
            // Tile controls ALL bulbs - show aggregated state
            val allOn = bulbs.all { it.state }
            
            // STATE_ACTIVE = all on, STATE_INACTIVE = at least one off (ready to turn on)
            tile.state = if (allOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            
            tile.label = "WiZ Lights"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                if (allOn) {
                    tile.subtitle = "${bulbs.size} on"
                } else {
                    val onCount = bulbs.count { it.state }
                    tile.subtitle = if (onCount == 0) "${bulbs.size} off" else "$onCount/${bulbs.size} on"
                }
            }
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
