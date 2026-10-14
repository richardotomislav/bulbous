package com.rtapps.bulbous.viewmodel

import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Owns home CRUD, active-home switching, and (virtual) room CRUD — extracted out of
 * [BulbViewModel], which still exposes the SAME public methods (thin delegation) so screens
 * (ManageScreen) keep calling `viewModel.createHome(...)`, `viewModel.deleteRoom(...)`,
 * etc. unchanged.
 *
 * Named `HomeRoomController` (not `HomeRoomManager`) to avoid colliding with
 * [com.rtapps.bulbous.repository.HomeRoomManager], which owns the repository-side
 * home-reassignment/room-CRUD primitives this class calls into.
 *
 * Takes the owning ViewModel's [scope] (so launched work is cancelled with the ViewModel) plus
 * [onError] for cross-cutting error state that still lives on the ViewModel (`_lastError`), so
 * Room-write failures (`createRoom`/`deleteRoom`/`renameRoom`/`assignBulbsToRoom`/`setBulbRoom`)
 * are no longer dropped on the floor.
 */
class HomeRoomController(
    private val repository: BulbRepository,
    private val scope: CoroutineScope,
    private val onError: (WizError) -> Unit
) {
    private val log = AppLogger("HomeRoomController", false)

    fun setActiveHome(homeId: String) {
        scope.launch {
            try {
                repository.updateSettings { it.copy(activeHomeId = homeId) }
                log.i("HomeRoomController", "Active home set to: $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to set active home", null, e)
            }
        }
    }

    fun createHome(name: String, bssid: String? = null, ssid: String? = null) {
        scope.launch {
            try {
                val newHome = WizHome(
                    id = com.rtapps.bulbous.util.currentTimeMillis().toString(),
                    name = name,
                    bssid = bssid,
                    ssid = ssid
                )
                repository.updateSettings { it.copy(homes = it.homes + newHome) }
                log.i("HomeRoomController", "Created home: ${newHome.name} (${newHome.id})")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to create home", null, e)
            }
        }
    }

    fun updateHomeBssid(homeId: String, bssid: String?) {
        scope.launch {
            try {
                repository.updateSettings { current ->
                    current.copy(
                        homes = current.homes.map {
                            if (it.id == homeId) it.copy(bssid = bssid) else it
                        }
                    )
                }
                log.i("HomeRoomController", "Updated BSSID for home $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to update home BSSID", null, e)
            }
        }
    }

    fun updateHomeSsid(homeId: String, ssid: String?) {
        scope.launch {
            try {
                repository.updateSettings { current ->
                    current.copy(
                        homes = current.homes.map {
                            if (it.id == homeId) it.copy(ssid = ssid) else it
                        }
                    )
                }
                log.i("HomeRoomController", "Updated SSID for home $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to update home SSID", null, e)
            }
        }
    }

    fun renameHome(homeId: String, newName: String) {
        scope.launch {
            try {
                repository.updateSettings { current ->
                    current.copy(
                        homes = current.homes.map {
                            if (it.id == homeId) it.copy(name = newName) else it
                        }
                    )
                }
                log.i("HomeRoomController", "Renamed home $homeId to: $newName")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to rename home", null, e)
            }
        }
    }

    fun deleteHome(homeId: String) {
        if (homeId == "default") return
        scope.launch {
            try {
                // Move orphaned bulbs to the default home
                repository.moveBulbsFromHome(homeId, "default")
                // Remove the home from settings
                repository.updateSettings { current ->
                    current.copy(
                        homes = current.homes.filter { it.id != homeId },
                        activeHomeId = if (current.activeHomeId == homeId) "default" else current.activeHomeId
                    )
                }
                log.i("HomeRoomController", "Deleted home: $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to delete home", null, e)
            }
        }
    }

    fun moveBulbToHome(mac: String, homeId: String) {
        scope.launch {
            try {
                repository.updateBulbHome(mac, homeId)
                log.i("HomeRoomController", "Moved bulb $mac to home: $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to move bulb to home", null, e)
            }
        }
    }

    fun createRoom(name: String, bulbMacs: List<String>, iconType: BulbIconType = BulbIconType.CEILING) {
        scope.launch {
            try {
                val result = repository.createRoom(name, bulbMacs, iconType)
                if (result.isFailure) onError(result.exceptionOrNull().asWizError("Failed to create room"))
                else log.i("HomeRoomController", "Created room $name with ${bulbMacs.size} bulbs")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to create room", null, e)
            }
        }
    }

    fun renameRoom(roomId: String, name: String) {
        scope.launch {
            try {
                val result = repository.renameRoom(roomId, name)
                if (result.isFailure) onError(result.exceptionOrNull().asWizError("Failed to rename room"))
                else log.i("HomeRoomController", "Renamed room $roomId to: $name")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to rename room", null, e)
            }
        }
    }

    fun assignBulbsToRoom(roomId: String, bulbMacs: List<String>) {
        scope.launch {
            try {
                val result = repository.assignBulbsToRoom(roomId, bulbMacs)
                if (result.isFailure) onError(result.exceptionOrNull().asWizError("Failed to assign bulbs to room"))
                else log.i("HomeRoomController", "Assigned ${bulbMacs.size} bulbs to room $roomId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to assign bulbs to room", null, e)
            }
        }
    }

    /** Assigns a single bulb to [roomId], or removes it from every Room when [roomId] is null. */
    fun setBulbRoom(mac: String, roomId: String?) {
        scope.launch {
            try {
                val result = repository.setBulbRoom(mac, roomId)
                if (result.isFailure) onError(result.exceptionOrNull().asWizError("Failed to set bulb room"))
                else log.i("HomeRoomController", "Set bulb $mac room to: ${roomId ?: "none"}")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to set bulb room", null, e)
            }
        }
    }

    fun deleteRoom(roomId: String) {
        scope.launch {
            try {
                val result = repository.deleteRoom(roomId)
                if (result.isFailure) onError(result.exceptionOrNull().asWizError("Failed to delete room"))
                else log.i("HomeRoomController", "Deleted room $roomId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to delete room", null, e)
            }
        }
    }

    /** Room errors already carry a [WizError]; wrap anything else so `_lastError` stays typed. */
    private fun Throwable?.asWizError(fallbackMessage: String): WizError =
        this as? WizError ?: WizError.UnknownError(fallbackMessage, this)

    fun updateHomeOrder(homeId: String, newOrder: List<String>) {
        scope.launch {
            try {
                repository.updateSettings { current ->
                    current.copy(
                        homes = current.homes.map {
                            if (it.id == homeId) it.copy(customOrder = newOrder) else it
                        }
                    )
                }
                log.i("HomeRoomController", "Updated custom order for home $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeRoomController", "Failed to update home order", null, e)
            }
        }
    }
}
