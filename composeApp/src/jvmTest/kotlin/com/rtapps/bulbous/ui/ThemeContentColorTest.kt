package com.rtapps.bulbous.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.rtapps.bulbous.ui.theme.BulbousTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A `Text` that names no `color` takes the ambient [LocalContentColor], and Compose defaults that
 * to Color.Black. The app's root is not a `Surface`, so nothing overrode it: the Control screen's
 * section titles shipped black on a near-black background. The theme now publishes the scheme's
 * own content colour, and this holds it there.
 */
@OptIn(ExperimentalTestApi::class)
class ThemeContentColorTest {

    @Test
    fun `uncoloured text takes the scheme's content colour, not black`() {
        val dark = contentColorOf(darkTheme = true)
        assertEquals(darkColorScheme().onBackground, dark)
        assertTrue(dark.luminance() > 0.5f, "uncoloured text must be light in dark mode, was $dark")

        assertEquals(lightColorScheme().onBackground, contentColorOf(darkTheme = false))
    }

    private fun contentColorOf(darkTheme: Boolean): Color {
        var seen: Color? = null
        runComposeUiTest {
            setContent {
                BulbousTheme(darkTheme = darkTheme) { seen = LocalContentColor.current }
            }
            waitForIdle()
        }
        return requireNotNull(seen) { "BulbousTheme never composed" }
    }
}
