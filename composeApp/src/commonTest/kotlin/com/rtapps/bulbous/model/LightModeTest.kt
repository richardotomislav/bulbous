package com.rtapps.bulbous.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pure tests for what the Control screen shows and captures: the live-state match behind the
 * highlighted Modo de luz chip, and the aggregate a multi-selection collapses to before its
 * parameters are captured as a Scene.
 */
class LightModeTest {

    private fun bulb(
        mac: String = "AABBCCDDEEFF",
        state: Boolean = true,
        dimming: Int = 100,
        temp: Int? = null,
        r: Int? = null,
        g: Int? = null,
        b: Int? = null,
        sceneId: Int = 0,
        hasRgb: Boolean = true,
        hasTemp: Boolean = true
    ) = WizBulb(
        ip = "192.168.1.10",
        mac = mac,
        state = state,
        dimming = dimming,
        temp = temp,
        r = r,
        g = g,
        b = b,
        sceneId = sceneId,
        hasRgb = hasRgb,
        hasTemp = hasTemp
    )

    @Test
    fun `temperature mode matches within one slider step`() {
        assertTrue(LightMode.FOCUS.matches(bulb(temp = 4050)))
        assertFalse(LightMode.FOCUS.matches(bulb(temp = 5000)))
    }

    @Test
    fun `scene mode matches on scene id regardless of temperature`() {
        assertTrue(LightMode.NIGHT.matches(bulb(temp = 4000, sceneId = WizScene.NIGHT_LIGHT_ID)))
        assertFalse(LightMode.NIGHT.matches(bulb(temp = 4000)))
    }

    @Test
    fun `a selection aggregates to one entity whose parameters reproduce the scope`() {
        val selection = listOf(
            // The first member carries no color (temperature-only white), so the aggregate has to
            // take the RGB channels from the first member that actually has them.
            bulb(mac = "AAAAAAAAAAAA", state = false, dimming = 20, temp = 3000, hasRgb = false),
            bulb(mac = "BBBBBBBBBBBB", state = true, dimming = 80, temp = 4000, r = 255, g = 0, b = 0)
        )

        val aggregate = selection.aggregateBulb()

        assertTrue(aggregate.state, "on if any member is on")
        assertEquals(50, aggregate.dimming)
        assertEquals(3500, aggregate.temp)
        assertEquals(255, aggregate.r)
        assertEquals(SceneParams(state = true, dimming = 50, temp = 3500, r = 255, g = 0, b = 0), aggregate.toSceneParams())
    }

    @Test
    fun `a single target aggregates to itself so one screen serves every scope`() {
        val only = bulb(mac = "AAAAAAAAAAAA", dimming = 42)

        assertEquals(only, listOf(only).aggregateBulb())
    }

    @Test
    fun `a scope whose members disagree on the Rhythm preset reports none, so the chip stays absent`() {
        val preset = 5
        val reportsIt = bulb(mac = "AAAAAAAAAAAA").copy(schdPsetId = preset)
        val reportsAnother = bulb(mac = "BBBBBBBBBBBB").copy(schdPsetId = 7)
        val reportsNone = bulb(mac = "CCCCCCCCCCCC")

        // A bulb with no preset reports none, the same as a scope that cannot agree on one: the
        // Control screen only ever asks whether the aggregate carries a preset.
        assertEquals(null, listOf(reportsNone).aggregateBulb().schdPsetId)
        assertEquals(preset, listOf(reportsIt).aggregateBulb().schdPsetId)
        assertEquals(preset, listOf(reportsIt, reportsIt).aggregateBulb().schdPsetId)
        assertEquals(null, listOf(reportsIt, reportsAnother).aggregateBulb().schdPsetId)
        assertEquals(null, listOf(reportsIt, reportsNone).aggregateBulb().schdPsetId)
    }

    @Test
    fun `a selection's temperature window is what all its members can reach, not their union`() {
        val selection = listOf(
            bulb(mac = "AAAAAAAAAAAA", temp = 3000).copy(cctRange = listOf(2700, 2700, 6500, 6500)),
            bulb(mac = "BBBBBBBBBBBB", temp = 4000).copy(cctRange = listOf(2200, 2700, 6500, 6500))
        )

        assertEquals(2700..6500, selection.aggregateBulb().capability.tempRange)
    }

    @Test
    fun `a home whose bulbs all report the same window keeps that whole window`() {
        val selection = listOf(
            bulb(mac = "AAAAAAAAAAAA", temp = 3000).copy(cctRange = listOf(2700, 2700, 6500, 6500)),
            bulb(mac = "BBBBBBBBBBBB", temp = 4000).copy(cctRange = listOf(2700, 2700, 6500, 6500))
        )

        assertEquals(2700..6500, selection.aggregateBulb().capability.tempRange)
    }

    @Test
    fun `a selection whose members share no Kelvin falls back to the union`() {
        val selection = listOf(
            bulb(mac = "AAAAAAAAAAAA", temp = 2700).copy(cctRange = listOf(2200, 2400, 2700, 2700)),
            bulb(mac = "BBBBBBBBBBBB", temp = 4000).copy(cctRange = listOf(4000, 5000, 6500, 6500))
        )

        assertEquals(2200..6500, selection.aggregateBulb().capability.tempRange)
    }

    @Test
    fun `a selection whose members report no window keeps the protocol's full one`() {
        val selection = listOf(bulb(mac = "AAAAAAAAAAAA", temp = 3000), bulb(mac = "BBBBBBBBBBBB", temp = 4000))

        assertEquals(WizConstants.MIN_TEMP..WizConstants.MAX_TEMP, selection.aggregateBulb().capability.tempRange)
    }
}
