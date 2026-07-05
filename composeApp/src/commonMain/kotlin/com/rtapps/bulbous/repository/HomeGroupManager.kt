package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.BulbGroup
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.util.CommonErrorHandler
import com.rtapps.bulbous.util.currentTimeMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Owns home-reassignment and virtual-group CRUD ([moveBulbsFromHome], [updateBulbHome],
 * [createGroup], [deleteGroup]) — extracted out of [BulbRepository], which still exposes these
 * as its own public/override methods (thin delegation) since two of them
 * ([moveBulbsFromHome]/[updateBulbHome]) are part of the [com.rtapps.bulbous.repository.core.BulbStateManager]
 * interface contract.
 *
 * Takes the repository's bulb list/mutex/settings directly (rather than duplicating state) plus
 * callbacks for the two persistence entry points, so all mutations still flow through the SAME
 * source of truth and the SAME debounced-save path the repository already owns.
 */
class HomeGroupManager(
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
            Result.failure(CommonErrorHandler.handleUnknownError("HomeGroupManager", "moveBulbsFromHome", e))
        }
    }

    /** Move a single bulb (or, for a group mac, the group itself) to a different home. */
    suspend fun updateBulbHome(mac: String, homeId: String): Result<Unit> = mutex.withLock {
        if (mac.startsWith(WizBulb.GROUP_MAC_PREFIX)) {
            try {
                val currentSettings = settings.value
                val updatedGroups = currentSettings.groups.map {
                    if (it.id == mac) it.copy(homeId = homeId) else it
                }
                saveSettings(currentSettings.copy(groups = updatedGroups))
                Result.success(Unit)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(CommonErrorHandler.handleUnknownError("HomeGroupManager", "updateBulbHomeGroup", e))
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

    suspend fun createGroup(
        name: String,
        bulbMacs: List<String>,
        iconType: BulbIconType = BulbIconType.CEILING
    ): Result<Unit> = mutex.withLock {
        try {
            val currentSettings = settings.value
            val groupId = "${WizBulb.GROUP_MAC_PREFIX}${currentTimeMillis()}"
            val newGroup = BulbGroup(
                id = groupId,
                name = name,
                bulbMacs = bulbMacs,
                homeId = currentSettings.activeHomeId,
                iconType = iconType
            )
            val updatedGroups = currentSettings.groups + newGroup
            saveSettings(currentSettings.copy(groups = updatedGroups))
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("HomeGroupManager", "createGroup", e))
        }
    }

    suspend fun deleteGroup(groupId: String): Result<Unit> = mutex.withLock {
        try {
            val currentSettings = settings.value
            val updatedGroups = currentSettings.groups.filter { it.id != groupId }
            saveSettings(currentSettings.copy(groups = updatedGroups))
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("HomeGroupManager", "deleteGroup", e))
        }
    }
}
