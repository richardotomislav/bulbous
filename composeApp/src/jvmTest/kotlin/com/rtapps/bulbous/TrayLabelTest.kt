package com.rtapps.bulbous

import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.tray_bulb_status_off
import bulbous.composeapp.generated.resources.tray_bulb_status_on
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The desktop tray menu is the only consumer of these two labels, and it is the one surface where
 * the percent sign is not run through `String.format` — writing `%%` there renders as a literal
 * "30%%" (observed on the real tray menu). The dimming value therefore carries its own percent
 * sign, and these tests pin that the composed label shows exactly one of them.
 */
class TrayLabelTest {

    @Test
    fun `an on bulb label shows its dimming with a single percent sign`() = runTest {
        val label = getString(Res.string.tray_bulb_status_on, "ESP25_SHTW_01", "30%")
        assertTrue(label.contains("ESP25_SHTW_01"), "label must name the bulb: $label")
        assertTrue(label.contains("30"), "label must show the dimming: $label")
        assertEquals(1, label.count { it == '%' }, "exactly one percent sign, not '30%%': $label")
    }

    @Test
    fun `an off bulb label names the bulb`() = runTest {
        val label = getString(Res.string.tray_bulb_status_off, "ESP25_SHTW_01")
        assertTrue(label.contains("ESP25_SHTW_01"), "label must name the bulb: $label")
    }
}
