package com.rtapps.bulbous.tile

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.rtapps.bulbous.BulbousApplication
import com.rtapps.bulbous.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
class BulbousTileService : TileService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val repository get() = BulbousApplication.instance.repository
    private var listeningJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        
        // Start listening for state changes while tile is visible
        listeningJob?.cancel()
        listeningJob = serviceScope.launch {
            repository.bulbs.collect {
                updateTileState()
            }
        }
        
        updateTileState()
    }

    override fun onStopListening() {
        super.onStopListening()
        listeningJob?.cancel()
        listeningJob = null
    }

    override fun onClick() {
        super.onClick()

        val bulbs = repository.bulbs.value
        serviceScope.launch {
            if (bulbs.isEmpty()) {
                // No bulbs discovered â€” try discovery first
                repository.discoverBulbs()
            }
            
            // Toggle all discovered bulbs
            val currentBulbs = repository.bulbs.value
            if (currentBulbs.isNotEmpty()) {
                repository.toggleAll()
            }
            updateTileState()
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val bulbs = repository.bulbs.value

        if (bulbs.isEmpty()) {
            tile.state = Tile.STATE_INACTIVE
            tile.label = getString(R.string.tile_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.no_bulbs_discovered)
            }
        } else {
            // Tile controls ALL bulbs - show aggregated state
            val allOn = bulbs.all { it.state }
            
            // STATE_ACTIVE = all on, STATE_INACTIVE = at least one off (ready to turn on)
            tile.state = if (allOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            
            tile.label = getString(R.string.tile_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                if (allOn) {
                    tile.subtitle = getString(R.string.bulbs_on, bulbs.size)
                } else {
                    val onCount = bulbs.count { it.state }
                    tile.subtitle = if (onCount == 0) 
                        getString(R.string.bulbs_off, bulbs.size) 
                    else 
                        getString(R.string.bulbs_on_off, onCount, bulbs.size)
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



