package com.rtapps.bulbous.protocol

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.WizRequest
import com.rtapps.bulbous.model.WizResponse
import com.rtapps.bulbous.network.RateLimiter
import com.rtapps.bulbous.network.UdpSocket
import com.rtapps.bulbous.network.UdpSocketPool
import com.rtapps.bulbous.protocol.core.WizBulbControl
import com.rtapps.bulbous.protocol.core.WizDiscovery
import com.rtapps.bulbous.protocol.core.BulbousProtocolCore
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.CommonErrorHandler
import com.rtapps.bulbous.util.getLocalIpAddress
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.*

/**
 * Main implementation of the WiZ protocol.
 */
class BulbousProtocol(
    private val rateLimiter: RateLimiter = RateLimiter.DEFAULT,
    private val socketPool: UdpSocketPool = UdpSocketPool()
) : BulbousProtocolCore, WizBulbControl, WizDiscovery {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val logger = AppLogger("BulbousProtocol")
    
    private var nextRequestId = 1
    private val idMutex = kotlinx.coroutines.sync.Mutex()

    private suspend fun getNextId(): Int = idMutex.withLock {
        val id = nextRequestId
        if (nextRequestId >= Int.MAX_VALUE) nextRequestId = 1 else nextRequestId++
        id
    }

    private fun parseBulbState(ip: String, mac: String, result: JsonObject, systemConfig: JsonObject? = null): WizBulb {
        val cctRange = systemConfig?.get("cctRange")?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull }
            ?: result["cctRange"]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull }
        val moduleName = systemConfig?.get("moduleName")?.jsonPrimitive?.contentOrNull

        val hasRgb = if (result.containsKey("r") || result.containsKey("g") || result.containsKey("b")) true else null
        val hasTemp = if (result.containsKey("temp") || cctRange != null) true else null

        return WizBulb(
            ip = ip,
            mac = mac,
            state = result["state"]?.jsonPrimitive?.boolean ?: false,
            dimming = result["dimming"]?.jsonPrimitive?.int ?: 100,
            sceneId = result["sceneId"]?.jsonPrimitive?.int ?: 0,
            temp = result["temp"]?.jsonPrimitive?.int,
            r = result["r"]?.jsonPrimitive?.int,
            g = result["g"]?.jsonPrimitive?.int,
            b = result["b"]?.jsonPrimitive?.int,
            rssi = result["rssi"]?.jsonPrimitive?.int ?: 0,
            speed = result["speed"]?.jsonPrimitive?.int,
            cctRange = cctRange,
            moduleName = moduleName,
            hasRgb = hasRgb,
            hasTemp = hasTemp
        )
    }

    override suspend fun sendCommand(ip: String, method: String, params: JsonObject?): Result<WizResponse> {
        val requestId = getNextId()
        val request = WizRequest(method = method, id = requestId, params = params ?: kotlinx.serialization.json.buildJsonObject {})
        val payload = json.encodeToString(WizRequest.serializer(), request).toByteArray()
        
        val socket = socketPool.getSocket()
        try {
            if (!rateLimiter.tryAcquire(ip)) {
                return Result.failure(CommonErrorHandler.createError(
                    "BulbousProtocol",
                    "sendCommand",
                    WizConstants.ERROR_RATE_LIMIT_EXCEEDED + " for $ip",
                    mapOf("ip" to ip)
                ))
            }
            
            var currentDelay = WizConstants.RETRY_DELAY_MS
            repeat(WizConstants.MAX_RETRIES) { attempt ->
                try {
                    logger.d("Protocol", "Sending $method to $ip", mapOf("attempt" to attempt + 1, "id" to requestId))
                    val sendResult = socket.send(ip, WizConstants.COMMAND_PORT, payload)
                    if (sendResult.isFailure) {
                        logger.w("BulbousProtocol", "Failed to send $method to $ip: ${sendResult.exceptionOrNull()?.message}")
                        if (attempt == WizConstants.MAX_RETRIES - 1) {
                            return Result.failure(sendResult.exceptionOrNull() ?: WizError.NetworkError("Failed to send command"))
                        }
                    } else {
                        val startTime = com.rtapps.bulbous.util.currentTimeMillis()
                        var remainingTime = WizConstants.COMMAND_TIMEOUT_MS
                        
                        while (remainingTime > 0) {
                            val receiveResult = socket.receive(remainingTime)
                            
                            if (receiveResult.isFailure) {
                                logger.w("BulbousProtocol", "Failed to receive from $ip: ${receiveResult.exceptionOrNull()?.message}")
                                break // Retry on next attempt
                            } else {
                                val packet = receiveResult.getOrThrow()
                                if (packet != null) {
                                    if (packet.address == ip) {
                                        try {
                                            val parsed = json.decodeFromString(WizResponse.serializer(), packet.data.decodeToString())
                                            if (parsed.id == requestId) {
                                                return Result.success(parsed)
                                            } else {
                                                logger.d("Protocol", "Ignored response with mismatched ID", mapOf("ip" to ip, "expected" to requestId, "received" to (parsed.id ?: "null")))
                                                // Update remaining time and continue waiting
                                                val elapsed = com.rtapps.bulbous.util.currentTimeMillis() - startTime
                                                remainingTime = WizConstants.COMMAND_TIMEOUT_MS - elapsed
                                            }
                                        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                                            logger.w("Protocol", "Failed to parse response", mapOf("ip" to ip, "error" to (e.message ?: "Unknown")))
                                            break // Retry on next attempt
                                        }
                                    } else {
                                        logger.d("Protocol", "Ignored cross-talk from ${packet.address}", mapOf("expected" to ip))
                                        // Update remaining time and continue waiting
                                        val elapsed = com.rtapps.bulbous.util.currentTimeMillis() - startTime
                                        remainingTime = WizConstants.COMMAND_TIMEOUT_MS - elapsed
                                    }
                                } else {
                                    break // Timeout, retry on next attempt
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                    logger.w("Protocol", "Attempt failed", mapOf("attempt" to attempt + 1, "method" to method, "ip" to ip, "error" to (e.message ?: "Unknown")))
                    if (attempt == WizConstants.MAX_RETRIES - 1) {
                        val networkError = CommonErrorHandler.handleNetworkError(
                            "BulbousProtocol",
                            "sendCommand",
                            e,
                            mapOf("method" to method, "ip" to ip)
                        )
                        return Result.failure(networkError)
                    }
                }
                
                delay(currentDelay)
                currentDelay = (currentDelay.toDouble() * WizConstants.BACKOFF_MULTIPLIER).toLong().coerceAtMost(WizConstants.MAX_RETRY_DELAY_MS)
            }
            
            return Result.failure(WizError.NetworkError(
                WizConstants.ERROR_COMMAND_TIMEOUT + " to $ip after ${WizConstants.MAX_RETRIES} attempts"
            ))
            
        } finally {
            socketPool.returnSocket(socket)
        }
    }

    override suspend fun sendCommandSingleShot(
        ip: String, method: String, params: JsonObject?
    ): Result<WizResponse> {
        val requestId = getNextId()
        val request = WizRequest(method = method, id = requestId, params = params ?: kotlinx.serialization.json.buildJsonObject {})
        val payload = json.encodeToString(WizRequest.serializer(), request).toByteArray()
        
        val socket = socketPool.getSocket()
        return try {
            if (!rateLimiter.tryAcquire(ip)) {
                return Result.failure(WizError.NetworkError("Rate limit exceeded for $ip"))
            }
            
            logger.d("Protocol", "Single-shot $method", mapOf("ip" to ip, "id" to requestId))
            val sendResult = socket.send(ip, WizConstants.COMMAND_PORT, payload)
            if (sendResult.isFailure) {
                return Result.failure(sendResult.exceptionOrNull() ?: WizError.NetworkError("Failed to send command"))
            }
            
            val startTime = com.rtapps.bulbous.util.currentTimeMillis()
            var remainingTime = WizConstants.SCAN_TIMEOUT_MS
            
            while (remainingTime > 0) {
                val receiveResult = socket.receive(remainingTime)
                if (receiveResult.isFailure) {
                    return Result.failure(receiveResult.exceptionOrNull() ?: WizError.NetworkError("Failed to receive response"))
                }
                
                val packet = receiveResult.getOrThrow()
                if (packet != null) {
                    if (packet.address == ip) {
                        return try {
                            val parsed = json.decodeFromString(WizResponse.serializer(), packet.data.decodeToString())
                            if (parsed.id == requestId) {
                                Result.success(parsed)
                            } else {
                                logger.d("Protocol", "Ignored response with mismatched ID", mapOf("ip" to ip, "expected" to requestId, "received" to (parsed.id ?: "null")))
                                val elapsed = com.rtapps.bulbous.util.currentTimeMillis() - startTime
                                remainingTime = WizConstants.SCAN_TIMEOUT_MS - elapsed
                                continue
                            }
                        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                            logger.w("Protocol", "Failed to parse response", mapOf("ip" to ip, "error" to (e.message ?: "Unknown")))
                            Result.failure(CommonErrorHandler.handleProtocolError("BulbousProtocol", "sendCommandSingleShot", e, mapOf("ip" to ip)))
                        }
                    } else {
                        val elapsed = com.rtapps.bulbous.util.currentTimeMillis() - startTime
                        remainingTime = WizConstants.SCAN_TIMEOUT_MS - elapsed
                    }
                } else {
                    return Result.failure(WizError.NetworkError("No response from $ip"))
                }
            }
            Result.failure(WizError.NetworkError("Command timed out waiting for response from $ip"))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            logger.w("Protocol", "Single-shot failed", mapOf("method" to method, "ip" to ip, "error" to (e.message ?: "Unknown")))
            Result.failure(CommonErrorHandler.handleNetworkError("BulbousProtocol", "sendCommandSingleShot", e, mapOf("method" to method, "ip" to ip)))
        } finally {
            socketPool.returnSocket(socket)
        }
    }

    override suspend fun discover(): Result<List<WizBulb>> {
        val discoverySocket = socketPool.getSocket()
        try {
            val localIp = getLocalIpAddress() ?: WizConstants.DEFAULT_LOCAL_IP
            val requestId = getNextId()
            
            val getPilotRequest = buildJsonObject {
                put("method", "getPilot")
                put("id", requestId)
                put("params", buildJsonObject {})
            }
            val registrationRequest = buildJsonObject {
                put("method", "registration")
                put("id", requestId)
                put("params", buildJsonObject {
                    put("phoneIp", localIp)
                    put("phoneMac", "AAAAAAAAAAAA")
                    put("register", false)
                })
            }
            
            val getPilotPayload = json.encodeToString(getPilotRequest).toByteArray()
            val registrationPayload = json.encodeToString(registrationRequest).toByteArray()
            
            logger.i("Discovery", "Sending broadcast", mapOf("id" to requestId))
            discoverySocket.broadcast(WizConstants.COMMAND_PORT, getPilotPayload)
            discoverySocket.broadcast(WizConstants.COMMAND_PORT, registrationPayload)
            
            val bulbs = mutableMapOf<String, WizBulb>()
            val startTime = com.rtapps.bulbous.util.currentTimeMillis()
            
            while (com.rtapps.bulbous.util.currentTimeMillis() - startTime < WizConstants.DISCOVERY_TOTAL_TIMEOUT_MS) {
                val remaining = WizConstants.DISCOVERY_TOTAL_TIMEOUT_MS - (com.rtapps.bulbous.util.currentTimeMillis() - startTime)
                if (remaining <= 0) break
                
                val receiveResult = discoverySocket.receive(minOf(remaining, WizConstants.DISCOVERY_TIMEOUT_MS))
                if (receiveResult.isSuccess) {
                    val packet = receiveResult.getOrThrow()
                    if (packet != null) {
                        try {
                            val parsed = json.decodeFromString(WizResponse.serializer(), packet.data.decodeToString())
                            if (parsed.id == requestId && (parsed.method == "getPilot" || parsed.method == "registration") && parsed.result != null) {
                                val mac = parsed.result["mac"]?.jsonPrimitive?.content
                                if (mac != null && !bulbs.containsKey(mac)) {
                                    bulbs[mac] = parseBulbState(packet.address, mac, parsed.result)
                                    logger.d("Discovery", "Discovered bulb", mapOf("mac" to mac, "ip" to packet.address))
                                }
                            }
                        } catch (e: Exception) {
                            if (e is kotlinx.coroutines.CancellationException) throw e
                            logger.w("Discovery", "Failed to parse response", mapOf("error" to (e.message ?: "Unknown")))
                        }
                    } else {
                        // Timeout reached, likely no more bulbs responding
                        break
                    }
                } else {
                    break
                }
            }
            
            logger.i("Discovery", "Found bulbs", mapOf("count" to bulbs.size))
            return Result.success(bulbs.values.toList())
        } finally {
            socketPool.returnSocket(discoverySocket)
        }
    }

    override suspend fun discoverByMac(mac: String): Result<WizBulb> {
        logger.i("Discovery", "Discovering by MAC", mapOf("mac" to mac))
        val discoverySocket = socketPool.getSocket()
        
        return try {
            val localIp = getLocalIpAddress() ?: WizConstants.DEFAULT_LOCAL_IP
            val requestId = getNextId()
            
            val getPilotRequest = buildJsonObject {
                put("method", "getPilot")
                put("id", requestId)
                put("params", buildJsonObject {})
            }
            val registrationRequest = buildJsonObject {
                put("method", "registration")
                put("id", requestId)
                put("params", buildJsonObject {
                    put("phoneIp", localIp)
                    put("phoneMac", "AAAAAAAAAAAA")
                    put("register", false)
                })
            }
            
            val getPilotPayload = json.encodeToString(getPilotRequest).toByteArray()
            val registrationPayload = json.encodeToString(registrationRequest).toByteArray()
            
            discoverySocket.broadcast(WizConstants.COMMAND_PORT, getPilotPayload)
            discoverySocket.broadcast(WizConstants.COMMAND_PORT, registrationPayload)
            
            val startTime = com.rtapps.bulbous.util.currentTimeMillis()
            
            while (com.rtapps.bulbous.util.currentTimeMillis() - startTime < WizConstants.DISCOVERY_TOTAL_TIMEOUT_MS) {
                val remaining = WizConstants.DISCOVERY_TOTAL_TIMEOUT_MS - (com.rtapps.bulbous.util.currentTimeMillis() - startTime)
                if (remaining <= 0) break
                
                val receiveResult = discoverySocket.receive(minOf(remaining, WizConstants.DISCOVERY_TIMEOUT_MS))
                if (receiveResult.isSuccess) {
                    val packet = receiveResult.getOrThrow()
                    if (packet != null) {
                        try {
                            val parsed = json.decodeFromString(WizResponse.serializer(), packet.data.decodeToString())
                            if (parsed.id == requestId && (parsed.method == "getPilot" || parsed.method == "registration") && parsed.result != null) {
                                val responseMac = parsed.result["mac"]?.jsonPrimitive?.content
                                if (responseMac == mac) {
                                    return Result.success(parseBulbState(packet.address, mac, parsed.result))
                                }
                            }
                        } catch (e: Exception) {
                            if (e is kotlinx.coroutines.CancellationException) throw e
                            logger.w("Discovery", "Failed to parse response", mapOf("error" to (e.message ?: "Unknown")))
                        }
                    } else {
                        // Timeout reached, bulb not found
                        break
                    }
                } else {
                    break
                }
            }
            
            Result.failure(WizError.DiscoveryError("Bulb with MAC $mac not found via broadcast discovery"))
        } finally {
            socketPool.returnSocket(discoverySocket)
        }
    }

    override suspend fun refreshBulb(ip: String, mac: String): Result<WizBulb> {
        val pilotResult = getPilot(ip)
        if (pilotResult.isFailure) {
            return Result.failure(pilotResult.exceptionOrNull() ?: WizError.UnknownError("Failed to refresh bulb state"))
        }
        
        val systemResult = getSystemConfig(ip)
        val systemConfig = if (systemResult.isSuccess) systemResult.getOrThrow().result else null
        
        val response = pilotResult.getOrThrow()
        if (response.result == null) {
            return Result.failure(WizError.ProtocolError("Invalid response from bulb"))
        }
        
        return Result.success(parseBulbState(ip, mac, response.result, systemConfig))
    }

    override suspend fun getPilot(ip: String): Result<WizResponse> = sendCommand(ip, "getPilot")
    override suspend fun getSystemConfig(ip: String): Result<WizResponse> = sendCommand(ip, "getSystemConfig")
    override suspend fun getDevInfo(ip: String): Result<WizResponse> = sendCommand(ip, "getDevInfo")
    override suspend fun getUserConfig(ip: String): Result<WizResponse> = sendCommand(ip, "getUserConfig")
    override suspend fun getModelConfig(ip: String): Result<WizResponse> = sendCommand(ip, "getModelConfig")
    private val protocolScope = CoroutineScope(Dispatchers.IO + kotlinx.coroutines.SupervisorJob())

    override fun resetRateLimiter() {
        protocolScope.launch {
            rateLimiter.clear()
        }
    }
    override fun close() {
        protocolScope.cancel()
        socketPool.closeAll()
    }

    override suspend fun turnOn(ip: String, dimming: Int): Result<Boolean> {
        val params = buildJsonObject {
            put("state", true)
            put("dimming", dimming)
        }
        return sendCommand(ip, "setPilot", params).mapCatching { it.result?.get("success")?.jsonPrimitive?.boolean ?: false }
    }

    override suspend fun turnOff(ip: String): Result<Boolean> {
        val params = buildJsonObject { put("state", false) }
        return sendCommand(ip, "setPilot", params).mapCatching { it.result?.get("success")?.jsonPrimitive?.boolean ?: false }
    }

    override suspend fun setBrightness(ip: String, dimming: Int): Result<Boolean> {
        val params = buildJsonObject { put("dimming", dimming) }
        return sendCommand(ip, "setPilot", params).mapCatching { it.result?.get("success")?.jsonPrimitive?.boolean ?: false }
    }

    override suspend fun setTemperature(ip: String, temp: Int, dimming: Int): Result<Boolean> {
        val params = buildJsonObject {
            put("temp", temp)
            put("dimming", dimming)
        }
        return sendCommand(ip, "setPilot", params).mapCatching { it.result?.get("success")?.jsonPrimitive?.boolean ?: false }
    }

    override suspend fun setColor(ip: String, r: Int, g: Int, b: Int, dimming: Int): Result<Boolean> {
        val params = buildJsonObject {
            put("r", r)
            put("g", g)
            put("b", b)
            put("dimming", dimming)
        }
        return sendCommand(ip, "setPilot", params).mapCatching { it.result?.get("success")?.jsonPrimitive?.boolean ?: false }
    }

    override suspend fun setScene(ip: String, sceneId: Int): Result<Boolean> {
        val params = buildJsonObject { put("sceneId", sceneId) }
        return sendCommand(ip, "setPilot", params).mapCatching { it.result?.get("success")?.jsonPrimitive?.boolean ?: false }
    }

    override suspend fun pulse(ip: String, delta: Int, duration: Int): Result<Boolean> {
        val params = buildJsonObject {
            put("delta", delta)
            put("duration", duration)
        }
        return sendCommand(ip, "pulse", params).mapCatching { it.result?.get("success")?.jsonPrimitive?.boolean ?: false }
    }

    override suspend fun reboot(ip: String): Result<Boolean> = sendCommand(ip, "reboot").mapCatching { it.result?.get("success")?.jsonPrimitive?.boolean ?: false }
    override suspend fun reset(ip: String): Result<Boolean> = sendCommand(ip, "reset").mapCatching { it.result?.get("success")?.jsonPrimitive?.boolean ?: false }

    override suspend fun scanSubnet(subnet: String): List<WizBulb> = scanSubnet(subnet) { _, _ -> }

    override suspend fun scanSubnet(subnet: String, onProgress: (String, WizBulb?) -> Unit): List<WizBulb> = coroutineScope {
        val requestId = getNextId()
        val request = buildJsonObject {
            put("method", "getPilot")
            put("id", requestId)
            put("params", buildJsonObject {})
        }
        val payload = json.encodeToString(request).toByteArray()
        val semaphore = Semaphore(32) // Limit concurrent socket operations to avoid IO thread exhaustion
        
        val deferreds = (1..254).map { i ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val ip = "$subnet.$i"
                    onProgress(ip, null)
                    val scanSocket = socketPool.getSocket()
                    val discoveredBulbs = mutableListOf<WizBulb>()
                    try {
                        val sendResult = scanSocket.send(ip, WizConstants.COMMAND_PORT, payload)
                        if (sendResult.isSuccess) {
                            val startTime = com.rtapps.bulbous.util.currentTimeMillis()
                            var remainingTime = WizConstants.SCAN_TIMEOUT_MS
                            
                            while (remainingTime > 0) {
                                val receiveResult = scanSocket.receive(remainingTime)
                                if (receiveResult.isSuccess) {
                                    val packet = receiveResult.getOrThrow()
                                    if (packet != null) {
                                        if (packet.address == ip) {
                                            try {
                                                val parsed = json.decodeFromString(WizResponse.serializer(), packet.data.decodeToString())
                                                if (parsed.id == requestId && (parsed.method == "getPilot" || parsed.method == "registration") && parsed.result != null) {
                                                    val mac = parsed.result["mac"]?.jsonPrimitive?.content
                                                    if (mac != null && discoveredBulbs.none { it.mac == mac }) {
                                                        val bulb = parseBulbState(ip, mac, parsed.result)
                                                        discoveredBulbs.add(bulb)
                                                        onProgress(ip, bulb)
                                                    }
                                                }
                                            } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                                                logger.w("Protocol", "Failed to parse scan response", mapOf("ip" to ip, "error" to (e.message ?: "Unknown")))
                                            }
                                        }
                                    } else {
                                        // Timeout reached
                                        break
                                    }
                                } else {
                                    // Receive error
                                    break
                                }
                                
                                remainingTime = WizConstants.SCAN_TIMEOUT_MS - (com.rtapps.bulbous.util.currentTimeMillis() - startTime)
                            }
                        }
                        discoveredBulbs
                    } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                        logger.w("Protocol", "Scan failed for $ip", mapOf("error" to (e.message ?: "Unknown")))
                        discoveredBulbs
                    } finally {
                        socketPool.returnSocket(scanSocket)
                    }
                }
            }
        }
        
        deferreds.awaitAll().flatten()
    }

    override suspend fun registerForHeartbeats(ip: String, mac: String): Result<Boolean> {
        val params = buildJsonObject {
            put("phoneIp", ip)
            put("phoneMac", mac)
            put("register", true)
        }
        val socket = socketPool.getSocket()
        return try {
            val broadcastResult = socket.broadcast(WizConstants.COMMAND_PORT, json.encodeToString(WizRequest.serializer(), WizRequest("registration", params = params)).toByteArray())
            if (broadcastResult.isSuccess) Result.success(true) else Result.failure(broadcastResult.exceptionOrNull() ?: WizError.NetworkError("Broadcast failed"))
        } finally {
            socketPool.returnSocket(socket)
        }
    }

    override suspend fun unregisterFromHeartbeats(ip: String, mac: String): Result<Boolean> {
        val params = buildJsonObject {
            put("phoneIp", ip)
            put("phoneMac", mac)
            put("register", false)
        }
        val socket = socketPool.getSocket()
        return try {
            val sendResult = socket.send(ip, WizConstants.COMMAND_PORT, json.encodeToString(WizRequest.serializer(), WizRequest("registration", params = params)).toByteArray())
            if (sendResult.isSuccess) Result.success(true) else Result.failure(sendResult.exceptionOrNull() ?: WizError.NetworkError("Unregister send failed"))
        } finally {
            socketPool.returnSocket(socket)
        }
    }
}



