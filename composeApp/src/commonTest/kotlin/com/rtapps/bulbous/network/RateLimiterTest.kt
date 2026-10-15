package com.rtapps.bulbous.network

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * The limiter every UDP command goes through (`BulbousProtocol.sendCommand`) drops the command
 * that exceeds the window budget. Timing is deliberately irrelevant here: the refill rate of the
 * limiter under test needs 12 real seconds per token, far beyond the microseconds of the loop.
 */
class RateLimiterTest {

    @Test
    fun `rejects the request past the window budget and keeps other keys separate`() = runTest {
        val limiter = RateLimiter(maxRequests = 5, windowDuration = 60.seconds)

        repeat(5) { assertTrue(limiter.tryAcquire("10.0.0.1")) }
        assertFalse(limiter.tryAcquire("10.0.0.1"))
        assertFalse(limiter.wouldAllow("10.0.0.1"))

        assertTrue(limiter.tryAcquire("10.0.0.2"))

        limiter.reset("10.0.0.1")
        assertTrue(limiter.tryAcquire("10.0.0.1"))
    }

    @Test
    fun `the effects engine cap leaves headroom on the default budget`() {
        // The engine's 125 ms frame floor is derived from this cap; keep them in step.
        assertEquals(10, RateLimiter.DEFAULT_MAX_REQUESTS_PER_SECOND)
        assertTrue(1000 / 125 < RateLimiter.DEFAULT_MAX_REQUESTS_PER_SECOND)
    }
}
