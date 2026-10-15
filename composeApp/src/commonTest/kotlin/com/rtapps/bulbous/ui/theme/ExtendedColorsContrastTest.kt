package com.rtapps.bulbous.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The ink tokens are *text*, and they are translucent, so a contrast ratio computed on the token
 * alone is meaningless: what the eye sees is the token composited over whatever surface is behind
 * it. This measures that composite against the surfaces the app actually paints text on, in both
 * schemes — the bug it guards is a dark-mode ink at 38% of `onSurface` reading about 3:1 over a
 * near-black background while its source color suggests 15:1.
 *
 * Thresholds are WCAG 2.1 AA for normal text (4.5:1). Large or incidental text may sit at 3:1,
 * but nothing in the app is guaranteed large, so everything here holds the stricter bar.
 */
class ExtendedColorsContrastTest {

    private val minimumRatio = 4.5

    /** Two decimals, locale-independent: String.format is JVM-only and commonTest also compiles for Android. */
    private fun fmt(value: Double): String = ((value * 100).roundToInt() / 100.0).toString()

    private fun ratio(foreground: Color, background: Color): Double {
        val a = foreground.luminance().toDouble() + 0.05
        val b = background.luminance().toDouble() + 0.05
        return max(a, b) / min(a, b)
    }

    /** Every surface a screen paints under text: the page, the cards, and the raised containers. */
    private fun surfaces(scheme: ColorScheme) = listOf(
        "surface" to scheme.surface,
        "surfaceContainer" to scheme.surfaceContainer,
        "surfaceContainerHigh" to scheme.surfaceContainerHigh
    )

    private fun report(schemeName: String, scheme: ColorScheme) {
        val colors = extendedColors(scheme)
        val rows = buildList {
            for ((surfaceName, surface) in surfaces(scheme)) {
                for ((tokenName, token) in listOf("ink2" to colors.ink2, "ink3" to colors.ink3)) {
                    add("$schemeName/$tokenName over $surfaceName" to ratio(token.compositeOver(surface), surface))
                }
            }
        }
        val worst = rows.minBy { it.second }
        println("[contrast] $schemeName worst: ${worst.first} = ${"%.2f".format(worst.second)}:1")
        rows.forEach { println("[contrast]   ${it.first} = ${fmt(it.second)}:1") }
    }

    @Test
    fun `ink tokens are readable over every surface in both schemes`() {
        val failures = mutableListOf<String>()
        for ((name, scheme) in listOf("light" to lightColorScheme(), "dark" to darkColorScheme())) {
            report(name, scheme)
            val colors = extendedColors(scheme)
            for ((surfaceName, surface) in surfaces(scheme)) {
                for ((tokenName, token) in listOf("ink2" to colors.ink2, "ink3" to colors.ink3)) {
                    val measured = ratio(token.compositeOver(surface), surface)
                    if (measured < minimumRatio) {
                        failures += "$name $tokenName over $surfaceName = ${fmt(measured)}:1 (needs ${minimumRatio}:1)"
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), "unreadable ink tokens:\n" + failures.joinToString("\n"))
    }

    /**
     * The hierarchy must survive the fix: three steps the eye can tell apart, and the reading
     * order (`onSurface` strongest) unchanged. A fix that collapses ink3 onto ink2 would pass the
     * ratio test and lose the design.
     */
    @Test
    fun `the ink hierarchy keeps three distinguishable steps`() {
        for ((name, scheme) in listOf("light" to lightColorScheme(), "dark" to darkColorScheme())) {
            val colors = extendedColors(scheme)
            val surface = scheme.surface
            val strongest = ratio(scheme.onSurface.compositeOver(surface), surface)
            val middle = ratio(colors.ink2.compositeOver(surface), surface)
            val weakest = ratio(colors.ink3.compositeOver(surface), surface)
            assertTrue(strongest > middle, "$name: ink2 is not weaker than onSurface")
            assertTrue(middle > weakest, "$name: ink3 is not weaker than ink2")
            assertTrue(middle - weakest >= 0.8, "$name: ink2 and ink3 are only ${fmt(middle - weakest)}:1 apart")
        }
    }
}
