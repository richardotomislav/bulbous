package com.rtapps.bulbous.network

import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.protocol.BulbousProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

/**
 * Manager for handling mesh network bulb groups.
 * Uses a serial dispatcher to ensure thread safety without deadlock risks.
 */
class MeshNetworkManager(private val protocol: BulbousProtocol) {

    private val log = AppLogger("MeshNetworkManager")
    
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val meshDispatcher = Dispatchers.Default.limitedParallelism(1)
    
    private val meshGroups = mutableMapOf<String, List<WizBulb>>()
    private val bulbToGroup = mutableMapOf<String, String>()
    private val groupPrimaries = mutableMapOf<String, WizBulb>()

    suspend fun createGroup(groupId: String, bulbs: List<WizBulb>): Result<Unit> = withContext(meshDispatcher) {
        createGroupInternal(groupId, bulbs)
    }

    private fun createGroupInternal(groupId: String, bulbs: List<WizBulb>): Result<Unit> {
        try {
            if (bulbs.isEmpty()) {
                return Result.failure(WizError.BulbError("Cannot create empty mesh group"))
            }
            
            if (bulbs.size > WizConstants.MAX_BULBS_PER_GROUP) {
                return Result.failure(WizError.BulbError("Mesh group exceeds maximum size of ${WizConstants.MAX_BULBS_PER_GROUP}"))
            }
            
            val primary = bulbs.maxByOrNull { it.rssi } ?: bulbs.first()
            
            meshGroups[groupId] = bulbs
            groupPrimaries[groupId] = primary
            
            bulbs.forEach { bulb ->
                bulbToGroup[bulb.mac] = groupId
            }
            
            log.i("MeshNetworkManager", "Created mesh group $groupId with ${bulbs.size} bulbs, primary=${primary.mac}")
            return Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return Result.failure(WizError.UnknownError("Failed to create mesh group: ${e.message}", e))
        }
    }

    suspend fun removeGroup(groupId: String): Result<Unit> = withContext(meshDispatcher) {
        removeGroupInternal(groupId)
    }

    private fun removeGroupInternal(groupId: String): Result<Unit> {
        try {
            meshGroups.remove(groupId)?.forEach { bulb ->
                bulbToGroup.remove(bulb.mac)
            }
            groupPrimaries.remove(groupId)
            
            log.i("MeshNetworkManager", "Removed mesh group $groupId")
            return Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return Result.failure(WizError.UnknownError("Failed to remove mesh group: ${e.message}", e))
        }
    }

    suspend fun getGroupBulbs(groupId: String): Result<List<WizBulb>> = withContext(meshDispatcher) {
        getGroupBulbsInternal(groupId)
    }

    private fun getGroupBulbsInternal(groupId: String): Result<List<WizBulb>> {
        return Result.success(meshGroups[groupId] ?: emptyList())
    }

    suspend fun getAllGroups(): Result<Map<String, List<WizBulb>>> = withContext(meshDispatcher) {
        getAllGroupsInternal()
    }

    private fun getAllGroupsInternal(): Result<Map<String, List<WizBulb>>> {
        return Result.success(meshGroups.toMap())
    }

    suspend fun addBulbToGroup(groupId: String, bulb: WizBulb): Result<Unit> = withContext(meshDispatcher) {
        addBulbToGroupInternal(groupId, bulb)
    }

    private fun addBulbToGroupInternal(groupId: String, bulb: WizBulb): Result<Unit> {
        try {
            val currentBulbs = meshGroups[groupId] ?: return Result.failure(WizError.BulbError("Group $groupId not found"))
            
            if (bulb in currentBulbs) {
                return Result.failure(WizError.BulbError("Bulb ${bulb.mac} already in group $groupId"))
            }
            
            if (currentBulbs.size >= WizConstants.MAX_BULBS_PER_GROUP) {
                return Result.failure(WizError.BulbError("Group $groupId is at maximum capacity"))
            }
            
            meshGroups[groupId] = currentBulbs + bulb
            bulbToGroup[bulb.mac] = groupId
            
            if (bulb.rssi > (groupPrimaries[groupId]?.rssi ?: Int.MIN_VALUE)) {
                groupPrimaries[groupId] = bulb
            }
            
            log.i("MeshNetworkManager", "Added bulb ${bulb.mac} to group $groupId")
            return Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return Result.failure(WizError.UnknownError("Failed to add bulb to group: ${e.message}", e))
        }
    }

    suspend fun removeBulbFromGroup(groupId: String, bulbMac: String): Result<Unit> = withContext(meshDispatcher) {
        removeBulbFromGroupInternal(groupId, bulbMac)
    }

    private fun removeBulbFromGroupInternal(groupId: String, bulbMac: String): Result<Unit> {
        try {
            val currentBulbs = meshGroups[groupId] ?: return Result.failure(WizError.BulbError("Group $groupId not found"))
            val updatedBulbs = currentBulbs.filter { it.mac != bulbMac }
            
            if (updatedBulbs.size == currentBulbs.size) {
                return Result.failure(WizError.BulbError("Bulb $bulbMac not found in group $groupId"))
            }
            
            meshGroups[groupId] = updatedBulbs
            bulbToGroup.remove(bulbMac)
            
            if (groupPrimaries[groupId]?.mac == bulbMac) {
                val newPrimary = updatedBulbs.maxByOrNull { it.rssi } ?: updatedBulbs.firstOrNull()
                if (newPrimary != null) {
                    groupPrimaries[groupId] = newPrimary
                }
            }
            
            if (updatedBulbs.isEmpty()) {
                meshGroups.remove(groupId)
                groupPrimaries.remove(groupId)
            }
            
            log.i("MeshNetworkManager", "Removed bulb $bulbMac from group $groupId")
            return Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return Result.failure(WizError.UnknownError("Failed to remove bulb from group: ${e.message}", e))
        }
    }

    suspend fun getGroupForBulb(bulbMac: String): Result<String?> = withContext(meshDispatcher) {
        getGroupForBulbInternal(bulbMac)
    }

    private fun getGroupForBulbInternal(bulbMac: String): Result<String?> {
        return Result.success(bulbToGroup[bulbMac])
    }

    suspend fun clearAllGroups(): Result<Unit> = withContext(meshDispatcher) {
        clearAllGroupsInternal()
    }

    private fun clearAllGroupsInternal(): Result<Unit> {
        try {
            meshGroups.clear()
            bulbToGroup.clear()
            groupPrimaries.clear()
            
            log.i("MeshNetworkManager", "Cleared all mesh groups")
            return Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return Result.failure(WizError.UnknownError("Failed to clear all groups: ${e.message}", e))
        }
    }

    suspend fun sendGroupCommand(groupId: String, method: String, params: Map<String, Any>): Result<Unit> = withContext(meshDispatcher) {
        sendGroupCommandInternal(groupId, method, params)
    }

    private suspend fun sendGroupCommandInternal(groupId: String, method: String, params: Map<String, Any>): Result<Unit> {
        try {
            val bulbs = meshGroups[groupId] ?: return Result.failure(WizError.BulbError("Group $groupId not found"))
            
            if (bulbs.isEmpty()) {
                return Result.failure(WizError.BulbError("Group $groupId is empty"))
            }
            
            val jsonParams = buildJsonObject {
                params.forEach { (key, value) ->
                    when (value) {
                        is Number -> put(key, value)
                        is Boolean -> put(key, value)
                        is String -> put(key, value)
                        else -> put(key, value.toString())
                    }
                }
            }
            
            // WiZ bulbs don't relay commands via primary. 
            // We must send to each bulb individually in parallel.
            kotlinx.coroutines.supervisorScope {
                bulbs.forEach { bulb ->
                    launch {
                        protocol.sendCommand(bulb.ip, method, jsonParams)
                    }
                }
            }
            
            log.i("MeshNetworkManager", "Sent $method command to all bulbs in mesh group $groupId")
            return Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return Result.failure(WizError.UnknownError("Failed to send group command: ${e.message}", e))
        }
    }
    
    suspend fun discoverMeshNetworks(bulbs: List<WizBulb>): Result<Map<String, List<WizBulb>>> = withContext(meshDispatcher) {
        try {
            removeGroupInternal(WizConstants.AUTO_MESH_GROUP)
            val networks = bulbs.groupBy { it.ip.substringBeforeLast('.') }
            val discoveredGroups = mutableMapOf<String, List<WizBulb>>()
            
            networks.forEach { (network, networkBulbs) ->
                if (networkBulbs.size > 1) {
                    val groupId = "mesh_${network.replace('.', '_')}"
                    createGroupInternal(groupId, networkBulbs)
                    discoveredGroups[groupId] = networkBulbs
                    
                    networkBulbs.forEach { bulb ->
                        addBulbToGroupInternal(WizConstants.AUTO_MESH_GROUP, bulb)
                    }
                    
                    log.i("MeshNetworkManager", "Discovered mesh group $groupId with ${networkBulbs.size} bulbs")
                }
            }
            
            return@withContext Result.success(discoveredGroups)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return@withContext Result.failure(WizError.UnknownError("Failed to discover mesh networks: ${e.message}", e))
        }
    }
    
    suspend fun syncWithBulbs(bulbs: List<WizBulb>): Result<Unit> = withContext(meshDispatcher) {
        syncWithBulbsInternal(bulbs)
    }

    private fun syncWithBulbsInternal(bulbs: List<WizBulb>): Result<Unit> {
        try {
            val existingBulbMacs = bulbs.map { it.mac }.toSet()
            bulbToGroup.entries.removeAll { it.key !in existingBulbMacs }
            
            meshGroups.forEach { (groupId, groupBulbs) ->
                meshGroups[groupId] = groupBulbs.map { oldBulb ->
                    bulbs.find { it.mac == oldBulb.mac } ?: oldBulb
                }
            }
            
            meshGroups.forEach { (groupId, groupBulbs) ->
                if (groupBulbs.isNotEmpty()) {
                    groupPrimaries[groupId] = groupBulbs.maxByOrNull { it.rssi } ?: groupBulbs.first()
                }
            }
            
            log.i("MeshNetworkManager", "Synchronized mesh groups with ${bulbs.size} bulbs")
            return Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return Result.failure(WizError.UnknownError("Failed to sync mesh groups: ${e.message}", e))
        }
    }
}



