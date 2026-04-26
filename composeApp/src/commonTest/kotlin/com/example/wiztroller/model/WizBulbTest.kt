package com.example.wiztroller.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Unit tests for WizBulb data class and its computed properties.
 */
class WizBulbTest {

    @Test
    fun displayNameReturnsAliasWhenSet() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            alias = "Living Room Light"
        )
        assertEquals("Living Room Light", bulb.displayName)
    }

    @Test
    fun displayNameReturnsMacWhenAliasIsBlank() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            alias = ""
        )
        assertEquals("A8BB50A4F94D", bulb.displayName)
    }

    @Test
    fun modeDescriptionReturnsOffWhenStateIsFalse() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            state = false
        )
        assertEquals("Off", bulb.modeDescription)
    }

    @Test
    fun modeDescriptionReturnsOnWhenStateIsTrueWithNoSceneOrColor() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            state = true,
            sceneId = 0,
            r = null, g = null, b = null, temp = null
        )
        assertEquals("On", bulb.modeDescription)
    }

    @Test
    fun modeDescriptionReturnsSceneNameForKnownScene() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            state = true,
            sceneId = 10
        )
        assertEquals("Night Light", bulb.modeDescription)
    }

    @Test
    fun modeDescriptionReturnsRGBForRGBColor() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            state = true,
            r = 255, g = 128, b = 0
        )
        assertEquals("RGB (255, 128, 0)", bulb.modeDescription)
    }

    @Test
    fun modeDescriptionReturnsTemperatureForTemp() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            state = true,
            temp = 4000
        )
        assertEquals("4000K", bulb.modeDescription)
    }

    @Test
    fun signalStrengthReturnsExcellentForRssiGreaterOrEqualToMinus50() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            rssi = -50
        )
        assertEquals(SignalStrength.EXCELLENT, bulb.signalStrength)
    }

    @Test
    fun signalStrengthReturnsGoodForRssiBetweenMinus60AndMinus50() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            rssi = -55
        )
        assertEquals(SignalStrength.GOOD, bulb.signalStrength)
    }

    @Test
    fun signalStrengthReturnsFairForRssiBetweenMinus70AndMinus60() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            rssi = -65
        )
        assertEquals(SignalStrength.FAIR, bulb.signalStrength)
    }

    @Test
    fun signalStrengthReturnsWeakForRssiLessThanMinus70() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            rssi = -75
        )
        assertEquals(SignalStrength.WEAK, bulb.signalStrength)
    }

    @Test
    fun supportsRgbReturnsTrueWhenRgbAreSet() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            r = 255, g = 128, b = 0
        )
        assertTrue(bulb.supportsRgb)
    }

    @Test
    fun supportsRgbReturnsFalseWhenAnyOfRgbIsNull() {
        val bulb1 = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            r = 255, g = 128, b = null
        )
        val bulb2 = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            r = null, g = null, b = null
        )
        assertFalse(bulb1.supportsRgb)
        assertFalse(bulb2.supportsRgb)
    }

    @Test
    fun supportsTempReturnsTrueWhenTempIsSet() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            temp = 4000
        )
        assertTrue(bulb.supportsTemp)
    }

    @Test
    fun supportsTempReturnsFalseWhenTempIsNull() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D",
            temp = null
        )
        assertFalse(bulb.supportsTemp)
    }

    @Test
    fun minTempReturnsDefault2700() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D"
        )
        assertEquals(2700, bulb.minTemp)
    }

    @Test
    fun maxTempReturnsDefault6500() {
        val bulb = WizBulb(
            ip = "192.168.1.100",
            mac = "A8BB50A4F94D"
        )
        assertEquals(6500, bulb.maxTemp)
    }
}
