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

        serviceScope.launch {
            try {
                var bulbs = repository.bulbs.value
                if (bulbs.isEmpty()) {
                    // Try to discover bulbs if none found
                    repository.discoverBulbs()
                    bulbs = repository.bulbs.value
                }
                
                if (bulbs.isNotEmpty()) {
                    val result = repository.toggleAll()
                    if (result.isFailure) {
                        updateTileWithFailure(result.exceptionOrNull()?.message ?: "Toggle failed")
                    }
                }
                // Always refresh state after interaction
                updateTileState()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                updateTileWithFailure(e.message ?: "Action failed")
            }
        }
    }

    private fun updateTileWithFailure(message: String) {
        val tile = qsTile ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = message
            tile.updateTile()
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val bulbs = repository.bulbs.value

        tile.label = getString(R.string.tile_label)

        if (bulbs.isEmpty()) {
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.no_bulbs_discovered)
            }
        } else {
            val onCount = bulbs.count { it.state }
            val totalCount = bulbs.size
            
            // If any bulb is on, the tile is considered active
            tile.state = if (onCount > 0) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = when {
                    onCount == totalCount -> getString(R.string.tile_all_on)
                    onCount == 0 -> getString(R.string.tile_all_off)
                    else -> getString(R.string.bulbs_on_off, onCount, totalCount)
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



