package com.rtapps.bulbous

import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.details_capability_join
import bulbous.composeapp.generated.resources.details_capability_white
import bulbous.composeapp.generated.resources.details_kelvin_range
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The Capability row of the Bulb details sheet (#32) is the one value in the sheet that is a
 * sentence: the tunable-white wording joined to the Kelvin window. On the device its range was cut
 * ("Blanco regulable · 2700-650…", 1080px wide, default font scale) because the row clamped every
 * value to one line; the row now wraps. Whether a wrap happens is a layout fact only the device
 * can show, but what it wraps is this string — these pin the two inputs the ticket names, the
 * widest realistic window and a window holding a single value, so neither loses a bound on the
 * way into the row.
 */
class CapabilityValueTest {

    /** The value the row composes for a bulb reporting tunable white over [range]. */
    private suspend fun capabilityValue(range: IntRange): String =
        getString(
            Res.string.details_capability_join,
            getString(Res.string.details_capability_white),
            getString(Res.string.details_kelvin_range, range.first, range.last)
        )

    @Test
    fun `the widest window reaches the row with both four-digit bounds`() = runTest {
        val value = capabilityValue(2700..6500)
        assertTrue(value.contains("2700-6500"), "both bounds, not just the lower one: $value")
    }

    @Test
    fun `a window holding one value still reaches the row`() = runTest {
        val value = capabilityValue(2700..2700)
        assertTrue(value.contains("2700"), "the window's value must reach the row: $value")
    }
}
