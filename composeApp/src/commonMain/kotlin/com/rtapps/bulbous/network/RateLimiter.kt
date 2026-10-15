package com.rtapps.bulbous.network

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * A token bucket rate limiter for controlling the rate of UDP commands.
 * Prevents flooding WiZ bulbs with too many commands in a short period.
 * 
 * Thread-safe and coroutine-friendly implementation using token bucket algorithm.
 * Each key (e.g., bulb MAC) gets its own token bucket.
 * 
 * @param maxRequests Maximum number of requests allowed in the time window
 * @param windowDuration The time window for rate limiting
 */
class RateLimiter(
    private val maxRequests: Int,
    private val windowDuration: Duration
) {
    /**
     * Internal state for each rate-limited key.
     */
    data class BucketState(
        val maxTokens: Int,
        val refillRate: Double,
        var tokens: Double,
        var lastRefillTime: Long
    )
    
    private val mutex = Mutex()
    private val buckets = mutableMapOf<String, BucketState>()
    private val refillRate: Double = maxRequests.toDouble() / windowDuration.inWholeMilliseconds
    
    /**
     * Try to acquire a permit for the given key without waiting.
     * Returns true immediately if within rate limit, false otherwise.
     * 
     * @param key Unique identifier (e.g., bulb MAC address or "global")
     * @return true if permit acquired, false if rate limited
     */
    suspend fun tryAcquire(key: String = "global"): Boolean = mutex.withLock {
        val now = com.rtapps.bulbous.util.currentTimeMillis()
        val bucket = buckets.getOrPut(key) {
            BucketState(
                maxTokens = maxRequests,
                refillRate = refillRate,
                tokens = maxRequests.toDouble(),
                lastRefillTime = now
            )
        }
        
        refill(bucket, now)
        
        if (bucket.tokens >= 1.0) {
            bucket.tokens -= 1.0
            return true
        }
        return false
    }
    
    /**
     * Check if a request would be allowed without actually acquiring a token.
     * 
     * @param key Unique identifier
     * @return true if request would be allowed
     */
    suspend fun wouldAllow(key: String = "global"): Boolean = mutex.withLock {
        val now = com.rtapps.bulbous.util.currentTimeMillis()
        val bucket = buckets[key] ?: BucketState(
            maxTokens = maxRequests,
            refillRate = refillRate,
            tokens = maxRequests.toDouble(),
            lastRefillTime = now
        )
        
        refill(bucket, now)
        bucket.tokens >= 1.0
    }
    
    /**
     * Reset rate limiter for a specific key.
     */
    suspend fun reset(key: String) = mutex.withLock {
        buckets.remove(key)
    }
    
    /**
     * Clear all rate limiters.
     */
    suspend fun clear() = mutex.withLock {
        buckets.clear()
    }
    
    private fun refill(bucket: BucketState, now: Long) {
        val elapsed = now - bucket.lastRefillTime
        if (elapsed > 0) {
            bucket.tokens = minOf(
                bucket.maxTokens.toDouble(), 
                bucket.tokens + elapsed * bucket.refillRate
            )
            bucket.lastRefillTime = now
        }
    }
    
    companion object {
        /**
         * Requests-per-second cap of [DEFAULT]. The effects engine's frame cadence is derived
         * from it (see `EffectsEngine.MIN_FRAME_INTERVAL`) so streaming always keeps headroom on
         * the per-bulb bucket for the user's own commands.
         */
        const val DEFAULT_MAX_REQUESTS_PER_SECOND = 10

        /**
         * Default rate limiter: 10 requests per second per bulb
         */
        val DEFAULT = RateLimiter(maxRequests = DEFAULT_MAX_REQUESTS_PER_SECOND, windowDuration = 1000.milliseconds)
        
        /**
         * Strict rate limiter for sensitive operations: 5 requests per second
         */
        val STRICT = RateLimiter(maxRequests = 5, windowDuration = 1000.milliseconds)
        
        /**
         * Loose rate limiter for bulk operations: 20 requests per second
         */
        val LOOSE = RateLimiter(maxRequests = 20, windowDuration = 1000.milliseconds)
    }
}



