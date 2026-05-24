package com.rtapps.bulbous.tile

import android.app.AlertDialog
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
import kotlinx.coroutines.withContext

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
            repository.awaitInitialization()
            repository.bulbs.collect {
                withContext(Dispatchers.Main) {
                    updateTileState()
                }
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

        serviceScope.launch(Dispatchers.Main) {
            withContext(Dispatchers.IO) {
                repository.awaitInitialization()
            }

            val activeHomeId = repository.settings.value.activeHomeId
            val allEntities = repository.bulbs.value.filter { it.homeId == activeHomeId && !it.isHidden }
            
            val groups = allEntities.filter { it.mac.startsWith("group_") }
            val physicalBulbs = allEntities.filter { !it.mac.startsWith("group_") }
            
            if (isLocked) {
                // Locked screen fallback: toggle all physical bulbs directly
                withContext(Dispatchers.IO) {
                    repository.toggleAll()
                }
                updateTileState()
                return@launch
            }
            
            val totalControllableEntities = groups.size + physicalBulbs.size
            if (totalControllableEntities == 1) {
                // Only 1 entity exists: toggle it directly without showing dialog
                val singleEntity = groups.firstOrNull() ?: physicalBulbs.first()
                withContext(Dispatchers.IO) {
                    repository.toggleBulb(singleEntity.mac)
                }
                updateTileState()
            } else if (totalControllableEntities > 1) {
                // Multiple entities: show dialog
                showControlDialog(groups, physicalBulbs)
            } else {
                // No entities: try to discover
                withContext(Dispatchers.IO) {
                    repository.discoverBulbs()
                }
                updateTileState()
            }
        }
    }

    private fun showControlDialog(groups: List<com.rtapps.bulbous.model.WizBulb>, bulbs: List<com.rtapps.bulbous.model.WizBulb>) {
        val builder = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        builder.setTitle("Control WiZ Devices")
        
        val items = mutableListOf<String>()
        val actions = mutableListOf<suspend () -> Result<Unit>>()
        
        // All Bulbs option
        val allOn = bulbs.any { it.state }
        items.add("All Bulbs (${if (allOn) "On" else "Off"})")
        actions.add { repository.toggleAll() }
        
        // Groups
        for (group in groups) {
            items.add("Group: ${group.alias} (${if (group.state) "On" else "Off"})")
            actions.add { repository.toggleBulb(group.mac) }
        }
        
        // Individual Bulbs
        for (bulb in bulbs) {
            items.add("Bulb: ${bulb.alias} (${if (bulb.state) "On" else "Off"})")
            actions.add { repository.toggleBulb(bulb.mac) }
        }
        
        builder.setItems(items.toTypedArray()) { dialog, which ->
            serviceScope.launch {
                try {
                    val result = actions[which]()
                    if (result.isFailure) {
                        updateTileWithFailure(result.exceptionOrNull()?.message ?: "Action failed")
                    }
                    updateTileState()
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    updateTileWithFailure(e.message ?: "Action failed")
                }
            }
            dialog.dismiss()
        }
        
        builder.setNegativeButton("Cancel") { dialog, _ ->
            dialog.dismiss()
        }
        
        val dialog = builder.create()
        showDialog(dialog)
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
        
        if (!repository.isInitialized.value) {
            tile.label = getString(R.string.tile_label)
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Loading..."
            }
            tile.updateTile()
            return
        }

        val activeHomeId = repository.settings.value.activeHomeId
        val allEntities = repository.bulbs.value.filter { it.homeId == activeHomeId && !it.isHidden }
        val physicalBulbs = allEntities.filter { !it.mac.startsWith("group_") }

        tile.label = getString(R.string.tile_label)

        if (physicalBulbs.isEmpty()) {
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.no_bulbs_discovered)
            }
        } else {
            val onCount = physicalBulbs.count { it.state }
            val totalCount = physicalBulbs.size
            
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



