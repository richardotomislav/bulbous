package com.example.wiztroller.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Unit tests for WizRequest, WizResponse, WizErrorCode, and WizScene.
 */
class WizMessagesTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun wizRequestSerializesCorrectlyWithMethodOnly() {
        val request = WizRequest(method = "getPilot")
        val jsonStr = json.encodeToString(WizRequest.serializer(), request)
        assertTrue(jsonStr.contains("\"method\":\"getPilot\""))
    }

    @Test
    fun wizRequestSerializesCorrectlyWithParams() {
        val params = buildJsonObject {
            put("state", true)
            put("dimming", 50)
        }
        val request = WizRequest(method = "setPilot", params = params)
        val jsonStr = json.encodeToString(WizRequest.serializer(), request)
        assertTrue(jsonStr.contains("\"method\":\"setPilot\""))
        assertTrue(jsonStr.contains("\"state\":true"))
        assertTrue(jsonStr.contains("\"dimming\":50"))
    }

    @Test
    fun wizResponseDeserializesCorrectlyWithResult() {
        val jsonStr = """{
            "method": "getPilot",
            "env": "pro",
            "result": {"mac": "A8BB50A4F94D", "state": true, "dimming": 100}
        }"""
        val response = json.decodeFromString(WizResponse.serializer(), jsonStr)
        assertEquals("getPilot", response.method)
        assertEquals("pro", response.env)
        assertNotNull(response.result)
        assertNull(response.error)
        assertFalse(response.isError)
    }

    @Test
    fun wizResponseDeserializesCorrectlyWithError() {
        val jsonStr = """{
            "method": "setPilot",
            "env": "pro",
            "error": {"code": -32601, "message": "Method not found"}
        }"""
        val response = json.decodeFromString(WizResponse.serializer(), jsonStr)
        assertEquals("setPilot", response.method)
        assertNull(response.result)
        assertNotNull(response.error)
        assertTrue(response.isError)
    }

    @Test
    fun wizErrorCodeFromCodeReturnsCorrectEnumValues() {
        assertEquals(WizErrorCode.PARSE_ERROR, WizErrorCode.fromCode(-32700))
        assertEquals(WizErrorCode.INVALID_REQUEST, WizErrorCode.fromCode(-32600))
        assertEquals(WizErrorCode.METHOD_NOT_FOUND, WizErrorCode.fromCode(-32601))
        assertEquals(WizErrorCode.INVALID_PARAMS, WizErrorCode.fromCode(-32602))
        assertEquals(WizErrorCode.INTERNAL_ERROR, WizErrorCode.fromCode(-32603))
    }

    @Test
    fun wizErrorCodeFromCodeReturnsNullForUnknownCode() {
        assertNull(WizErrorCode.fromCode(0))
        assertNull(WizErrorCode.fromCode(999))
    }

    @Test
    fun wizErrorCodeHasCorrectCodeAndMessage() {
        assertEquals(-32700, WizErrorCode.PARSE_ERROR.code)
        assertEquals("Parse error - Invalid JSON", WizErrorCode.PARSE_ERROR.message)
        assertEquals(-32600, WizErrorCode.INVALID_REQUEST.code)
        assertEquals("Invalid request", WizErrorCode.INVALID_REQUEST.message)
    }

    @Test
    fun getErrorReturnsCorrectErrorFromResponse() {
        val errorJson = buildJsonObject {
            put("code", -32601)
            put("message", "Method not found")
        }
        val response = WizResponse(
            method = "test",
            result = null,
            error = errorJson
        )
        val error = response.getError()
        assertNotNull(error)
        assertEquals(WizErrorCode.METHOD_NOT_FOUND, error)
    }

    @Test
    fun getErrorReturnsNullWhenNoErrorInResponse() {
        val response = WizResponse(
            method = "test",
            result = buildJsonObject { put("success", true) },
            error = null
        )
        val error = response.getError()
        assertNull(error)
    }

    @Test
    fun isErrorReturnsTrueWhenErrorIsPresent() {
        val response = WizResponse(
            method = "test",
            result = null,
            error = buildJsonObject { put("code", -1) }
        )
        assertTrue(response.isError)
    }

    @Test
    fun isErrorReturnsFalseWhenErrorIsNull() {
        val response = WizResponse(
            method = "test",
            result = buildJsonObject { put("success", true) },
            error = null
        )
        assertFalse(response.isError)
    }

    @Test
    fun wizSceneFromIdReturnsNightLightForId10() {
        val scene = WizScene.fromId(10)
        assertNotNull(scene)
        assertEquals(WizScene.NIGHT_LIGHT, scene)
    }

    @Test
    fun wizSceneFromIdReturnsNullForUnknownId() {
        val scene = WizScene.fromId(999)
        assertNull(scene)
    }

    @Test
    fun wizSceneSelectableContainsAllScenes() {
        val selectable = WizScene.selectable
        assertTrue(selectable.contains(WizScene.NIGHT_LIGHT))
    }

    @Test
    fun wizSceneNightLightIdIs10() {
        assertEquals(10, WizScene.NIGHT_LIGHT_ID)
    }

    @Test
    fun wizSceneIsNightLightReturnsTrueForId10() {
        assertTrue(WizScene.isNightLight(10))
    }

    @Test
    fun wizSceneIsNightLightReturnsFalseForOtherIds() {
        assertFalse(WizScene.isNightLight(1))
        assertFalse(WizScene.isNightLight(0))
    }
}
