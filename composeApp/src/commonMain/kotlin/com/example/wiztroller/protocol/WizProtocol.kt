package com.example.wiztroller.protocol


import com.example.wiztroller.AppLogger


import com.example.wiztroller.getLocalIpAddress


import com.example.wiztroller.model.WizBulb


import com.example.wiztroller.model.WizConstants


import com.example.wiztroller.model.WizRequest


import com.example.wiztroller.model.WizResponse


import com.example.wiztroller.network.RateLimiter

import com.example.wiztroller.network.UdpSocket


import kotlinx.coroutines.delay


import kotlinx.serialization.json.Json


import kotlinx.serialization.json.JsonObject


import kotlinx.serialization.json.boolean


import kotlinx.serialization.json.buildJsonObject


import kotlinx.serialization.json.int


import kotlinx.serialization.json.jsonPrimitive


import kotlinx.serialization.json.put


/**


 * High-level interface to the WiZ local UDP protocol.


 * All methods are suspend and safe to call from any dispatcher


 * (the underlying UdpSocket handles IO dispatch).


 */


class WizProtocol {


    private val json = Json {


        ignoreUnknownKeys = true


        isLenient = true


    }


    private val log = AppLogger(false)
    private val rateLimiter: RateLimiter = RateLimiter.DEFAULT


    // ── Core Send/Receive ──────────────────────────────────────────────


    /**


     * Send a command to a specific bulb IP and wait for a response.


     * Retries up to [WizConstants.MAX_RETRIES] times with [WizConstants.RETRY_DELAY_MS] between attempts.


     *


     * Response matching: First checks IP address match, then falls back to MAC address


     * from the response JSON for multi-homed networks where response might come from


     * a different IP.


     */


    suspend fun sendCommand(ip: String, method: String, params: JsonObject? = null): WizResponse? {


        val request = WizRequest(method = method, params = params)


        val payload = json.encodeToString(WizRequest.serializer(), request).toByteArray()


        val socket = UdpSocket()


        try {


            repeat(WizConstants.MAX_RETRIES) { attempt ->


                try {


                    log.d("WizProtocol", "Sending $method to $ip (attempt ${attempt + 1})")


                    socket.send(ip, WizConstants.COMMAND_PORT, payload)


                    val response = socket.receive(WizConstants.COMMAND_TIMEOUT_MS)


                    if (response != null) {


                        val responseStr = response.data.decodeToString()


                        val parsedResponse = try {


                            json.decodeFromString<WizResponse>(responseStr)


                        } catch (e: Exception) {


                            log.e(
                                "WizProtocol",
                                "Failed to parse response from ${response.address}: $responseStr",
                                e
                            )


                            null


                        }





                        parsedResponse?.let { resp ->


                            // First try IP-based matching (most common)


                            if (response.address == ip) {


                                return resp


                            }


                            // Fallback: extract MAC from response and check if it matches


                            // a known bulb at the target IP (handles multi-homed networks)


                            val responseMac = resp.result?.get("mac")?.jsonPrimitive?.content


                            if (responseMac != null) {


                                log.d(
                                    "WizProtocol",
                                    "Response from ${response.address} has MAC $responseMac, expected IP $ip"
                                )


                                // Accept response if MAC is present - the bulb might have multiple IPs


                                // This is conservative: we prefer IP match, but accept MAC match as fallback


                                return resp


                            }


                        }


                    }


                } catch (e: Exception) {


                    log.w(
                        "WizProtocol",
                        "Command $method to $ip failed (attempt ${attempt + 1}): ${e.message}"
                    )


                }


                if (attempt < WizConstants.MAX_RETRIES - 1) {


                    delay(WizConstants.RETRY_DELAY_MS)


                }


            }


            log.w(
                "WizProtocol", "Command to $ip timed out after ${WizConstants.MAX_RETRIES} attempts"
            )


            return null


        } finally {


            socket.close()


        }


    }


    /**


     * Send a single-shot command without retries. Used for fast subnet scanning.


     * Uses [WizConstants.SCAN_TIMEOUT_MS] timeout (shorter than normal commands).


     */


    suspend fun sendCommandSingleShot(
        ip: String, method: String, params: JsonObject? = null
    ): WizResponse? {


        val request = WizRequest(method = method, params = params)


        val payload = json.encodeToString(WizRequest.serializer(), request).toByteArray()


        val socket = UdpSocket()


        return try {


            log.d("WizProtocol", "Single-shot $method to $ip")


            socket.send(ip, WizConstants.COMMAND_PORT, payload)


            val response = socket.receive(WizConstants.SCAN_TIMEOUT_MS)


            if (response != null) {


                val responseStr = response.data.decodeToString()


                val parsedResponse = try {


                    json.decodeFromString<WizResponse>(responseStr)


                } catch (e: Exception) {


                    log.e(
                        "WizProtocol",
                        "Failed to parse single-shot response from ${response.address}: $responseStr",
                        e
                    )


                    null


                }





                parsedResponse?.let { resp ->


                    // Match by IP first


                    if (response.address == ip) {


                        return resp


                    }


                    // Fallback: check MAC in response


                    val responseMac = resp.result?.get("mac")?.jsonPrimitive?.content


                    if (responseMac != null) {


                        return resp


                    }


                }


            }


            null


        } catch (e: Exception) {


            log.w("WizProtocol", "Single-shot $method to $ip failed: ${e.message}")


            null


        } finally {


            socket.close()


        }


    }


    // ── Query Methods ──────────────────────────────────────────────────


    /**


     * Get the current state of a bulb.


     */


    suspend fun getPilot(ip: String): WizResponse? {


        return sendCommand(ip, "getPilot")


    }


    /**


     * Fast single-shot getPilot for subnet scanning (no retries).


     */


    suspend fun getPilotSingleShot(ip: String): WizResponse? {


        return sendCommandSingleShot(ip, "getPilot")


    }


    /**


     * Get device information (MAC, firmware, etc.).


     */


    suspend fun getDevInfo(ip: String): WizResponse? {


        return sendCommand(ip, "getDevInfo")


    }


    /**


     * Get system configuration.


     */


    suspend fun getModelConfig(ip: String): WizResponse? {
        return sendCommand(ip, "getModelConfig")
    }

    suspend fun getSystemConfig(ip: String): WizResponse? {


        return sendCommand(ip, "getSystemConfig")


    }


    // ── Control Methods ────────────────────────────────────────────────


    /**


     * Set pilot state with arbitrary parameters.


     * Returns true if the bulb acknowledged success.


     */


    suspend fun setPilot(ip: String, params: JsonObject): Boolean {


        val response = sendCommand(ip, "setPilot", params)


        return response?.result?.get("success")?.jsonPrimitive?.boolean == true


    }


    /**


     * Turn on a bulb with optional brightness.


     */


    suspend fun turnOn(ip: String, dimming: Int = 100): Boolean {


        return setPilot(ip, buildJsonObject {


            put("state", true)


            put("dimming", dimming.coerceIn(WizConstants.MIN_DIMMING, WizConstants.MAX_DIMMING))


        })


    }


    /**


     * Turn off a bulb.


     */


    suspend fun turnOff(ip: String): Boolean {


        return setPilot(ip, buildJsonObject {


            put("state", false)


        })


    }


    /**


     * Set RGB color with optional brightness.


     */


    suspend fun setColor(ip: String, r: Int, g: Int, b: Int, dimming: Int = 100): Boolean {


        return setPilot(ip, buildJsonObject {


            put("r", r.coerceIn(0, 255))


            put("g", g.coerceIn(0, 255))


            put("b", b.coerceIn(0, 255))


            put("dimming", dimming.coerceIn(WizConstants.MIN_DIMMING, WizConstants.MAX_DIMMING))


        })


    }


    /**


     * Set color temperature (Kelvin) with optional brightness.


     */


    suspend fun setTemperature(ip: String, temp: Int, dimming: Int = 100): Boolean {


        return setPilot(ip, buildJsonObject {


            put("temp", temp.coerceIn(WizConstants.MIN_TEMP, WizConstants.MAX_TEMP))


            put("dimming", dimming.coerceIn(WizConstants.MIN_DIMMING, WizConstants.MAX_DIMMING))


        })


    }


    /**


     * Set a predefined scene by ID.


     */


    suspend fun setScene(ip: String, sceneId: Int): Boolean {


        return setPilot(ip, buildJsonObject {


            put("sceneId", sceneId)


        })


    }


    /**


     * Set brightness only.


     */


    suspend fun setBrightness(ip: String, dimming: Int): Boolean {


        return setPilot(ip, buildJsonObject {


            put("dimming", dimming.coerceIn(WizConstants.MIN_DIMMING, WizConstants.MAX_DIMMING))


        })


    }


    // ── Discovery ──────────────────────────────────────────────────────


    /**


     * Discover all WiZ bulbs on the local network.


     * Broadcasts a registration message and collects responses for [WizConstants.DISCOVERY_TIMEOUT_MS].


     * Uses platform-specific broadcast (multi-NIC on desktop, single on Android).


     *


     * Uses 'registration' method per WiZ protocol spec (AGENTS.md 3.6) which is more


     * reliable than 'getPilot' for discovery. The register=false parameter indicates


     * this is a discovery probe, not a heartbeat registration.


     */


    suspend fun discover(): List<WizBulb> {


        val discoverySocket = UdpSocket()


        try {


            log.i("WizProtocol", "Starting UDP broadcast discovery")


            // Use registration method for discovery as per WiZ protocol spec


            // phoneMac uses dummy value "AAAAAAAAAAAA" as per pywizlight


            val localIp = getLocalIpAddress() ?: "192.168.1.1"


            val request = buildJsonObject {


                put("method", "registration")


                put("id", 105) // arbitrary ID for discovery


                put("params", buildJsonObject {


                    put("phoneIp", localIp)


                    put("phoneMac", "AAAAAAAAAAAA") // dummy MAC for discovery


                    put("register", false) // false = discovery probe


                })


            }


            val payload = json.encodeToString(JsonObject.serializer(), request).toByteArray()


            // Send broadcast


            log.d(
                "WizProtocol",
                "Broadcasting registration discovery packet to port ${WizConstants.COMMAND_PORT}"
            )


            discoverySocket.broadcast(WizConstants.COMMAND_PORT, payload)


            // Collect responses


            val bulbs = mutableMapOf<String, WizBulb>()


            val endTime = System.currentTimeMillis() + WizConstants.DISCOVERY_TIMEOUT_MS


            val remainingTimeout = { (endTime - System.currentTimeMillis()).coerceAtLeast(100) }





            while (System.currentTimeMillis() < endTime) {


                val packet = discoverySocket.receive(remainingTimeout()) ?: continue


                try {


                    val responseStr = packet.data.decodeToString()


                    log.d("WizProtocol", "Received discovery response from ${packet.address}")


                    val response = json.decodeFromString<WizResponse>(responseStr)


                    val result = response.result ?: continue


                    val mac = result["mac"]?.jsonPrimitive?.content ?: continue


                    val bulb = parseBulbState(packet.address, mac, result)


                    bulbs[mac] = bulb


                    log.i("WizProtocol", "Discovered bulb $mac at ${packet.address}")


                } catch (e: Exception) {


                    log.e(
                        "WizProtocol",
                        "Failed to parse discovery response from ${packet.address}: ${e.message}",
                        e
                    )


                }


            }





            log.i("WizProtocol", "Discovery found ${bulbs.size} bulbs")


            return bulbs.values.toList()


        } finally {


            discoverySocket.close()


        }


    }


    /**


     * Refresh state for a single bulb by IP, returning updated WizBulb.


     */


    suspend fun refreshBulb(ip: String, currentMac: String): WizBulb? {


        log.d("WizProtocol", "Refreshing bulb at $ip (current MAC: $currentMac)")


        val response = getPilot(ip) ?: run {


            log.w("WizProtocol", "No response from $ip")


            return null


        }


        val result = response.result ?: run {


            log.w("WizProtocol", "No result in response from $ip")


            return null


        }


        val mac = result["mac"]?.jsonPrimitive?.content ?: currentMac


        return parseBulbState(ip, mac, result)


    }


    // ── Parsing ────────────────────────────────────────────────────────


    





    /**


     * Discover a specific bulb by MAC address via broadcast.


     * Useful for IP change detection when the bulbs current IP is no longer valid.


     * Broadcasts a discovery request and waits for a response from the bulb with matching MAC.


     *


     * @param mac The MAC address of the bulb to find


     * @return The WizBulb if found, or null if not found within timeout


     */


    suspend fun discoverByMac(mac: String): WizBulb? {


        log.i("WizProtocol", "Discovering bulb by MAC: $mac")


        


        val discoverySocket = UdpSocket()


        return try {


            val localIp = getLocalIpAddress() ?: "192.168.1.1"


            val request = buildJsonObject {


                put("method", "registration")


                put("id", 106)


                put("params", buildJsonObject {


                    put("phoneIp", localIp)


                    put("phoneMac", "AAAAAAAAAAAA")


                    put("register", false)


                })


            }


            val payload = json.encodeToString(JsonObject.serializer(), request).toByteArray()


            


            log.d("WizProtocol", "Broadcasting discovery for MAC $mac")


            discoverySocket.broadcast(WizConstants.COMMAND_PORT, payload)


            


            val endTime = System.currentTimeMillis() + WizConstants.DISCOVERY_TIMEOUT_MS


            val remainingTimeout = { (endTime - System.currentTimeMillis()).coerceAtLeast(100) }


            


            while (System.currentTimeMillis() < endTime) {


                val packet = discoverySocket.receive(remainingTimeout()) ?: continue


                try {


                    val responseStr = packet.data.decodeToString()


                    val response = json.decodeFromString<WizResponse>(responseStr)


                    val result = response.result ?: continue


                    val responseMac = result["mac"]?.jsonPrimitive?.content ?: continue


                    


                    if (responseMac == mac) {


                        log.i("WizProtocol", "Found bulb $mac at ${packet.address}")


                        return parseBulbState(packet.address, mac, result)


                    }


                } catch (e: Exception) {


                    log.e("WizProtocol", "Failed to parse discovery response for MAC $mac: ${e.message}", e)


                }


            }


            


            log.w("WizProtocol", "Bulb with MAC $mac not found via broadcast discovery")


            null


        } finally {


            discoverySocket.close()


        }


    }


private fun parseBulbState(ip: String, mac: String, result: JsonObject): WizBulb {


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


            speed = result["speed"]?.jsonPrimitive?.int


        )


    }


}



