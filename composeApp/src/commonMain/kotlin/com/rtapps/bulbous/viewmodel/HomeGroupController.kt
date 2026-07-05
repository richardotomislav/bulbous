package com.rtapps.bulbous.viewmodel

import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Owns home CRUD, active-home switching, and (virtual) group CRUD — extracted out of
 * [BulbViewModel], which still exposes the SAME public methods (thin delegation) so screens
 * (ManageBulbsScreen) keep calling `viewModel.createHome(...)`, `viewModel.deleteGroup(...)`,
 * etc. unchanged.
 *
 * Named `HomeGroupController` (not `HomeGroupManager`) to avoid colliding with
 * [com.rtapps.bulbous.repository.HomeGroupManager], which owns the repository-side
 * home-reassignment/group-CRUD primitives this class calls into.
 *
 * Takes the owning ViewModel's [scope] (so launched work is cancelled with the ViewModel).
 */
class HomeGroupController(
    private val repository: BulbRepository,
    private val scope: CoroutineScope
) {
    private val log = AppLogger("HomeGroupController", false)

    fun setActiveHome(homeId: String) {
        scope.launch {
            try {
                val current = repository.settings.value
                repository.updateSettings(current.copy(activeHomeId = homeId))
                log.i("HomeGroupController", "Active home set to: $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeGroupController", "Failed to set active home", null, e)
            }
        }
    }

    fun createHome(name: String, bssid: String? = null, ssid: String? = null) {
        scope.launch {
            try {
                val current = repository.settings.value
                val newHome = WizHome(
                    id = com.rtapps.bulbous.util.currentTimeMillis().toString(),
                    name = name,
                    bssid = bssid,
                    ssid = ssid
                )
                val updated = current.copy(homes = current.homes + newHome)
                repository.updateSettings(updated)
                log.i("HomeGroupController", "Created home: ${newHome.name} (${newHome.id})")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeGroupController", "Failed to create home", null, e)
            }
        }
    }

    fun updateHomeBssid(homeId: String, bssid: String?) {
        scope.launch {
            try {
                val current = repository.settings.value
                val updated = current.copy(
                    homes = current.homes.map {
                        if (it.id == homeId) it.copy(bssid = bssid) else it
                    }
                )
                repository.updateSettings(updated)
                log.i("HomeGroupController", "Updated BSSID for home $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeGroupController", "Failed to update home BSSID", null, e)
            }
        }
    }

    fun updateHomeSsid(homeId: String, ssid: String?) {
        scope.launch {
            try {
                val current = repository.settings.value
                val updated = current.copy(
                    homes = current.homes.map {
                        if (it.id == homeId) it.copy(ssid = ssid) else it
                    }
                )
                repository.updateSettings(updated)
                log.i("HomeGroupController", "Updated SSID for home $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeGroupController", "Failed to update home SSID", null, e)
            }
        }
    }

    fun renameHome(homeId: String, newName: String) {
        scope.launch {
            try {
                val current = repository.settings.value
                val updated = current.copy(
                    homes = current.homes.map {
                        if (it.id == homeId) it.copy(name = newName) else it
                    }
                )
                repository.updateSettings(updated)
                log.i("HomeGroupController", "Renamed home $homeId to: $newName")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeGroupController", "Failed to rename home", null, e)
            }
        }
    }

    fun deleteHome(homeId: String) {
        if (homeId == "default") return
        scope.launch {
            try {
                val current = repository.settings.value
                // Move orphaned bulbs to the default home
                repository.moveBulbsFromHome(homeId, "default")
                // Remove the home from settings
                val updatedHomes = current.homes.filter { it.id != homeId }
                val updatedActiveId = if (current.activeHomeId == homeId) "default" else current.activeHomeId
                repository.updateSettings(current.copy(homes = updatedHomes, activeHomeId = updatedActiveId))
                log.i("HomeGroupController", "Deleted home: $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeGroupController", "Failed to delete home", null, e)
            }
        }
    }

    fun moveBulbToHome(mac: String, homeId: String) {
        scope.launch {
            try {
                repository.updateBulbHome(mac, homeId)
                log.i("HomeGroupController", "Moved bulb $mac to home: $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeGroupController", "Failed to move bulb to home", null, e)
            }
        }
    }

    fun createGroup(name: String, bulbMacs: List<String>, iconType: BulbIconType = BulbIconType.CEILING) {
        scope.launch {
            try {
                repository.createGroup(name, bulbMacs, iconType)
                log.i("HomeGroupController", "Created group $name with ${bulbMacs.size} bulbs")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeGroupController", "Failed to create group", null, e)
            }
        }
    }

    fun deleteGroup(groupId: String) {
        scope.launch {
            try {
                repository.deleteGroup(groupId)
                log.i("HomeGroupController", "Deleted group $groupId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeGroupController", "Failed to delete group", null, e)
            }
        }
    }

    fun updateHomeOrder(homeId: String, newOrder: List<String>) {
        scope.launch {
            try {
                val current = repository.settings.value
                val updatedHomes = current.homes.map {
                    if (it.id == homeId) it.copy(customOrder = newOrder) else it
                }
                repository.updateSettings(current.copy(homes = updatedHomes))
                log.i("HomeGroupController", "Updated custom order for home $homeId")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("HomeGroupController", "Failed to update home order", null, e)
            }
        }
    }
}
