package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Bulb details (#28) at the repository seam: the projection built from the config payloads the
 * protocol layer exposes, degradation to unknown when a field is missing, and the last-seen
 * bookkeeping around a bulb dropping offline.
 *
 * Same fixture discipline as [BulbRepositoryTest] (StandardTestDispatcher sharing the test
 * scheduler, scope cancelled in `finally` so the repository's infinite home-detection loop can
 * never be drained by `runTest`'s implicit `advanceUntilIdle()`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BulbDetailsTest {

    private val mac = "a8bb50a4f94d"
    private val ip = "192.168.1.50"

    private class Fixture(
        val repository: BulbRepository,
        val protocol: FakeBulbousProtocol,
        val persistence: FakeBulbPersistence,
        val scope: CoroutineScope
    )

    private fun TestScope.newFixture(
        protocol: FakeBulbousProtocol = FakeBulbousProtocol(),
        persistence: FakeBulbPersistence = FakeBulbPersistence()
    ): Fixture {
        val repositoryScope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val repository = BulbRepository(
            protocolCore = protocol,
            bulbControl = protocol,
            discovery = protocol,
            persistence = persistence,
            repositoryScope = repositoryScope,
            // The test bulbs live on 192.168.1.x; pinning the phone's own network keeps the
            // reachability gate from reading the machine's real interfaces.
            localAddresses = { listOf("192.168.1.5") }
        )
        runCurrent()
        return Fixture(repository, protocol, persistence, repositoryScope)
    }

    private fun runRepositoryTest(
        protocol: FakeBulbousProtocol = FakeBulbousProtocol(),
        persistence: FakeBulbPersistence = FakeBulbPersistence(),
        block: suspend TestScope.(Fixture) -> Unit
    ) = runTest {
        val fixture = newFixture(protocol, persistence)
        try {
            block(fixture)
        } finally {
            fixture.scope.cancel()
        }
    }

    /** A representative system/dev/user config set, as the bulbs actually report it. */
    private fun scriptConfigPayloads(protocol: FakeBulbousProtocol) {
        protocol.systemConfigResult = buildJsonObject {
            put("mac", mac)
            put("moduleName", "ESP25_SHRGB1W_21")
            put("fwVersion", "1.27.14")
            putJsonArray("cctRange") { add(JsonPrimitive(2200)); add(JsonPrimitive(6500)) }
        }
        protocol.devInfoResult = buildJsonObject {
            put("mac", mac)
            putJsonObject("info") {
                put("fwVersion", "1.27.14")
                put("moduleName", "ESP25_SHRGB1W_21")
            }
        }
        protocol.userConfigResult = buildJsonObject {
            put("mac", mac)
            putJsonArray("whiteRange") { add(kotlinx.serialization.json.JsonPrimitive(2200)); add(kotlinx.serialization.json.JsonPrimitive(2700)) }
            putJsonArray("extRange") { add(kotlinx.serialization.json.JsonPrimitive(2200)); add(kotlinx.serialization.json.JsonPrimitive(6500)) }
        }
    }

    private fun onlineBulb(cctRange: List<Int>? = listOf(2200, 6500), moduleName: String? = null) = WizBulb(
        ip = ip,
        mac = mac,
        rssi = -60,
        moduleName = moduleName,
        cctRange = cctRange,
        hasRgb = true,
        hasTemp = true,
        isOnline = true
    )

    @Test
    fun `projection is built from a representative config payload`() = runRepositoryTest { fixture ->
        scriptConfigPayloads(fixture.protocol)
        fixture.persistence.seedBulbs(listOf(onlineBulb()))
        fixture.repository.loadPersistedBulbs()
        runCurrent()

        val details = fixture.repository.bulbDetails(mac).getOrThrow()

        assertEquals(mac, details.mac)
        assertEquals(ip, details.ip)
        assertEquals("1.27.14", details.firmware)
        assertEquals("ESP25_SHRGB1W_21", details.module)
        assertEquals(-60, details.rssi)
        assertTrue(details.supportsColor)
        assertTrue(details.supportsTemperature)
        assertEquals(2200..6500, details.temperatureRange)
        assertNotNull(details.lastSeenAtMillis, "an online bulb is seen now")
        assertEquals(
            listOf("getDevInfo", "getSystemConfig", "getUserConfig"),
            fixture.protocol.configQueries
        )
    }

    @Test
    fun `missing field degrades to unknown instead of failing`() = runRepositoryTest { fixture ->
        val empty: JsonObject = buildJsonObject { }
        fixture.protocol.devInfoResult = empty
        fixture.protocol.systemConfigResult = empty
        fixture.protocol.userConfigResult = empty
        // A bulb that reports nothing about itself: no module, no reported range, rssi 0.
        fixture.persistence.seedBulbs(listOf(WizBulb(ip = ip, mac = mac, rssi = 0, isOnline = true)))
        fixture.repository.loadPersistedBulbs()
        runCurrent()

        val details = fixture.repository.bulbDetails(mac).getOrThrow()

        assertEquals(mac, details.mac)
        assertEquals(ip, details.ip)
        assertNull(details.firmware)
        assertNull(details.module)
        assertNull(details.rssi)
        assertNull(details.temperatureRange)
        // Capability stays optimistic for a bulb that reported nothing (spec: a missing field
        // never cripples a bulb), so the flags are on while the reported range is unknown.
        assertTrue(details.supportsColor)
        assertTrue(details.supportsTemperature)
    }

    @Test
    fun `failing config query leaves only that field unknown`() = runRepositoryTest { fixture ->
        scriptConfigPayloads(fixture.protocol)
        // The bulb answers getSystemConfig but refuses getDevInfo (older firmware).
        fixture.protocol.devInfoResult = null
        fixture.persistence.seedBulbs(listOf(onlineBulb()))
        fixture.repository.loadPersistedBulbs()
        runCurrent()

        val details = fixture.repository.bulbDetails(mac).getOrThrow()

        assertEquals("1.27.14", details.firmware)
        assertEquals("ESP25_SHRGB1W_21", details.module)
    }

    @Test
    fun `offline bulb reports last seen and skips the config round-trips`() = runRepositoryTest { fixture ->
        scriptConfigPayloads(fixture.protocol)
        val seenAt = 1_700_000_000_000L
        fixture.persistence.seedSettings(AppSettings(bulbLastSeen = mapOf(mac to seenAt)))
        fixture.persistence.seedBulbs(listOf(onlineBulb().copy(isOnline = false)))
        fixture.repository.loadPersistedBulbs()
        runCurrent()

        val details = fixture.repository.bulbDetails(mac).getOrThrow()

        assertEquals(seenAt, details.lastSeenAtMillis)
        assertEquals(ip, details.ip)
        assertEquals(mac, details.mac)
        assertTrue(fixture.protocol.configQueries.isEmpty(), "an offline bulb is not queried")
    }

    @Test
    fun `dropping offline remembers the last seen instant and persists it once`() = runRepositoryTest { fixture ->
        fixture.persistence.seedBulbs(listOf(WizBulb(ip = ip, mac = mac, isOnline = false)))
        fixture.repository.loadPersistedBulbs()
        runCurrent()
        assertEquals(0, fixture.persistence.saveSettingsCallCount, "nothing to persist before a bulb is seen")

        // The bulb answers a refresh: it is online and gets stamped.
        fixture.protocol.refreshableByMac[mac] = onlineBulb()
        fixture.repository.refreshBulb(mac)
        runCurrent()
        val seenAt = fixture.repository.bulbDetails(mac).getOrThrow().lastSeenAtMillis
        assertNotNull(seenAt)

        // The next refresh fails with nothing answering: the bulb drops off, and that is the
        // moment the map is persisted. (A failure the app itself caused — a blocked send, a
        // different network — deliberately leaves the bulb's state alone: see BulbReachability.)
        fixture.protocol.refreshableByMac.remove(mac)
        fixture.protocol.refreshFailure = WizError.NoAnswerError("Command timed out to $ip")
        fixture.repository.refreshBulb(mac)
        runCurrent()

        assertEquals(1, fixture.persistence.saveSettingsCallCount)
        assertEquals(seenAt, fixture.repository.bulbDetails(mac).getOrThrow().lastSeenAtMillis)
        assertEquals(mapOf(mac to seenAt), fixture.repository.settings.value.bulbLastSeen)
    }

    @Test
    fun `reboot asks the protocol to reboot the bulb and reports it back`() = runRepositoryTest { fixture ->
        fixture.persistence.seedBulbs(listOf(onlineBulb().copy(isOnline = false)))
        fixture.repository.loadPersistedBulbs()
        runCurrent()
        // The bulb answers again while the reboot is being polled.
        fixture.protocol.refreshableByMac[mac] = onlineBulb()

        val result = fixture.repository.rebootBulbAndAwait(mac, timeoutMillis = 60_000L)

        assertTrue(result.getOrThrow(), "the bulb answered after the reboot")
        assertEquals(listOf(ip), fixture.protocol.rebootCalls)
    }
}
