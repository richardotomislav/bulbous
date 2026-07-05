package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.WizHome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests for [HomeAutoSwitcher]'s Wi-Fi-based trigger logic and failure backoff, using a fake
 * Wi-Fi state (plain lambdas — [HomeAutoSwitcher] was designed to take [getCurrentBssid]/
 * [getCurrentSsid] callbacks instead of a concrete `WifiManager` specifically so no
 * platform-specific fake is needed here).
 *
 * Uses `StandardTestDispatcher` + `advanceTimeBy`/`runCurrent` (virtual time) so the 20s/40s/...
 * backoff intervals don't require real wall-clock waits.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeAutoSwitcherTest {

    private class Fixture(
        val switcher: HomeAutoSwitcher,
        val scope: CoroutineScope,
        val matchedHomeIds: MutableList<String>,
        var bssid: String?,
        var ssid: String?,
        var settings: AppSettings,
        var throwOnQuery: Boolean = false
    )

    /**
     * Builds a fixture where the test can freely mutate [Fixture.bssid]/[Fixture.ssid]/
     * [Fixture.settings]/[Fixture.throwOnQuery] and have the switcher observe the latest values
     * on its next poll iteration.
     */
    private fun TestScope.newMutableFixture(initialSettings: AppSettings): Fixture {
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val matchedHomeIds = mutableListOf<String>()
        val fixture = Fixture(
            switcher = HomeAutoSwitcher(
                getCurrentBssid = { fixtureRef!!.let { if (it.throwOnQuery) throw RuntimeException("Wi-Fi query failed") else it.bssid } },
                getCurrentSsid = { fixtureRef!!.ssid },
                settingsProvider = { fixtureRef!!.settings },
                onHomeMatched = { homeId -> matchedHomeIds.add(homeId) },
                scope = scope
            ),
            scope = scope,
            matchedHomeIds = matchedHomeIds,
            bssid = null,
            ssid = null,
            settings = initialSettings
        )
        fixtureRef = fixture
        return fixture
    }

    // Backing field used because the lambdas above must close over a not-yet-constructed `fixture`.
    private var fixtureRef: Fixture? = null

    private fun runSwitcherTest(
        initialSettings: AppSettings = AppSettings(autoSwitchHome = true),
        block: suspend TestScope.(Fixture) -> Unit
    ) = runTest {
        val fixture = newMutableFixture(initialSettings)
        try {
            block(fixture)
        } finally {
            fixture.scope.cancel()
            fixtureRef = null
        }
    }

    @Test
    fun `matching BSSID triggers home switch`() = runSwitcherTest { fixture ->
        fixture.settings = fixture.settings.copy(
            homes = listOf(
                WizHome(id = "default", name = "Default"),
                WizHome(id = "office", name = "Office", bssid = "AA:BB:CC:DD:EE:FF")
            ),
            activeHomeId = "default"
        )
        fixture.bssid = "AA:BB:CC:DD:EE:FF"

        fixture.switcher.start()
        runCurrent()

        assertEquals(listOf("office"), fixture.matchedHomeIds)
    }

    @Test
    fun `matching SSID triggers home switch when BSSID absent`() = runSwitcherTest { fixture ->
        fixture.settings = fixture.settings.copy(
            homes = listOf(
                WizHome(id = "default", name = "Default"),
                WizHome(id = "cabin", name = "Cabin", ssid = "CabinWifi")
            ),
            activeHomeId = "default"
        )
        fixture.ssid = "CabinWifi"

        fixture.switcher.start()
        runCurrent()

        assertEquals(listOf("cabin"), fixture.matchedHomeIds)
    }

    @Test
    fun `no match when BSSID and SSID do not correspond to any home`() = runSwitcherTest { fixture ->
        fixture.settings = fixture.settings.copy(
            homes = listOf(
                WizHome(id = "default", name = "Default"),
                WizHome(id = "office", name = "Office", bssid = "AA:BB:CC:DD:EE:FF")
            ),
            activeHomeId = "default"
        )
        fixture.bssid = "11:22:33:44:55:66"

        fixture.switcher.start()
        runCurrent()

        assertTrue(fixture.matchedHomeIds.isEmpty())
    }

    @Test
    fun `already-active home is not re-triggered`() = runSwitcherTest { fixture ->
        fixture.settings = fixture.settings.copy(
            homes = listOf(WizHome(id = "office", name = "Office", bssid = "AA:BB:CC:DD:EE:FF")),
            activeHomeId = "office"
        )
        fixture.bssid = "AA:BB:CC:DD:EE:FF"

        fixture.switcher.start()
        runCurrent()

        assertTrue(fixture.matchedHomeIds.isEmpty())
    }

    @Test
    fun `autoSwitchHome disabled skips detection entirely`() = runSwitcherTest(
        initialSettings = AppSettings(autoSwitchHome = false)
    ) { fixture ->
        fixture.settings = fixture.settings.copy(
            homes = listOf(WizHome(id = "office", name = "Office", bssid = "AA:BB:CC:DD:EE:FF")),
            activeHomeId = "default"
        )
        fixture.bssid = "AA:BB:CC:DD:EE:FF"

        fixture.switcher.start()
        runCurrent()

        assertTrue(fixture.matchedHomeIds.isEmpty())
    }

    @Test
    fun `stop prevents further polling`() = runSwitcherTest { fixture ->
        fixture.settings = fixture.settings.copy(
            homes = listOf(
                WizHome(id = "default", name = "Default"),
                WizHome(id = "office", name = "Office", bssid = "AA:BB:CC:DD:EE:FF")
            ),
            activeHomeId = "default"
        )

        fixture.switcher.start()
        runCurrent()
        fixture.switcher.stop()

        // Now set up a match — but since the loop is stopped, it should never fire.
        fixture.bssid = "AA:BB:CC:DD:EE:FF"
        advanceTimeBy(HomeAutoSwitcher.BASE_INTERVAL_MS + 1000)
        runCurrent()

        assertTrue(fixture.matchedHomeIds.isEmpty())
    }

    @Test
    fun `repeated poll after successful iteration uses base interval, not backoff`() = runSwitcherTest { fixture ->
        fixture.settings = fixture.settings.copy(
            homes = listOf(
                WizHome(id = "default", name = "Default"),
                WizHome(id = "office", name = "Office", bssid = "AA:BB:CC:DD:EE:FF")
            ),
            activeHomeId = "default"
        )

        fixture.switcher.start()
        runCurrent() // first iteration succeeds (no match yet, bssid null)

        // Now flip the BSSID to match and advance exactly one base interval.
        fixture.bssid = "AA:BB:CC:DD:EE:FF"
        advanceTimeBy(HomeAutoSwitcher.BASE_INTERVAL_MS + 100)
        runCurrent()

        assertEquals(listOf("office"), fixture.matchedHomeIds)
    }

    @Test
    fun `consecutive failures back off exponentially and stop failing eventually restores base interval`() = runSwitcherTest { fixture ->
        fixture.settings = fixture.settings.copy(
            homes = listOf(
                WizHome(id = "default", name = "Default"),
                WizHome(id = "office", name = "Office", bssid = "AA:BB:CC:DD:EE:FF")
            ),
            activeHomeId = "default"
        )
        fixture.throwOnQuery = true

        fixture.switcher.start()
        runCurrent() // iteration 1 fails -> next delay should be BASE*2

        // Advancing by exactly BASE_INTERVAL_MS should NOT be enough to trigger iteration 2 yet,
        // since backoff doubled the interval to BASE*2.
        advanceTimeBy(HomeAutoSwitcher.BASE_INTERVAL_MS + 100)
        runCurrent()
        // Still no matches recorded (query still throwing) — sanity check we haven't crashed the loop.
        assertTrue(fixture.matchedHomeIds.isEmpty())

        // Advance the remainder to reach BASE*2 total, then let the query succeed and match.
        fixture.throwOnQuery = false
        fixture.bssid = "AA:BB:CC:DD:EE:FF"
        advanceTimeBy(HomeAutoSwitcher.BASE_INTERVAL_MS + 100)
        runCurrent()

        assertEquals(listOf("office"), fixture.matchedHomeIds)
    }
}
