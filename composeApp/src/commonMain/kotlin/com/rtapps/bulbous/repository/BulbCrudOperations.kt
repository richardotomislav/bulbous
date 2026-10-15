package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.repository.core.BulbPersistence
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.CommonErrorHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Owns the basic bulb CRUD surface (add/update/remove/clear/get) — extracted out of
 * [BulbRepository], which still exposes these as its own `override`/public methods (thin
 * delegation), since several are part of the [com.rtapps.bulbous.repository.core.BulbStateManager]
 * interface contract.
 *
 * Takes the repository's bulb list/mutex/settings directly (rather than duplicating state) plus
 * callbacks for persistence, the bulb-update event stream, and post-add refresh, so every
 * mutation still flows through the SAME source of truth and the SAME debounced-save path the
 * repository already owns.
 */
class BulbCrudOperations(
    private val bulbs: MutableStateFlow<List<WizBulb>>,
    private val mutex: Mutex,
    private val settings: MutableStateFlow<AppSettings>,
    private val bulbUpdates: MutableSharedFlow<WizBulb>,
    private val persistence: BulbPersistence?,
    private val repositoryScope: CoroutineScope,
    private val saveSettings: suspend (AppSettings) -> Result<Unit>,
    private val refreshBulb: suspend (String) -> Result<Unit>,
    /** The repository's single "mutate one bulb by mac" primitive — must be called under [mutex]. */
    private val updateBulbInternal: suspend (String, (WizBulb) -> WizBulb) -> Result<Unit>
) {
    private val logger = AppLogger("BulbCrudOperations")

    /**
     * Load persisted bulbs, merging with current in-memory state to avoid marking already-online
     * bulbs as offline (a bulb discovered/refreshed since app start should keep that status).
     */
    suspend fun loadAllBulbs(): Result<List<WizBulb>> = mutex.withLock {
        try {
            val res = persistence?.loadAllBulbs() ?: Result.success(emptyList())
            if (res.isSuccess) {
                val persistedBulbs = res.getOrThrow()
                val currentBulbs = bulbs.value

                val mergedBulbs = persistedBulbs.map { persisted ->
                    val existing = currentBulbs.find { it.mac == persisted.mac }
                    if (existing != null && existing.isOnline) {
                        // Preserve online status and current IP if we already found it
                        persisted.copy(isOnline = true, ip = existing.ip)
                    } else {
                        persisted
                    }
                }
                bulbs.value = mergedBulbs
                logger.i("BulbCrudOperations", "Loaded ${mergedBulbs.size} bulbs from persistence | ${mergedBulbs.joinToString { "${it.mac}(online=${it.isOnline}, name=${it.displayName})" }}")
            }
            res
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbCrudOperations", "loadAllBulbs", e))
        }
    }

    /** Merged view including virtual Room bulbs — passed in per-call since it depends on [settings] too. */
    suspend fun getBulb(allBulbsView: List<WizBulb>, mac: String): Result<WizBulb> = mutex.withLock {
        allBulbsView.find { it.mac == mac }?.let {
            Result.success(it)
        } ?: Result.failure(WizError.BulbError("Bulb with MAC $mac not found"))
    }

    suspend fun addBulb(bulb: WizBulb): Result<Unit> = mutex.withLock {
        try {
            if (bulbs.value.any { it.mac == bulb.mac }) {
                Result.failure(WizError.BulbError("Bulb with MAC ${bulb.mac} already exists"))
            } else {
                addBulbInternal(bulb)
                Result.success(Unit)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbCrudOperations", "addBulb", e))
        }
    }

    private suspend fun addBulbInternal(bulb: WizBulb) {
        val onlineBulb = bulb.copy(isOnline = true)
        bulbs.update { it + onlineBulb }
        bulbUpdates.emit(onlineBulb)

        // Proactively refresh the newly added bulb to get full capabilities (moduleName, cctRange)
        repositoryScope.launch {
            refreshBulb(onlineBulb.mac)
        }
    }

    /**
     * Add a new bulb or update an existing one by MAC address.
     * Preserves the existing bulb's user-owned fields (alias, homeId, iconType, isHidden) when
     * updating.
     */
    suspend fun addOrUpdateBulb(bulb: WizBulb): Result<Unit> = mutex.withLock {
        try {
            val existingBulb = bulbs.value.find { it.mac == bulb.mac }

            if (existingBulb != null) {
                // Update existing bulb, preserving user-set fields
                val updatedBulb = bulb.copy(
                    alias = bulb.alias.ifBlank { existingBulb.alias },
                    homeId = bulb.homeId.ifBlank { existingBulb.homeId },
                    iconType = if (bulb.iconType == BulbIconType.STANDARD && existingBulb.iconType != BulbIconType.STANDARD) {
                        existingBulb.iconType
                    } else {
                        bulb.iconType
                    },
                    isOnline = true,
                    isHidden = existingBulb.isHidden,
                    hasRgb = bulb.hasRgb ?: existingBulb.hasRgb,
                    hasTemp = bulb.hasTemp ?: existingBulb.hasTemp,
                    cctRange = bulb.cctRange ?: existingBulb.cctRange,
                    moduleName = bulb.moduleName ?: existingBulb.moduleName
                )
                bulbs.update { list ->
                    list.map { if (it.mac == bulb.mac) updatedBulb else it }
                }
                bulbUpdates.emit(updatedBulb)
            } else {
                // Add new bulb
                addBulbInternal(bulb)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbCrudOperations", "addOrUpdateBulb", e))
        }
    }

    /** [allBulbsView] is the virtual-Room-inclusive view, needed only for the Room-id path. */
    suspend fun updateBulb(allBulbsView: List<WizBulb>, mac: String, update: (WizBulb) -> WizBulb): Result<Unit> = mutex.withLock {
        if (WizBulb.isRoomId(mac)) {
            try {
                val currentSettings = settings.value
                val room = currentSettings.rooms.find { it.id == mac }
                    ?: return@withLock Result.failure(WizError.BulbError("Room $mac not found"))

                val currentVirtualBulb = allBulbsView.find { it.mac == mac } ?: WizBulb(
                    ip = "",
                    mac = room.id,
                    alias = room.name,
                    homeId = room.homeId,
                    iconType = room.iconType
                )

                val updatedVirtualBulb = update(currentVirtualBulb)
                val updatedRooms = currentSettings.rooms.map {
                    if (it.id == mac) {
                        it.copy(
                            name = updatedVirtualBulb.alias,
                            iconType = updatedVirtualBulb.iconType,
                            homeId = updatedVirtualBulb.homeId
                        )
                    } else it
                }

                saveSettings(currentSettings.copy(rooms = updatedRooms))
                Result.success(Unit)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("BulbCrudOperations", "updateBulbRoom", e))
            }
        } else {
            updateBulbInternal(mac, update)
        }
    }

    suspend fun removeBulb(mac: String): Result<Unit> = mutex.withLock {
        try {
            if (WizBulb.isRoomId(mac)) {
                val currentSettings = settings.value
                val updatedRooms = currentSettings.rooms.filter { it.id != mac }
                saveSettings(currentSettings.copy(rooms = updatedRooms))
                Result.success(Unit)
            } else {
                val currentBulbs = bulbs.value
                val bulbToRemove = currentBulbs.find { it.mac == mac }

                if (bulbToRemove == null) {
                    return@withLock Result.failure(WizError.BulbError("Bulb with MAC $mac not found"))
                }

                removeBulbInternal(mac)
                Result.success(Unit)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbCrudOperations", "removeBulb", e))
        }
    }

    private suspend fun removeBulbInternal(mac: String) {
        bulbs.update { current -> current.filter { it.mac != mac } }
        persistence?.removeBulb(mac)
    }

    suspend fun clearAllBulbs(): Result<Unit> = mutex.withLock {
        try {
            bulbs.update { emptyList() }
            persistence?.clearAllBulbs()

            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbCrudOperations", "clearAllBulbs", e))
        }
    }
}
