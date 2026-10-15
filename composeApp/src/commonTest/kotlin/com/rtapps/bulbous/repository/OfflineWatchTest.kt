package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.WizBulb
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The offline notice's rule (#26), driven on virtual time: a Bulb that was reachable and then stays
 * unreachable for ten minutes emits once — never twice for the same outage, never for a Bulb nobody
 * has seen online, and never for a Room or a hidden Bulb.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OfflineWatchTest {

    @Test
    fun `a bulb that was online and stays down emits once after the threshold`() = runTest {
        val bulbs = MutableStateFlow(listOf(bulb(online = true)))
        val notices = collectNotices(bulbs)

        bulbs.value = listOf(bulb(online = false))
        advanceTimeBy(OFFLINE_NOTICE_DELAY_MILLIS - 1)
        runCurrent()
        assertEquals(emptyList(), notices)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(BULB), notices.map { it.mac })

        // Still down, still one notice: this outage was already reported.
        bulbs.value = listOf(bulb(online = false, dimming = 50))
        advanceTimeBy(OFFLINE_NOTICE_DELAY_MILLIS * 3)
        runCurrent()
        assertEquals(listOf(BULB), notices.map { it.mac })
    }

    @Test
    fun `a bulb that comes back and drops again is a new outage`() = runTest {
        val bulbs = MutableStateFlow(listOf(bulb(online = true)))
        val notices = collectNotices(bulbs)

        bulbs.value = listOf(bulb(online = false))
        advanceTimeBy(OFFLINE_NOTICE_DELAY_MILLIS)
        runCurrent()
        assertEquals(1, notices.size)

        bulbs.value = listOf(bulb(online = true))
        runCurrent()
        bulbs.value = listOf(bulb(online = false))
        advanceTimeBy(OFFLINE_NOTICE_DELAY_MILLIS)
        runCurrent()
        assertEquals(2, notices.size)
    }

    @Test
    fun `a bulb nobody has seen online never emits`() = runTest {
        val bulbs = MutableStateFlow(listOf(bulb(online = false)))
        val notices = collectNotices(bulbs)

        advanceTimeBy(OFFLINE_NOTICE_DELAY_MILLIS * 10)
        runCurrent()

        assertEquals(emptyList(), notices)
    }

    @Test
    fun `a bulb that answered inside the threshold never emits`() = runTest {
        val bulbs = MutableStateFlow(listOf(bulb(online = true)))
        val notices = collectNotices(bulbs)

        bulbs.value = listOf(bulb(online = false))
        advanceTimeBy(OFFLINE_NOTICE_DELAY_MILLIS / 2)
        bulbs.value = listOf(bulb(online = true))
        advanceTimeBy(OFFLINE_NOTICE_DELAY_MILLIS * 2)
        runCurrent()

        assertEquals(emptyList(), notices)
    }

    @Test
    fun `a hidden bulb is not reported`() = runTest {
        val bulbs = MutableStateFlow(listOf(bulb(online = true, hidden = true)))
        val notices = collectNotices(bulbs)

        bulbs.value = listOf(bulb(online = false, hidden = true))
        advanceTimeBy(OFFLINE_NOTICE_DELAY_MILLIS * 2)
        runCurrent()

        assertEquals(emptyList(), notices)
    }

    @Test
    fun `a Room going quiet is not a hardware outage`() = runTest {
        val room = Room(id = ROOM, name = "Salon", bulbMacs = listOf(BULB))
        fun entities(member: WizBulb) = listOf(member, buildVirtualRoomBulb(room, listOf(member)))

        val bulbs = MutableStateFlow(entities(bulb(online = true)))
        val notices = collectNotices(bulbs)

        // Only the member that went dark is reported — the Room's aggregate bulb is skipped.
        bulbs.value = entities(bulb(online = false))
        advanceTimeBy(OFFLINE_NOTICE_DELAY_MILLIS)
        runCurrent()

        assertEquals(listOf(BULB), notices.map { it.mac })
    }

    /** Starts the watch on this test's scheduler and hands back the list its notices land in. */
    private fun TestScope.collectNotices(bulbs: MutableStateFlow<List<WizBulb>>): MutableList<WizBulb> {
        val notices = mutableListOf<WizBulb>()
        backgroundScope.launch { OfflineWatch(bulbs).notices().collect { notices += it } }
        runCurrent()
        return notices
    }

    private fun bulb(online: Boolean, dimming: Int = 100, hidden: Boolean = false) =
        WizBulb(ip = IP, mac = BULB, dimming = dimming, isOnline = online, isHidden = hidden)

    private companion object {
        const val BULB = "AABBCCDDEEFF"
        const val IP = "192.168.1.10"
        const val ROOM = "room_1"
    }
}
