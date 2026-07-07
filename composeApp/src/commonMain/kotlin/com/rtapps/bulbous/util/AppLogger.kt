package com.rtapps.bulbous.util

import kotlin.concurrent.Volatile
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Cross-platform logging utility.
 * On Android: logs to Logcat + optional file
 * On Desktop: logs to console + optional file
 * 
 * Supports in-memory logging, log flows for UI, and contextual logging.
 */
expect class AppLogger(instanceTag: String = "App", logToFile: Boolean = false) {
    
    companion object {
        /**
         * A flow of all log messages emitted by any AppLogger instance.
         */
        val logFlow: SharedFlow<String>
    }

    /**
     * Enable in-memory log storage. Logs will be kept in memory and can be exported.
     */
    fun enableMemoryLogging()
    
    /**
     * Disable in-memory log storage and clear all stored logs.
     */
    suspend fun disableMemoryLogging()
    
    /**
     * Check if in-memory logging is enabled.
     */
    fun isMemoryLoggingEnabled(): Boolean
    
    /**
     * Get all logs stored in memory as a formatted string.
     */
    suspend fun getLogs(): String
    
    /**
     * Clear all logs from memory.
     */
    suspend fun clearLogs()

    /**
     * Get all available logs for export.
     */
    suspend fun getAllLogsForExport(): String

    // Standard logging with context support
    fun v(tag: String, message: String, context: Map<String, Any?>? = null)
    fun d(tag: String, message: String, context: Map<String, Any?>? = null)
    fun i(tag: String, message: String, context: Map<String, Any?>? = null)
    fun w(tag: String, message: String, context: Map<String, Any?>? = null)
    fun e(tag: String, message: String, context: Map<String, Any?>? = null, throwable: Throwable? = null)
    
    /**
     * Specialized performance logging.
     */
    fun perf(tag: String, operation: String, durationMs: Long, context: Map<String, Any?>? = null)
}

/**
 * Platform-specific timestamp provider for logs.
 * Should return formatted time like "HH:mm:ss.SSS"
 */
expect fun getCurrentLogTimestamp(): String

/**
 * Runtime switches for debug-grade logging. Off by default so release builds skip
 * verbose/debug string building and sinks entirely; debug entry points
 * (BulbousApplication when debuggable, desktop main with -DdebugLogs=true) turn them on.
 */
object LogConfig {
    @Volatile
    var debugLoggingEnabled: Boolean = false
}

/**
 * Shared in-memory log storage across all AppLogger instances.
 * Thread-safe using Mutex for concurrent access.
 * Disabled by default — enabled only alongside debug tooling (log viewer/server).
 */
object MemoryLogStorage {
    private val mutex = Mutex()
    private val logs = mutableListOf<String>()
    @Volatile
    private var enabled = false
    private const val MAX_LOGS = 1000  // Prevent memory overflow

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val _logFlow = MutableSharedFlow<String>(extraBufferCapacity = 100)
    val logFlow = _logFlow.asSharedFlow()

    fun enable() {
        enabled = true
    }

    suspend fun disable() {
        mutex.withLock {
            logs.clear()
            enabled = false
        }
    }

    fun isEnabled(): Boolean = enabled

    fun add(tag: String, level: String, message: String) {
        if (!enabled) return
        val formatted = "[$level] $tag: $message"
        _logFlow.tryEmit(formatted)

        scope.launch {
            mutex.withLock {
                if (enabled) {
                    if (logs.size >= MAX_LOGS) {
                        logs.removeAt(0)
                    }
                    val timestamp = getCurrentLogTimestamp()
                    logs.add("[$timestamp] $formatted")
                }
            }
        }
    }
    
    suspend fun getAll(): String = mutex.withLock {
        logs.joinToString("\n")
    }
    
    suspend fun clear() = mutex.withLock {
        logs.clear()
    }
}



