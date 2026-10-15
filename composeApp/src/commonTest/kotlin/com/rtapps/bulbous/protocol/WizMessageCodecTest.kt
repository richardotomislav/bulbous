package com.rtapps.bulbous.protocol

import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizRequest
import com.rtapps.bulbous.model.WizResponse
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests for [WizMessageCodec] — pure JSON request-building / response-parsing logic
 * extracted from [BulbousProtocol]. No sockets involved.
 */
class WizMessageCodecTest {

    // ── setPilot request building ───────────────────────────────────

    @Test
    fun `buildSetPilotStateParams builds correct json for turn on with brightness`() {
        val params = WizMessageCodec.buildSetPilotStateParams(state = true, dimming = 80)
        assertEquals(true, params["state"]?.jsonPrimitive?.boolean)
        assertEquals("80", params["dimming"].toString())
    }

    @Test
    fun `buildSetPilotStateParams omits dimming when not provided`() {
        val params = WizMessageCodec.buildSetPilotStateParams(state = false)
        assertFalse(params.containsKey("dimming"))
        assertEquals("false", params["state"].toString())
    }

    @Test
    fun `buildSetPilotBrightnessParams builds correct json for brightness params`() {
        val params = WizMessageCodec.buildSetPilotBrightnessParams(dimming = 55)
        assertEquals(1, params.size)
        assertEquals("55", params["dimming"].toString())
    }

    @Test
    fun `buildSetPilotTemperatureParams builds correct json for temperature params`() {
        val params = WizMessageCodec.buildSetPilotTemperatureParams(temp = 4200, dimming = 90)
        assertEquals("4200", params["temp"].toString())
        assertEquals("90", params["dimming"].toString())
    }

    @Test
    fun `buildSetPilotColorParams builds correct json for color params`() {
        val params = WizMessageCodec.buildSetPilotColorParams(r = 255, g = 128, b = 0, dimming = 80)
        assertEquals("255", params["r"].toString())
        assertEquals("128", params["g"].toString())
        assertEquals("0", params["b"].toString())
        assertEquals("80", params["dimming"].toString())
    }

    @Test
    fun `buildSetPilotSceneParams builds correct json for scene params`() {
        val params = WizMessageCodec.buildSetPilotSceneParams(sceneId = 5)
        assertEquals(1, params.size)
        assertEquals("5", params["sceneId"].toString())
    }

    @Test
    fun `buildPulseParams builds correct json for pulse params`() {
        val params = WizMessageCodec.buildPulseParams(delta = -50, duration = 1000)
        assertEquals("-50", params["delta"].toString())
        assertEquals("1000", params["duration"].toString())
    }

    @Test
    fun `encodeRequest produces expected wire format for setPilot`() {
        val request = WizRequest(method = "setPilot", id = 7, params = WizMessageCodec.buildSetPilotStateParams(true, 100))
        val encoded = WizMessageCodec.encodeRequest(request)
        assertTrue(encoded.contains("\"method\":\"setPilot\""))
        assertTrue(encoded.contains("\"id\":7"))
        assertTrue(encoded.contains("\"state\":true"))
        assertTrue(encoded.contains("\"dimming\":100"))
    }

    // ── getPilot / registration envelope building ───────────────────

    @Test
    fun `buildGetPilotRequest builds envelope with method id and empty params`() {
        val request = WizMessageCodec.buildGetPilotRequest(id = 42)
        assertEquals("getPilot", request["method"]?.jsonPrimitive?.contentOrNull)
        assertEquals(42, request["id"]?.jsonPrimitive?.int)
        assertNotNull(request["params"])
    }

    @Test
    fun `buildRegistrationRequest builds discovery registration envelope`() {
        val request = WizMessageCodec.buildRegistrationRequest(
            id = 10,
            phoneIp = "192.168.1.50",
            phoneMac = "AAAAAAAAAAAA",
            register = false
        )
        assertEquals("registration", request["method"]?.jsonPrimitive?.contentOrNull)
        assertEquals(10, request["id"]?.jsonPrimitive?.int)
        val params = request["params"]!!.let { it as JsonObject }
        assertEquals("192.168.1.50", params["phoneIp"]?.jsonPrimitive?.contentOrNull)
        assertEquals("AAAAAAAAAAAA", params["phoneMac"]?.jsonPrimitive?.contentOrNull)
        assertEquals(false, params["register"]?.jsonPrimitive?.boolean)
    }

    // ── getPilot response parsing ───────────────────────────────────

    @Test
    fun `decodeResponse parses valid getPilot response for color temperature bulb`() {
        val payload = """
            {"method":"getPilot","id":1,"result":{"mac":"AABBCCDDEEFF","state":true,"dimming":75,"temp":4000,"rssi":-55}}
        """.trimIndent()
        val response = WizMessageCodec.decodeResponse(payload)
        assertEquals("getPilot", response.method)
        assertEquals(1, response.id)
        assertNotNull(response.result)
        val bulb = WizMessageCodec.parseBulbState("192.168.1.10", "AABBCCDDEEFF", response.result)
        assertEquals(true, bulb.state)
        assertEquals(75, bulb.dimming)
        assertEquals(4000, bulb.temp)
        assertEquals(-55, bulb.rssi)
        assertEquals(true, bulb.hasTemp)
        assertNull(bulb.hasRgb)
    }

    @Test
    fun `decodeResponse parses valid getPilot response for rgb scene bulb`() {
        val payload = """
            {"method":"getPilot","id":2,"result":{"mac":"112233445566","state":true,"dimming":100,"r":255,"g":0,"b":0,"sceneId":4,"rssi":-40}}
        """.trimIndent()
        val response = WizMessageCodec.decodeResponse(payload)
        val bulb = WizMessageCodec.parseBulbState("192.168.1.11", "112233445566", response.result!!)
        assertEquals(255, bulb.r)
        assertEquals(0, bulb.g)
        assertEquals(0, bulb.b)
        assertEquals(4, bulb.sceneId)
        assertEquals(true, bulb.hasRgb)
    }

    @Test
    fun `decodeResponse parses valid getPilot response for rhythm dynamic scene bulb`() {
        val payload = """
            {"method":"getPilot","id":3,"result":{"mac":"AABBCCDDEE11","state":true,"dimming":90,"sceneId":31,"speed":100,"rssi":-60}}
        """.trimIndent()
        val response = WizMessageCodec.decodeResponse(payload)
        val bulb = WizMessageCodec.parseBulbState("192.168.1.12", "AABBCCDDEE11", response.result!!)
        assertEquals(31, bulb.sceneId)
        assertEquals(100, bulb.speed)
    }

    @Test
    fun `parseBulbState merges cctRange and moduleName from systemConfig result`() {
        val pilotResult = buildJsonObject {
            put("mac", "AABBCCDDEEFF")
            put("state", true)
            put("dimming", 50)
        }
        val systemConfig = buildJsonObject {
            put("moduleName", "ESP01_SHRGB1C_31")
            put("cctRange", buildJsonArray {
                add(JsonPrimitive(2200))
                add(JsonPrimitive(2700))
                add(JsonPrimitive(6500))
                add(JsonPrimitive(6500))
            })
        }
        val bulb = WizMessageCodec.parseBulbState("192.168.1.13", "AABBCCDDEEFF", pilotResult, systemConfig)
        assertEquals("ESP01_SHRGB1C_31", bulb.moduleName)
        assertEquals(listOf(2200, 2700, 6500, 6500), bulb.cctRange)
    }

    // ── capability resolution (ticket #20) ──────────────────────────
    // Real payloads below are the ones documented in docs/wiz-protocol.md.

    @Test
    fun `white-only payload resolves to no color and the reported kelvin window`() {
        val pilotResult = buildJsonObject {
            put("mac", "A8BB50CB7250")
            put("state", true)
            put("dimming", 18)
            put("temp", 2700)
            put("schdPsetId", 5)
        }
        val systemConfig = buildJsonObject { put("moduleName", "ESP03_SHTW1C_01") }
        val modelConfig = buildJsonObject {
            put("cctRange", buildJsonArray {
                add(JsonPrimitive(2700))
                add(JsonPrimitive(2700))
                add(JsonPrimitive(6500))
                add(JsonPrimitive(6500))
            })
        }

        val bulb = WizMessageCodec.parseBulbState(
            "192.0.2.10", "A8BB50CB7250", pilotResult, systemConfig, modelConfig
        )

        assertFalse(bulb.supportsRgb, "a TW bulb reports temp, never r/g/b")
        assertTrue(bulb.supportsTemp)
        assertEquals(2700..6500, bulb.capability.tempRange, "the window comes from the reported cctRange")
        assertNull(bulb.r)
        assertNull(bulb.g)
        assertNull(bulb.b)
    }

    @Test
    fun `rgb payload resolves to color even under a white module name`() {
        val pilotResult = buildJsonObject {
            put("mac", "112233445566")
            put("state", true)
            put("dimming", 80)
            put("r", 255)
            put("g", 0)
            put("b", 0)
        }
        // Report-then-hint: the reported channels are evidence, the module name is only a hint.
        val systemConfig = buildJsonObject { put("moduleName", "ESP03_SHTW1C_01") }

        val bulb = WizMessageCodec.parseBulbState("192.0.2.11", "112233445566", pilotResult, systemConfig)

        assertTrue(bulb.supportsRgb)
    }

    @Test
    fun `missing range fields leave the capability unknown and optimistic`() {
        val pilotResult = buildJsonObject {
            put("mac", "AABBCCDDEEFF")
            put("state", true)
        }

        val bulb = WizMessageCodec.parseBulbState("192.168.1.40", "AABBCCDDEEFF", pilotResult)

        assertNull(bulb.cctRange)
        assertTrue(bulb.supportsRgb, "unknown capability keeps every control")
        assertTrue(bulb.supportsTemp)
        assertEquals(WizConstants.MIN_TEMP..WizConstants.MAX_TEMP, bulb.capability.tempRange)
    }

    @Test
    fun `older firmware range falls back to the user config extRange then whiteRange`() {
        val pilotResult = buildJsonObject {
            put("mac", "AABBCCDDEEFF")
            put("state", true)
            put("temp", 3000)
        }
        val extendedRange = buildJsonObject {
            put("extRange", buildJsonArray { add(JsonPrimitive(2200)); add(JsonPrimitive(6500)) })
            put("whiteRange", buildJsonArray { add(JsonPrimitive(2700)); add(JsonPrimitive(6500)) })
        }
        val whiteRangeOnly = buildJsonObject {
            put("whiteRange", buildJsonArray { add(JsonPrimitive(2700)); add(JsonPrimitive(6500)) })
        }

        val extended = WizMessageCodec.parseBulbState(
            "192.168.1.41", "AABBCCDDEEFF", pilotResult, null, null, extendedRange
        )
        val white = WizMessageCodec.parseBulbState(
            "192.168.1.42", "AABBCCDDEEFF", pilotResult, null, null, whiteRangeOnly
        )

        assertEquals(2200..6500, extended.capability.tempRange)
        assertEquals(2700..6500, white.capability.tempRange)
    }

    @Test
    fun `model config cctRange overrides the user config fallback`() {
        val pilotResult = buildJsonObject { put("mac", "AABBCCDDEEFF"); put("state", true); put("temp", 3000) }
        val modelConfig = buildJsonObject {
            put("cctRange", buildJsonArray { add(JsonPrimitive(1500)); add(JsonPrimitive(2200)); add(JsonPrimitive(4000)); add(JsonPrimitive(6500)) })
        }
        val userConfig = buildJsonObject {
            put("extRange", buildJsonArray { add(JsonPrimitive(2700)); add(JsonPrimitive(6500)) })
        }

        val bulb = WizMessageCodec.parseBulbState(
            "192.168.1.43", "AABBCCDDEEFF", pilotResult, null, modelConfig, userConfig
        )

        // cctRange is [min, warm default, cool default, max]: the window is its min and max, not
        // its two middle defaults.
        assertEquals(1500..6500, bulb.capability.tempRange)
    }

    @Test
    fun `capability configs tolerate wrong json types and json null`() {
        val pilotResult = buildJsonObject { put("mac", "AABBCCDDEEFF"); put("state", true) }
        val modelConfig = buildJsonObject { put("cctRange", JsonPrimitive("snap")) }
        val userConfig = buildJsonObject { put("extRange", JsonNull); put("whiteRange", JsonPrimitive(1234)) }

        val bulb = WizMessageCodec.parseBulbState(
            "192.168.1.44", "AABBCCDDEEFF", pilotResult, null, modelConfig, userConfig
        )

        assertNull(bulb.cctRange)
        assertEquals(WizConstants.MIN_TEMP..WizConstants.MAX_TEMP, bulb.capability.tempRange)
    }

    @Test
    fun `rhythm preset id parses when reported and stays null when not`() {
        val followingRhythm = buildJsonObject {
            put("mac", "A8BB50CB7250")
            put("state", true)
            put("sceneId", 14)
            put("schdPsetId", 9)
        }
        val notFollowingRhythm = buildJsonObject {
            put("mac", "A8BB50CB7250")
            put("state", true)
            put("sceneId", 0)
            put("schdPsetId", JsonNull)
        }

        assertEquals(9, WizMessageCodec.parseBulbState("192.0.2.10", "A8BB50CB7250", followingRhythm).schdPsetId)
        assertNull(WizMessageCodec.parseBulbState("192.0.2.10", "A8BB50CB7250", notFollowingRhythm).schdPsetId)
    }

    @Test
    fun `decodeResponse with malformed json throws instead of silently returning`() {
        val malformed = """{"method":"getPilot","id":1,"result":{"mac":"AABBCCDDEEFF" """ // truncated / unterminated
        assertFailsWith<Exception> {
            WizMessageCodec.decodeResponse(malformed)
        }
    }

    @Test
    fun `decodeResponse with completely invalid json throws`() {
        assertFailsWith<Exception> {
            WizMessageCodec.decodeResponse("not json at all")
        }
    }

    // ── mismatched id / UDP cross-talk guard ────────────────────────

    @Test
    fun `isMatchingResponse returns true when response id matches expected id`() {
        val response = WizResponse(method = "getPilot", id = 99, result = buildJsonObject { })
        assertTrue(WizMessageCodec.isMatchingResponse(response, expectedId = 99))
    }

    @Test
    fun `isMatchingResponse returns false for mismatched id from udp cross-talk`() {
        // Regression guard: this repo had a real UDP cross-talk bug where a response meant for
        // a different in-flight request (or different app instance) was misapplied because the
        // response id wasn't checked against the expected request id.
        val response = WizResponse(method = "getPilot", id = 5, result = buildJsonObject { })
        assertFalse(WizMessageCodec.isMatchingResponse(response, expectedId = 99))
    }

    @Test
    fun `isMatchingResponse returns false when response id is null`() {
        val response = WizResponse(method = "getPilot", id = null, result = buildJsonObject { })
        assertFalse(WizMessageCodec.isMatchingResponse(response, expectedId = 99))
    }

    // ── discovery / registration response parsing ───────────────────

    @Test
    fun `isDiscoveryReply accepts matching getPilot discovery response`() {
        val response = WizResponse(
            method = "getPilot",
            id = 7,
            result = buildJsonObject { put("mac", "AABBCCDDEEFF") }
        )
        assertTrue(WizMessageCodec.isDiscoveryReply(response, expectedId = 7))
    }

    @Test
    fun `isDiscoveryReply accepts matching registration discovery response`() {
        val response = WizResponse(
            method = "registration",
            id = 7,
            result = buildJsonObject { put("mac", "AABBCCDDEEFF") }
        )
        assertTrue(WizMessageCodec.isDiscoveryReply(response, expectedId = 7))
    }

    @Test
    fun `isDiscoveryReply rejects response with mismatched id`() {
        val response = WizResponse(
            method = "getPilot",
            id = 1,
            result = buildJsonObject { put("mac", "AABBCCDDEEFF") }
        )
        assertFalse(WizMessageCodec.isDiscoveryReply(response, expectedId = 7))
    }

    @Test
    fun `isDiscoveryReply rejects response with unrelated method`() {
        val response = WizResponse(
            method = "setPilot",
            id = 7,
            result = buildJsonObject { put("success", true) }
        )
        assertFalse(WizMessageCodec.isDiscoveryReply(response, expectedId = 7))
    }

    @Test
    fun `isDiscoveryReply rejects response with null result`() {
        val response = WizResponse(method = "getPilot", id = 7, result = null)
        assertFalse(WizMessageCodec.isDiscoveryReply(response, expectedId = 7))
    }

    @Test
    fun `extractMac reads mac field from discovery result`() {
        val result = buildJsonObject { put("mac", "AABBCCDDEEFF") }
        assertEquals("AABBCCDDEEFF", WizMessageCodec.extractMac(result))
    }

    @Test
    fun `extractMac returns null when mac field absent`() {
        val result = buildJsonObject { put("state", true) }
        assertNull(WizMessageCodec.extractMac(result))
    }

    @Test
    fun `registration discovery response parses into WizBulb via parseBulbState`() {
        val payload = """
            {"method":"registration","id":11,"result":{"mac":"AA11BB22CC33","state":false,"dimming":10,"rssi":-70}}
        """.trimIndent()
        val response = WizMessageCodec.decodeResponse(payload)
        assertTrue(WizMessageCodec.isDiscoveryReply(response, expectedId = 11))
        val mac = WizMessageCodec.extractMac(response.result!!)
        assertNotNull(mac)
        val bulb = WizMessageCodec.parseBulbState("192.168.1.20", mac!!, response.result!!)
        assertEquals("AA11BB22CC33", bulb.mac)
        assertEquals(false, bulb.state)
        assertEquals(10, bulb.dimming)
        assertEquals(-70, bulb.rssi)
    }

    // ── JSON-null tolerance (ticket #4) ─────────────────────────────

    @Test
    fun `parseBulbState tolerates json null fields instead of throwing`() {
        // The LAN protocol is unauthenticated: any device can answer a discovery broadcast, and
        // quirky firmware sends JsonNull for fields it has no value for. Before ticket #4 the
        // int/boolean casts threw and the bulb was dropped from discovery entirely.
        val result = buildJsonObject {
            put("mac", JsonNull)
            put("state", JsonNull)
            put("dimming", JsonNull)
            put("sceneId", JsonNull)
            put("temp", JsonNull)
            put("r", JsonNull)
            put("g", JsonNull)
            put("b", JsonNull)
            put("rssi", JsonNull)
            put("speed", JsonNull)
            put("cctRange", JsonNull)
        }
        val systemConfig = buildJsonObject {
            put("moduleName", JsonNull)
            put("cctRange", JsonNull)
        }

        val bulb = WizMessageCodec.parseBulbState("192.168.1.30", "AABBCCDDEEFF", result, systemConfig)

        assertEquals(false, bulb.state)
        assertEquals(100, bulb.dimming)
        assertEquals(0, bulb.sceneId)
        assertEquals(0, bulb.rssi)
        assertNull(bulb.temp)
        assertNull(bulb.speed)
        assertNull(bulb.cctRange)
        assertNull(bulb.moduleName)
    }

    @Test
    fun `parseBulbState tolerates wrong-typed fields instead of throwing`() {
        val result = buildJsonObject {
            put("state", "not-a-boolean")
            put("dimming", buildJsonObject { put("nested", 1) })
            put("sceneId", buildJsonArray { add(JsonPrimitive(1)) })
            put("temp", "not-a-number")
            put("rssi", JsonNull)
        }

        val bulb = WizMessageCodec.parseBulbState("192.168.1.31", "AABBCCDDEEFF", result)

        assertEquals(false, bulb.state)
        assertEquals(100, bulb.dimming)
        assertEquals(0, bulb.sceneId)
        assertEquals(0, bulb.rssi)
        assertNull(bulb.temp)
    }

    @Test
    fun `extractMac returns null for a json null mac field`() {
        // JsonNull.content is the literal string "null" — without the guard this produced a
        // phantom bulb keyed "null".
        val result = buildJsonObject { put("mac", JsonNull) }
        assertNull(WizMessageCodec.extractMac(result))
    }
}
