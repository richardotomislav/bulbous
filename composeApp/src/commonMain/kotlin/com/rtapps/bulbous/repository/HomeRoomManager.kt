package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.assignBulbs
import com.rtapps.bulbous.util.CommonErrorHandler
import com.rtapps.bulbous.util.currentTimeMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Owns home-reassignment and Room CRUD ([moveBulbsFromHome], [updateBulbHome], [createRoom],
 * [renameRoom], [assignBulbsToRoom], [setBulbRoom], [updateRoom], [deleteRoom]) — extracted out of
 * [BulbRepository], which still exposes these as its own public/override methods (thin delegation)
 * since two of them ([moveBulbsFromHome]/[updateBulbHome]) are part of the
 * [com.rtapps.bulbous.repository.core.BulbStateManager]
 * interface contract.
 *
 * Takes the repository's bulb list/mutex/settings directly (rather than duplicating state) plus
 * callbacks for the two persistence entry points, so all mutations still flow through the SAME
 * source of truth and the SAME debounced-save path the repository already owns.
 */
class HomeRoomManager(
    private val bulbs: MutableStateFlow<List<WizBulb>>,
    private val mutex: Mutex,
    private val settings: MutableStateFlow<AppSettings>,
    private val saveSettings: suspend (AppSettings) -> Result<Unit>,
    private val saveAllBulbs: suspend (List<WizBulb>) -> Result<Unit>
) {
    /** Move all bulbs from one home to another. Used when deleting a home to reassign orphaned bulbs. */
    suspend fun moveBulbsFromHome(fromHomeId: String, toHomeId: String): Result<Unit> = mutex.withLock {
        try {
            bulbs.update { list ->
                list.map { bulb ->
                    if (bulb.homeId == fromHomeId) bulb.copy(homeId = toHomeId) else bulb
                }
            }
            saveAllBulbs(bulbs.value)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("HomeRoomManager", "moveBulbsFromHome", e))
        }
    }

    /** Move a single bulb (or, for a Room id, the Room itself) to a different home. */
    suspend fun updateBulbHome(mac: String, homeId: String): Result<Unit> = mutex.withLock {
        if (WizBulb.isRoomId(mac)) {
            try {
                val currentSettings = settings.value
                val updatedRooms = currentSettings.rooms.map {
                    if (it.id == mac) it.copy(homeId = homeId) else it
                }
                saveSettings(currentSettings.copy(rooms = updatedRooms))
                Result.success(Unit)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("HomeRoomManager", "updateBulbHomeRoom", e))
            }
        } else {
            bulbs.update { list ->
                list.map { bulb ->
                    if (bulb.mac == mac) bulb.copy(homeId = homeId) else bulb
                }
            }
            saveAllBulbs(bulbs.value)
        }
    }

    /** Creates a Room in the active home, taking [bulbMacs] away from whatever Room held them. */
    suspend fun createRoom(
        name: String,
        bulbMacs: List<String>,
        iconType: BulbIconType = BulbIconType.CEILING
    ): Result<Unit> = persistRooms("createRoom") { current ->
        val roomId = uniqueRoomId(current.rooms)
        Result.success(
            current.rooms.assignBulbs(roomId, bulbMacs) + Room(
                id = roomId,
                name = name,
                bulbMacs = bulbMacs.distinct(),
                homeId = current.activeHomeId,
                iconType = iconType
            )
        )
    }

    suspend fun renameRoom(roomId: String, name: String): Result<Unit> = persistRooms("renameRoom") { current ->
        if (current.rooms.none { it.id == roomId }) {
            return@persistRooms Result.failure(WizError.BulbError("Room $roomId not found"))
        }
        Result.success(current.rooms.map { if (it.id == roomId) it.copy(name = name) else it })
    }

    /** Replaces the membership of [roomId]; the macs leave every other Room (one Room per Bulb). */
    suspend fun assignBulbsToRoom(roomId: String, bulbMacs: List<String>): Result<Unit> = persistRooms("assignBulbsToRoom") { current ->
        if (current.rooms.none { it.id == roomId }) {
            return@persistRooms Result.failure(WizError.BulbError("Room $roomId not found"))
        }
        Result.success(current.rooms.assignBulbs(roomId, bulbMacs))
    }

    /**
     * Assigns the single bulb [mac] to [roomId], taking it out of whatever Room held it, or —
     * when [roomId] is null — out of every Room. Succeeds even if no Room currently holds [mac];
     * an unknown [roomId] fails and leaves the Rooms untouched.
     */
    suspend fun setBulbRoom(mac: String, roomId: String?): Result<Unit> = persistRooms("setBulbRoom") { current ->
        when (roomId) {
            null -> Result.success(current.rooms.map { it.copy(bulbMacs = it.bulbMacs.filterNot { m -> m == mac }) })
            else -> {
                val room = current.rooms.firstOrNull { it.id == roomId }
                    ?: return@persistRooms Result.failure(WizError.BulbError("Room $roomId not found"))
                Result.success(current.rooms.assignBulbs(roomId, room.bulbMacs + mac))
            }
        }
    }

    /**
     * Applies [name], [iconType] and the membership of [roomId] in ONE settings write, so a Room
     * edit can neither partially apply nor lose a concurrent rename. Membership goes through
     * [assignBulbs], keeping one Room per Bulb; an unknown [roomId] fails and changes nothing.
     */
    suspend fun updateRoom(
        roomId: String,
        name: String,
        iconType: BulbIconType,
        bulbMacs: List<String>
    ): Result<Unit> = persistRooms("updateRoom") { current ->
        if (current.rooms.none { it.id == roomId }) {
            return@persistRooms Result.failure(WizError.BulbError("Room $roomId not found"))
        }
        val edited = current.rooms.map {
            if (it.id == roomId) it.copy(name = name, iconType = iconType) else it
        }
        Result.success(edited.assignBulbs(roomId, bulbMacs))
    }

    suspend fun deleteRoom(roomId: String): Result<Unit> = persistRooms("deleteRoom") { current ->
        Result.success(current.rooms.filterNot { it.id == roomId })
    }

    /**
     * Millisecond-based ids collide when two Rooms are created in the same millisecond, and a
     * duplicate id would emit two virtual bulbs with the same mac — bump until free.
     */
    private fun uniqueRoomId(existing: List<Room>): String {
        val base = "${WizBulb.ROOM_MAC_PREFIX}${currentTimeMillis()}"
        var id = base
        var suffix = 1
        while (existing.any { it.id == id }) {
            id = "${base}_$suffix"
            suffix++
        }
        return id
    }

    /**
     * Commits [transform]'s new Room list over the current settings and persists it, all under
     * [mutex] so concurrent Room edits cannot derive from a superseded snapshot.
     */
    private suspend fun persistRooms(
        operation: String,
        transform: (AppSettings) -> Result<List<Room>>
    ): Result<Unit> = mutex.withLock {
        try {
            val currentSettings = settings.value
            val rooms = transform(currentSettings).getOrElse { return@withLock Result.failure(it) }
            saveSettings(currentSettings.copy(rooms = rooms))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("HomeRoomManager", operation, e))
        }
    }
}
