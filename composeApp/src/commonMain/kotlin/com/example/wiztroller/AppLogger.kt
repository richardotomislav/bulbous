package com.example.wiztroller

import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Cross-platform logging utility.
 * On Android: logs to Logcat + optional file
 * On Desktop: logs to console + optional file
 * 
 * Supports in-memory logging for export without file permissions.
 */
expect class AppLogger(logToFile: Boolean = false) {
    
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
     * Returns empty string if memory logging is not enabled.
     */
    suspend fun getLogs(): String
    
    /**
     * Clear all logs from memory.
     */
    suspend fun clearLogs()

    /**
     * Get all available logs for export.
     * Platform implementations may include file-based logs if available.
     * This is platform-specific - Android implementation may read from file,
     * while desktop implementation returns in-memory logs only.
     */
    suspend fun getAllLogsForExport(): String

    fun v(tag: String, message: String)
    fun d(tag: String, message: String)
    fun i(tag: String, message: String)
    fun w(tag: String, message: String)
    fun e(tag: String, message: String)
    fun e(tag: String, message: String, throwable: Throwable)
}

/**
 * Platform-specific timestamp provider for logs.
 * Should return formatted time like "HH:mm:ss.SSS"
 */
expect fun getCurrentLogTimestamp(): String

/**
 * Shared in-memory log storage across all AppLogger instances.
 * Thread-safe using Mutex for concurrent access.
 */
object MemoryLogStorage {
    private val mutex = Mutex()
    private val logs = mutableListOf<String>()
    private var enabled = true
    private const val MAX_LOGS = 1000  // Prevent memory overflow
    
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
        GlobalScope.launch {
            mutex.withLock {
                if (enabled) {
                    if (logs.size >= MAX_LOGS) {
                        logs.removeAt(0)
                    }
                    val timestamp = getCurrentLogTimestamp()
                    logs.add("[$timestamp] [$level] $tag: $message")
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
