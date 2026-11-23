package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.WizErrorCode
import com.rtapps.bulbous.model.WizResponse
import com.rtapps.bulbous.protocol.core.BulbousProtocolCore
import com.rtapps.bulbous.protocol.core.WizBulbControl
import com.rtapps.bulbous.protocol.core.WizDiscovery
import kotlinx.serialization.json.JsonObject

/**
 * Hand-rolled fake combining [BulbousProtocolCore], [WizBulbControl] and [WizDiscovery] —
 * the three interfaces [com.rtapps.bulbous.repository.BulbRepository] takes in its primary
 * constructor. No mocking library, per project testing standards.
 *
 * Behavior is controlled via simple mutable fields/maps so tests can script success/failure
 * per call without a real UDP socket.
 */
class FakeBulbousProtocol : BulbousProtocolCore, WizBulbControl, WizDiscovery {

    /** When true, every control operation (turnOn/turnOff/setBrightness/etc.) fails. */
    var failControlCalls: Boolean = false

    /** IPs for which control operations fail, independent of [failControlCalls] — lets tests script partial room failures. */
    val failControlForIp: MutableSet<String> = mutableSetOf()

    /**
     * IPs whose writes the bulb refuses the way firmware does when the WiZ app's local-control
     * scope is not "Allow all controls": `setPilot` answers `-32602 Invalid params` (a typed
     * protocol failure, unlike [failControlCalls]'s generic one).
     */
    val localControlRefusedForIp: MutableSet<String> = mutableSetOf()

    /** When true, [discover] returns a failure. */
    var failDiscover: Boolean = false

    /** Bulbs to return from [discover]. */
    var discoveredBulbs: List<WizBulb> = emptyList()

    /** Bulbs keyed by mac available for [discoverByMac]. */
    val discoverableByMac: MutableMap<String, WizBulb> = mutableMapOf()

    /** Bulbs keyed by mac to return from [refreshBulb]; if absent, refresh fails. */
    val refreshableByMac: MutableMap<String, WizBulb> = mutableMapOf()

    /**
     * The failure [refreshBulb] returns for a mac with no [refreshableByMac] entry. Defaults to a
     * refused/malformed answer (the bulb was reached); tests script
     * [com.rtapps.bulbous.model.WizError.NoAnswerError] to stand for a bulb that stopped
     * answering, and a send failure to stand for the app's own blocked network access.
     */
    var refreshFailure: Throwable = WizError.ProtocolError("refresh failed")

    /** Records (mac, fetchCapabilities) per [refreshBulb] call for capability-skip assertions. */
    val refreshCapabilityRequests: MutableList<Pair<String, Boolean>> = mutableListOf()

    /** Scripted config results for the Bulb details queries; null = that query fails. */
    var devInfoResult: JsonObject? = null
    var systemConfigResult: JsonObject? = null
    var userConfigResult: JsonObject? = null

    /** Every config query the repository asked for, in order ("getDevInfo", ...). */
    val configQueries: MutableList<String> = mutableListOf()

    /** IPs passed to [reboot], in order. */
    val rebootCalls: MutableList<String> = mutableListOf()

    var resetRateLimiterCallCount: Int = 0
        private set
    var closeCallCount: Int = 0
        private set

    val turnOnCalls: MutableList<Pair<String, Int>> = mutableListOf()
    val turnOffCalls: MutableList<String> = mutableListOf()

    /**
     * IPs sent the bare Rhythm re-activation. Kept apart from [turnOnCalls] because the whole
     * point of that command is what it does NOT carry — an assertion on this list alone, with
     * every other command list empty, is the "no dimming/temp/sceneId/speed" check.
     */
    val reactivateRhythmCalls: MutableList<String> = mutableListOf()
    val setBrightnessCalls: MutableList<Pair<String, Int>> = mutableListOf()
    val setTemperatureCalls: MutableList<Triple<String, Int, Int>> = mutableListOf()
    val setColorCalls: MutableList<List<Int>> = mutableListOf()
    val setSceneCalls: MutableList<Pair<String, Int>> = mutableListOf()

    override suspend fun sendCommand(ip: String, method: String, params: JsonObject?): Result<WizResponse> =
        Result.failure(WizError.NetworkError("not implemented in fake"))

    override suspend fun sendCommandSingleShot(ip: String, method: String, params: JsonObject?): Result<WizResponse> =
        Result.failure(WizError.NetworkError("not implemented in fake"))

    override suspend fun discover(): Result<List<WizBulb>> =
        if (failDiscover) Result.failure(WizError.DiscoveryError("discover failed")) else Result.success(discoveredBulbs)

    override suspend fun discoverByMac(mac: String): Result<WizBulb> =
        discoverableByMac[mac]?.let { Result.success(it) }
            ?: Result.failure(WizError.DiscoveryError("Bulb with MAC $mac not found via broadcast discovery"))

    override suspend fun refreshBulb(ip: String, mac: String, fetchCapabilities: Boolean): Result<WizBulb> {
        refreshCapabilityRequests.add(mac to fetchCapabilities)
        return refreshableByMac[mac]?.let { Result.success(it) }
            ?: Result.failure(refreshFailure)
    }

    override suspend fun getPilot(ip: String): Result<WizResponse> = Result.failure(WizError.NetworkError("not implemented in fake"))
    override suspend fun getSystemConfig(ip: String): Result<WizResponse> =
        configQuery("getSystemConfig", systemConfigResult)
    override suspend fun getDevInfo(ip: String): Result<WizResponse> =
        configQuery("getDevInfo", devInfoResult)
    override suspend fun getUserConfig(ip: String): Result<WizResponse> =
        configQuery("getUserConfig", userConfigResult)
    override suspend fun getModelConfig(ip: String): Result<WizResponse> =
        configQuery("getModelConfig", null)

    /** Records the query and answers with its scripted result, or fails when none is scripted. */
    private fun configQuery(method: String, payload: JsonObject?): Result<WizResponse> {
        configQueries.add(method)
        return payload?.let { Result.success(WizResponse(method = method, result = it)) }
            ?: Result.failure(WizError.NetworkError("$method not implemented in fake"))
    }

    override suspend fun resetRateLimiter() {
        resetRateLimiterCallCount++
    }

    override fun close() {
        closeCallCount++
    }

    /** The bulb's own `-32602` refusal, which on current firmware is its local-control scope. */
    private fun refusedWrite(): Result<Boolean> =
        Result.failure(WizError.ProtocolError(WizErrorCode.INVALID_PARAMS.message, code = WizErrorCode.INVALID_PARAMS))

    override suspend fun turnOn(ip: String, dimming: Int): Result<Boolean> {
        turnOnCalls.add(ip to dimming)
        if (ip in localControlRefusedForIp) return refusedWrite()
        return if (failControlCalls || ip in failControlForIp) Result.failure(WizError.NetworkError("turnOn failed")) else Result.success(true)
    }

    override suspend fun turnOff(ip: String): Result<Boolean> {
        turnOffCalls.add(ip)
        if (ip in localControlRefusedForIp) return refusedWrite()
        return if (failControlCalls || ip in failControlForIp) Result.failure(WizError.NetworkError("turnOff failed")) else Result.success(true)
    }

    override suspend fun reactivateRhythm(ip: String): Result<Boolean> {
        reactivateRhythmCalls.add(ip)
        if (ip in localControlRefusedForIp) return refusedWrite()
        return if (failControlCalls || ip in failControlForIp) Result.failure(WizError.NetworkError("reactivateRhythm failed")) else Result.success(true)
    }

    override suspend fun setBrightness(ip: String, dimming: Int): Result<Boolean> {
        setBrightnessCalls.add(ip to dimming)
        if (ip in localControlRefusedForIp) return refusedWrite()
        return if (failControlCalls) Result.failure(WizError.NetworkError("setBrightness failed")) else Result.success(true)
    }

    override suspend fun setTemperature(ip: String, temp: Int, dimming: Int): Result<Boolean> {
        setTemperatureCalls.add(Triple(ip, temp, dimming))
        if (ip in localControlRefusedForIp) return refusedWrite()
        return if (failControlCalls) Result.failure(WizError.NetworkError("setTemperature failed")) else Result.success(true)
    }

    override suspend fun setColor(ip: String, r: Int, g: Int, b: Int, dimming: Int): Result<Boolean> {
        setColorCalls.add(listOf(r, g, b, dimming))
        if (ip in localControlRefusedForIp) return refusedWrite()
        return if (failControlCalls) Result.failure(WizError.NetworkError("setColor failed")) else Result.success(true)
    }

    override suspend fun setScene(ip: String, sceneId: Int): Result<Boolean> {
        setSceneCalls.add(ip to sceneId)
        if (ip in localControlRefusedForIp) return refusedWrite()
        return if (failControlCalls) Result.failure(WizError.NetworkError("setScene failed")) else Result.success(true)
    }

    override suspend fun pulse(ip: String, delta: Int, duration: Int): Result<Boolean> =
        if (failControlCalls) Result.failure(WizError.NetworkError("pulse failed")) else Result.success(true)

    override suspend fun reboot(ip: String): Result<Boolean> {
        rebootCalls.add(ip)
        return if (failControlCalls) Result.failure(WizError.NetworkError("reboot failed")) else Result.success(true)
    }

    override suspend fun reset(ip: String): Result<Boolean> =
        if (failControlCalls) Result.failure(WizError.NetworkError("reset failed")) else Result.success(true)

    override suspend fun scanSubnet(subnet: String): List<WizBulb> = emptyList()

    override suspend fun scanSubnet(subnet: String, onProgress: (String, WizBulb?) -> Unit): List<WizBulb> = emptyList()

    override suspend fun registerForHeartbeats(ip: String, mac: String): Result<Boolean> = Result.success(true)

    override suspend fun unregisterFromHeartbeats(ip: String, mac: String): Result<Boolean> = Result.success(true)
}
