package com.rtapps.bulbous.viewmodel

import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.error_reason_command
import bulbous.composeapp.generated.resources.error_reason_network
import bulbous.composeapp.generated.resources.error_toggle_failed
import com.rtapps.bulbous.model.WizError
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * The banner text every failure path builds (#35). The frame and the reason are both resources, so
 * the English sentence a failure carries stays in the log — asserted against the real resources,
 * like the tray label test.
 */
class FailureTextBannerTest {

    private val raw = "Command timed out to 192.168.1.5 after 3 attempts"

    @Test
    fun `a failed bulb action shows the localized frame and reason, never the raw message`() = runTest {
        val message = framedFailureText(Res.string.error_toggle_failed, WizError.NetworkError(raw))

        assertEquals(getString(Res.string.error_toggle_failed, getString(Res.string.error_reason_network)), message)
        assertFalse(message.contains("Command timed out"), "the raw diagnostic reached the banner: $message")
        assertFalse(message.contains("192.168.1.5"), "the raw diagnostic reached the banner: $message")
    }

    @Test
    fun `a failed all-bulbs action shows the localized frame and reason, never the aggregate sentence`() = runTest {
        // What GlobalActionExecutor hands back: its English aggregate wrapping the real failure.
        val aggregate = WizError.BulbError("All bulbs failed to toggle: $raw", WizError.NetworkError(raw))

        val message = framedFailureText(Res.string.error_toggle_failed, aggregate)

        assertEquals(getString(Res.string.error_toggle_failed, getString(Res.string.error_reason_command)), message)
        assertFalse(message.contains("All bulbs failed"), "the aggregate diagnostic reached the banner: $message")
        assertFalse(message.contains(raw), "the raw diagnostic reached the banner: $message")
    }
}
