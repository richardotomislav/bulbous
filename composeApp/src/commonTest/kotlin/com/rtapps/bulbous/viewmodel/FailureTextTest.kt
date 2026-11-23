package com.rtapps.bulbous.viewmodel

import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.error_reason_command
import bulbous.composeapp.generated.resources.error_reason_discovery
import bulbous.composeapp.generated.resources.error_reason_network
import bulbous.composeapp.generated.resources.error_reason_refused
import bulbous.composeapp.generated.resources.error_reason_storage
import bulbous.composeapp.generated.resources.error_reason_unexpected
import com.rtapps.bulbous.model.WizError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The banner's `%1$s` is the reason a failure's kind names, never its own message (#35).
 *
 * [reasonResourceOf] is exhaustive over [WizError] by construction: the sealed `when` behind it
 * stops compiling when a kind is added without a reason, so these assertions only pin which
 * reason each kind got.
 */
class FailureTextTest {

    @Test
    fun `every error kind maps to the localized reason it names`() {
        assertEquals(
            Res.string.error_reason_network,
            reasonResourceOf(WizError.NetworkError("Failed to send command")),
        )
        assertEquals(
            Res.string.error_reason_network,
            reasonResourceOf(WizError.NoAnswerError("Command timed out to 192.168.1.10")),
        )
        assertEquals(
            Res.string.error_reason_refused,
            reasonResourceOf(WizError.ProtocolError("Invalid response from bulb")),
        )
        assertEquals(
            Res.string.error_reason_refused,
            reasonResourceOf(WizError.LocalControlRestrictedError()),
        )
        assertEquals(
            Res.string.error_reason_command,
            reasonResourceOf(WizError.BulbError("Toggle failed")),
        )
        assertEquals(
            Res.string.error_reason_discovery,
            reasonResourceOf(WizError.DiscoveryError("Bulb with MAC AA not found via broadcast discovery")),
        )
        assertEquals(
            Res.string.error_reason_storage,
            reasonResourceOf(WizError.StorageError("could not read the stored state")),
        )
        assertEquals(
            Res.string.error_reason_unexpected,
            reasonResourceOf(WizError.UnknownError("Failed to refresh bulb state")),
        )
    }

    @Test
    fun `a failure that is not a WizError maps to the unexpected reason`() {
        assertEquals(Res.string.error_reason_unexpected, reasonResourceOf(IllegalStateException("boom")))
        assertEquals(Res.string.error_reason_unexpected, reasonResourceOf(null))
    }

    @Test
    fun `a refused write carries no message of its own`() {
        // `ui/shell/ErrorSurface` picks the localized sentence for this type, so nothing of its own
        // can reach the banner.
        assertNull(WizError.LocalControlRestrictedError().message)
    }
}
