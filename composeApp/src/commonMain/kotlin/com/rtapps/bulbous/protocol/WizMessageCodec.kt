package com.rtapps.bulbous.protocol

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizRequest
import com.rtapps.bulbous.model.WizResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Pure request-building / response-parsing logic for the WiZ UDP JSON protocol.
 *
 * Extracted out of [BulbousProtocol] so the JSON shape (setPilot/getPilot/registration
 * requests, getPilot/discovery response parsing, and the request-id cross-talk guard)
 * can be unit tested without a real socket. No behavior change versus the previous
 * inline logic in [BulbousProtocol] — this is a pure code move.
 */
object WizMessageCodec {

    /** Shared lenient JSON instance matching [BulbousProtocol]'s configuration. */
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Encode a [WizRequest] (method + id + params) to its UDP wire-format JSON bytes-as-string form.
     */
    fun encodeRequest(request: WizRequest): String =
        json.encodeToString(WizRequest.serializer(), request)

    /**
     * Decode raw UDP payload text into a [WizResponse].
     * Throws (does not catch) on malformed JSON / shape mismatch — callers decide how to handle it,
     * matching the previous inline `json.decodeFromString(...)` call sites in [BulbousProtocol].
     */
    fun decodeResponse(payloadText: String): WizResponse =
        json.decodeFromString(WizResponse.serializer(), payloadText)

    /**
     * Builds the `setPilot` params object for a plain on/off + brightness command.
     */
    fun buildSetPilotStateParams(state: Boolean, dimming: Int? = null): JsonObject = buildJsonObject {
        put("state", state)
        if (dimming != null) put("dimming", dimming)
    }

    /** Builds the `setPilot` params object for a brightness-only command. */
    fun buildSetPilotBrightnessParams(dimming: Int): JsonObject = buildJsonObject {
        put("dimming", dimming)
    }

    /** Builds the `setPilot` params object for a color-temperature command. */
    fun buildSetPilotTemperatureParams(temp: Int, dimming: Int): JsonObject = buildJsonObject {
        put("temp", temp)
        put("dimming", dimming)
    }

    /** Builds the `setPilot` params object for an RGB color command. */
    fun buildSetPilotColorParams(r: Int, g: Int, b: Int, dimming: Int): JsonObject = buildJsonObject {
        put("r", r)
        put("g", g)
        put("b", b)
        put("dimming", dimming)
    }

    /** Builds the `setPilot` params object for a scene command. */
    fun buildSetPilotSceneParams(sceneId: Int): JsonObject = buildJsonObject {
        put("sceneId", sceneId)
    }

    /** Builds the `pulse` params object. */
    fun buildPulseParams(delta: Int, duration: Int): JsonObject = buildJsonObject {
        put("delta", delta)
        put("duration", duration)
    }

    /** Builds a full `getPilot` request envelope (method/id/empty params) as raw JSON. */
    fun buildGetPilotRequest(id: Int): JsonObject = buildJsonObject {
        put("method", "getPilot")
        put("id", id)
        put("params", buildJsonObject {})
    }

    /** Builds a full `registration` request envelope used for discovery / heartbeat (un)registration. */
    fun buildRegistrationRequest(id: Int?, phoneIp: String, phoneMac: String, register: Boolean): JsonObject = buildJsonObject {
        put("method", "registration")
        if (id != null) put("id", id)
        put("params", buildJsonObject {
            put("phoneIp", phoneIp)
            put("phoneMac", phoneMac)
            put("register", register)
        })
    }

    /**
     * The UDP cross-talk guard: a response is only accepted for a given in-flight request
     * if its `id` matches the request id we sent. Bulbs broadcast on the same port, so without
     * this check a response meant for a different in-flight request (or a different app instance)
     * could be misapplied.
     */
    fun isMatchingResponse(response: WizResponse, expectedId: Int): Boolean = response.id == expectedId

    /**
     * Parses a `getPilot`/discovery `result` JSON object (plus optional `getSystemConfig` result)
     * into a [WizBulb]. Pure function - no I/O.
     */
    fun parseBulbState(ip: String, mac: String, result: JsonObject, systemConfig: JsonObject? = null): WizBulb {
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

    /**
     * Extracts the `mac` field from a discovery/getPilot response `result` object, if present.
     */
    fun extractMac(result: JsonObject): String? = result["mac"]?.jsonPrimitive?.content

    /**
     * True if a decoded [WizResponse] represents a usable discovery reply: matches the
     * expected request id, is one of the discovery-capable methods, and carries a result payload.
     */
    fun isDiscoveryReply(response: WizResponse, expectedId: Int): Boolean =
        response.id == expectedId &&
            (response.method == "getPilot" || response.method == "registration") &&
            response.result != null
}
