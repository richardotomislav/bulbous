package com.example.wiztroller.network

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/**
 * Unit tests for RateLimiter class.
 * Tests token bucket rate limiting behavior through public API only.
 */
class RateLimiterTest {

    @Test
    fun tryAcquireReturnsTrueForFirstRequest() = runTest {
        val limiter = RateLimiter(maxRequests = 10, windowDuration = 1000.milliseconds)
        assertTrue(limiter.tryAcquire("test"))
    }

    @Test
    fun tryAcquireReturnsTrueForMultipleRequestsWithinLimit() = runTest {
        val limiter = RateLimiter(maxRequests = 5, windowDuration = 1000.milliseconds)
        val key = "test"
        
        repeat(5) {
            assertTrue(limiter.tryAcquire(key), "Request $it should be allowed")
        }
    }

    @Test
    fun tryAcquireReturnsFalseWhenLimitExceeded() = runTest {
        val limiter = RateLimiter(maxRequests = 3, windowDuration = 1000.milliseconds)
        val key = "test"
        
        repeat(3) {
            limiter.tryAcquire(key)
        }
        
        assertFalse(limiter.tryAcquire(key))
    }

    @Test
    fun differentKeysHaveSeparateLimits() = runTest {
        val limiter = RateLimiter(maxRequests = 2, windowDuration = 1000.milliseconds)
        
        assertTrue(limiter.tryAcquire("key1"))
        assertTrue(limiter.tryAcquire("key1"))
        assertFalse(limiter.tryAcquire("key1"))
        
        assertTrue(limiter.tryAcquire("key2"))
        assertTrue(limiter.tryAcquire("key2"))
        assertFalse(limiter.tryAcquire("key2"))
    }

    @Test
    fun resetClearsSpecificKeyBucket() = runTest {
        val limiter = RateLimiter(maxRequests = 2, windowDuration = 1000.milliseconds)
        
        assertTrue(limiter.tryAcquire("key1"))
        assertTrue(limiter.tryAcquire("key1"))
        assertFalse(limiter.tryAcquire("key1"))
        
        limiter.reset("key1")
        
        assertTrue(limiter.tryAcquire("key1"))
    }

    @Test
    fun clearClearsAllBuckets() = runTest {
        val limiter = RateLimiter(maxRequests = 1, windowDuration = 1000.milliseconds)
        
        limiter.tryAcquire("key1")
        limiter.tryAcquire("key2")
        limiter.tryAcquire("key3")
        
        assertFalse(limiter.tryAcquire("key1"))
        assertFalse(limiter.tryAcquire("key2"))
        
        limiter.clear()
        
        assertTrue(limiter.tryAcquire("key1"))
        assertTrue(limiter.tryAcquire("key2"))
        assertTrue(limiter.tryAcquire("key3"))
    }

    @Test
    fun wouldAllowReturnsTrueWhenRequestWouldBeAllowed() = runTest {
        val limiter = RateLimiter(maxRequests = 3, windowDuration = 1000.milliseconds)
        
        assertTrue(limiter.wouldAllow("test"))
        limiter.tryAcquire("test")
        assertTrue(limiter.wouldAllow("test"))
    }

    @Test
    fun wouldAllowReturnsFalseWhenRequestWouldBeRateLimited() = runTest {
        val limiter = RateLimiter(maxRequests = 2, windowDuration = 1000.milliseconds)
        
        limiter.tryAcquire("test")
        limiter.tryAcquire("test")
        
        assertFalse(limiter.wouldAllow("test"))
    }

    @Test
    fun wouldAllowDoesNotConsumeToken() = runTest {
        val limiter = RateLimiter(maxRequests = 2, windowDuration = 1000.milliseconds)
        
        repeat(5) {
            assertTrue(limiter.wouldAllow("test"))
        }
        
        assertTrue(limiter.tryAcquire("test"))
        assertTrue(limiter.tryAcquire("test"))
        assertFalse(limiter.tryAcquire("test"))
    }

    @Test
    fun globalKeyWorksAsExpected() = runTest {
        val limiter = RateLimiter(maxRequests = 2, windowDuration = 1000.milliseconds)
        
        assertTrue(limiter.tryAcquire())
        assertTrue(limiter.tryAcquire())
        assertFalse(limiter.tryAcquire())
    }

    @Test
    fun predefinedLimitersWorkCorrectly() = runTest {
        assertTrue(RateLimiter.DEFAULT.tryAcquire("default_test"))
        assertTrue(RateLimiter.STRICT.tryAcquire("strict_test"))
        assertTrue(RateLimiter.LOOSE.tryAcquire("loose_test"))
    }
}
