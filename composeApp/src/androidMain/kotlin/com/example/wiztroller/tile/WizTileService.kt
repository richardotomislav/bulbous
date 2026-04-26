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
 * Quick Settings TileService for toggling the first discovered WiZ bulb.
 * Appears in the notification shade as a quick toggle tile.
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
        if (bulbs.isEmpty()) {
            // No bulbs discovered — try discovery first, then toggle
            serviceScope.launch {
                repository.discoverBulbs()
                val discovered = repository.bulbs.value
                if (discovered.isNotEmpty()) {
                    repository.toggleBulb(discovered.first().mac)
                }
                updateTileState()
            }
        } else {
            // Toggle the first bulb
            val targetBulb = bulbs.first()
            serviceScope.launch {
                repository.toggleBulb(targetBulb.mac)
                updateTileState()
            }
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val bulbs = repository.bulbs.value

        if (bulbs.isEmpty()) {
            tile.state = Tile.STATE_INACTIVE
            tile.label = "WiZ Light"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "No bulbs"
            }
        } else {
            val bulb = bulbs.first()
            tile.state = if (bulb.state) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = bulb.displayName
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (bulb.state) "${bulb.dimming}%" else "Off"
            }
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
