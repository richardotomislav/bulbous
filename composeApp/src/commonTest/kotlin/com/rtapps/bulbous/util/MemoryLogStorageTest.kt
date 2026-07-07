package com.rtapps.bulbous.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests for [MemoryLogStorage] gating and [LogConfig] defaults: the in-memory buffer must
 * be a strict no-op unless explicitly enabled (release builds never enable it), and
 * debug-grade logging must default off.
 *
 * [MemoryLogStorage.add] stores entries via a coroutine on a real `Dispatchers.Default`
 * scope (not the test scheduler), so storage assertions poll with a real-dispatcher delay
 * instead of virtual time.
 */
class MemoryLogStorageTest {

    @AfterTest
    fun resetGlobalState() = runTest {
        MemoryLogStorage.disable()
        LogConfig.debugLoggingEnabled = false
    }

    private suspend fun awaitLogs(expectedNonEmpty: Boolean, attempts: Int = 200): String {
        var logs = ""
        repeat(attempts) {
            logs = MemoryLogStorage.getAll()
            if (logs.isNotEmpty() == expectedNonEmpty) return logs
            withContext(Dispatchers.Default) { delay(10) }
        }
        return logs
    }

    @Test
    fun `storage is disabled unless explicitly enabled`() = runTest {
        assertFalse(MemoryLogStorage.isEnabled(), "memory log storage must be off by default")
    }

    @Test
    fun `add when disabled stores nothing`() = runTest {
        MemoryLogStorage.disable()
        MemoryLogStorage.add("TestTag", "D", "should not be stored")
        // Give the (nonexistent) writer coroutine a chance to run before asserting.
        withContext(Dispatchers.Default) { delay(50) }
        assertEquals("", MemoryLogStorage.getAll())
    }

    @Test
    fun `add after enable stores entry`() = runTest {
        MemoryLogStorage.disable()
        MemoryLogStorage.enable()
        MemoryLogStorage.add("TestTag", "I", "stored message")
        val logs = awaitLogs(expectedNonEmpty = true)
        assertTrue(logs.contains("TestTag"), "stored logs should contain the tag, got: $logs")
        assertTrue(logs.contains("stored message"), "stored logs should contain the message")
    }

    @Test
    fun `disable clears stored logs`() = runTest {
        MemoryLogStorage.enable()
        MemoryLogStorage.add("TestTag", "I", "to be cleared")
        awaitLogs(expectedNonEmpty = true)
        MemoryLogStorage.disable()
        assertFalse(MemoryLogStorage.isEnabled())
        assertEquals("", MemoryLogStorage.getAll())
    }

    @Test
    fun `debug logging defaults off`() {
        assertFalse(LogConfig.debugLoggingEnabled, "debug-grade logging must be opt-in")
    }
}
