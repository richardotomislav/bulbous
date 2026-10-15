package com.rtapps.bulbous.tile

import android.app.AlertDialog
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.rtapps.bulbous.R
import com.rtapps.bulbous.model.rooms
import com.rtapps.bulbous.model.physical
import com.rtapps.bulbous.repository.BulbActionsFacade
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Quick Settings tile for the active home's bulbs and rooms.
 *
 * Tapping the tile toggles the single visible entity directly, opens a picker dialog when there
 * are several (all bulbs, each room, each bulb), and re-discovers when there are none. The status
 * line and the accessibility label come from the same physical-bulb summary (see [describeStatus]).
 *
 * Everything it shows or toggles comes from [BulbActionsFacade]; the repository is only consulted
 * for initialization state and the empty-state re-discovery.
 *
 * API Level: 24+ (TileService)
 */
class BulbousTileService : TileService(), KoinComponent {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val facade: BulbActionsFacade by inject()
    // Only used for isInitialized (tile "Loading..." state) and discoverBulbs() (empty-state
    // rediscovery) — neither is part of the facade's toggle/filter surface.
    private val repository: BulbRepository by inject()
    private var listeningJob: Job? = null
    private val logger = AppLogger("BulbousTileService")

    override fun onStartListening() {
        super.onStartListening()

        // Start listening for state changes while tile is visible
        listeningJob?.cancel()
        listeningJob = serviceScope.launch {
            facade.awaitReady()
            facade.visibleEntities().collect { entities ->
                withContext(Dispatchers.Main) {
                    updateTileState(entities)
                }
            }
        }

        serviceScope.launch {
            val entities = if (repository.isInitialized.value) facade.visibleEntitiesNow() else emptyList()
            withContext(Dispatchers.Main) { updateTileState(entities) }
        }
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
                facade.awaitReady()
            }

            val allEntities = withContext(Dispatchers.IO) { facade.visibleEntitiesNow() }

            val rooms = allEntities.rooms()
            val physicalBulbs = allEntities.physical()

            if (isLocked) {
                // Locked screen fallback: toggle all physical bulbs directly
                publishActionResult(withContext(Dispatchers.IO) { facade.toggleAllVisible() })
                return@launch
            }

            val totalControllableEntities = rooms.size + physicalBulbs.size
            if (totalControllableEntities == 1) {
                // Only 1 entity exists: toggle it directly without showing dialog
                val singleEntity = rooms.firstOrNull() ?: physicalBulbs.first()
                publishActionResult(withContext(Dispatchers.IO) { facade.toggleEntity(singleEntity.mac) })
            } else if (totalControllableEntities > 1) {
                // Multiple entities: show dialog
                showControlDialog(rooms, physicalBulbs)
            } else {
                // No entities: try to discover
                withContext(Dispatchers.IO) {
                    repository.discoverBulbs()
                }
                refreshTileState()
            }
        }
    }

    private fun showControlDialog(rooms: List<com.rtapps.bulbous.model.WizBulb>, bulbs: List<com.rtapps.bulbous.model.WizBulb>) {
        val builder = AlertDialog.Builder(this, R.style.Theme_Bulbous_Dialog)
        builder.setTitle(getString(R.string.tile_dialog_title))

        val items = mutableListOf<String>()
        val actions = mutableListOf<suspend () -> Result<Unit>>()

        // All Bulbs option. The label reads the rule the action follows
        // (GlobalActionExecutor.toggleAll turns everything off only when everything is already
        // on) — `any { it.state }` labelled a mixed set as "All Bulbs (On)".
        val allOn = bulbs.isNotEmpty() && bulbs.all { it.state }
        items.add(getString(if (allOn) R.string.tile_dialog_all_bulbs_on else R.string.tile_dialog_all_bulbs_off))
        actions.add { facade.toggleAllVisible() }

        // Rooms
        for (room in rooms) {
            val stateLabel = getString(if (room.state) R.string.state_on else R.string.state_off)
            items.add(getString(R.string.tile_dialog_room_item, room.displayName, stateLabel))
            actions.add { facade.toggleEntity(room.mac) }
        }

        // Individual Bulbs
        for (bulb in bulbs) {
            val stateLabel = getString(if (bulb.state) R.string.state_on else R.string.state_off)
            items.add(getString(R.string.tile_dialog_bulb_item, bulb.displayName, stateLabel))
            actions.add { facade.toggleEntity(bulb.mac) }
        }

        builder.setItems(items.toTypedArray()) { dialog, which ->
            serviceScope.launch {
                try {
                    publishActionResult(actions[which]())
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    logger.w("BulbousTileService", "Tile action failed", mapOf("error" to e.message.orEmpty()))
                    updateTileWithFailure(getString(R.string.tile_action_failed))
                }
            }
            dialog.dismiss()
        }

        builder.setNegativeButton(getString(R.string.tile_dialog_cancel)) { dialog, _ ->
            dialog.dismiss()
        }

        val dialog = builder.create()
        showDialog(dialog)
    }

    /**
     * Publishes the outcome of a tile action: the refreshed state first, then the localized
     * failure label (if any) so it is not overwritten by that refresh. Every path that acts on the
     * repository — locked, single-entity and picker — goes through here, so a failure is never
     * silently dropped.
     *
     * The failure's own message is the protocol/repository layer's English diagnostics: it goes to
     * the log, not onto the tile label the shade and TalkBack both read (#35).
     */
    private suspend fun publishActionResult(result: Result<Unit>) {
        refreshTileState()
        val cause = result.exceptionOrNull() ?: return
        logger.w("BulbousTileService", "Tile action failed", mapOf("error" to cause.message.orEmpty()))
        updateTileWithFailure(getString(R.string.tile_action_failed))
    }

    /** `qsTile` is a UI object: like every other tile write, this runs on the main thread. */
    private suspend fun updateTileWithFailure(message: String) = withContext(Dispatchers.Main) {
        val tile = qsTile ?: return@withContext
        tile.describeStatus(message)
        tile.updateTile()
    }

    /**
     * Publishes a status line as the API 29+ subtitle plus the accessibility label/state, so
     * TalkBack announces the same status the shade shows instead of only the generic label.
     *
     * The content description and the state description are separate fields of the same
     * accessibility node and are both announced, so the status goes in exactly one of them:
     * [Tile.getStateDescription] where it exists (API 30+), the content description below that.
     */
    private fun Tile.describeStatus(status: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            subtitle = status
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            stateDescription = status
        } else {
            contentDescription = "${getString(R.string.tile_label)}: $status"
        }
    }

    /** Suspends to fetch a fresh snapshot from the facade, then updates the tile on the main thread. */
    private suspend fun refreshTileState() {
        val entities = if (repository.isInitialized.value) {
            withContext(Dispatchers.IO) { facade.visibleEntitiesNow() }
        } else {
            emptyList()
        }
        withContext(Dispatchers.Main) { updateTileState(entities) }
    }

    private fun updateTileState(allEntities: List<com.rtapps.bulbous.model.WizBulb>) {
        val tile = qsTile ?: return

        if (!repository.isInitialized.value) {
            tile.label = getString(R.string.tile_label)
            tile.state = Tile.STATE_INACTIVE
            tile.icon = Icon.createWithResource(this, R.drawable.ic_bulb_outline)
            tile.describeStatus(getString(R.string.tile_loading))
            tile.updateTile()
            return
        }

        val physicalBulbs = allEntities.physical()

        tile.label = getString(R.string.tile_label)

        if (physicalBulbs.isEmpty()) {
            tile.state = Tile.STATE_INACTIVE
            tile.icon = Icon.createWithResource(this, R.drawable.ic_bulb_outline)
            tile.describeStatus(getString(R.string.tile_status_no_bulbs))
        } else {
            val onCount = physicalBulbs.count { it.state }
            val totalCount = physicalBulbs.size
            val anyOn = onCount > 0

            // If any bulb is on, the tile is considered active
            tile.state = if (anyOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            // Without this the shade falls back to the launcher mipmap, which renders as a blob.
            tile.icon = Icon.createWithResource(
                this,
                if (anyOn) R.drawable.ic_bulb else R.drawable.ic_bulb_outline
            )

            tile.describeStatus(
                when {
                    onCount == totalCount -> getString(R.string.tile_status_all_on)
                    onCount == 0 -> getString(R.string.tile_status_all_off)
                    else -> getString(R.string.bulbs_on_off, onCount, totalCount)
                }
            )
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}



