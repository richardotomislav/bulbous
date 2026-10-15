package com.rtapps.bulbous.util

import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext

/** Desktop file-log size cap before a single rollover to "<name>.old" occurs (audit finding 35). */
private const val MAX_LOG_FILE_BYTES = 5L * 1024 * 1024

actual class AppLogger actual constructor(
    private val instanceTag: String,
    private val logToFile: Boolean
) {
    actual companion object {
        actual val logFlow: SharedFlow<String> = MemoryLogStorage.logFlow
    }

    private var memoryLoggingEnabled: Boolean = false
    private val dateFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    
    private val logFile: File? by lazy {
        if (!logToFile) null
        else try {
            val logsDir = File(System.getProperty("user.home"), "WiZController")
            if (!logsDir.exists()) logsDir.mkdirs()
            File(logsDir, "wiz_controller.log")
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // File sink unavailable (read-only home, security manager): the app keeps logging
            // to the console/memory sinks, so this stays silent by design.
            null
        }
    }
    
    private fun logToFile(level: String, tag: String, message: String) {
        if (this.logToFile) {
            logFile?.let { file ->
                try {
                    rotateIfNeeded(file)
                    val formatted = "[$level/${LocalDateTime.now().format(dateFormatter)}] $tag: $message"
                    FileWriter(file, true).use { writer ->
                        writer.append(formatted).append('\n')
                    }
                } catch (e: Exception) {
                    // Logging must never crash the app; swallow file-sink failures
                    // (IO errors, Windows file locks, security restrictions).
                }
            }
        }
    }

    /**
     * Caps the log file at ~5 MB with a single rollover: when the cap is hit, the current
     * file is renamed to "<name>.old" (replacing any previous .old) and a fresh file is started.
     */
    private fun rotateIfNeeded(file: File) {
        if (file.exists() && file.length() >= MAX_LOG_FILE_BYTES) {
            val oldFile = File(file.parentFile, "${file.name}.old")
            if (oldFile.exists()) oldFile.delete()
            if (!file.renameTo(oldFile)) {
                // Windows can hold the file locked; renameTo reports failure instead of
                // throwing. Skip rotation this round rather than losing log writes.
                System.err.println("AppLogger: log rotation failed (file locked?), will retry on next write")
            }
        }
    }
    
    private fun logToMemory(level: String, tag: String, message: String) {
        if (memoryLoggingEnabled || MemoryLogStorage.isEnabled()) {
            MemoryLogStorage.add(tag, level, message)
        }
    }
    
    actual fun enableMemoryLogging() {
        memoryLoggingEnabled = true
        MemoryLogStorage.enable()
    }
    
    actual suspend fun disableMemoryLogging() {
        memoryLoggingEnabled = false
        MemoryLogStorage.disable()
    }
    
    actual fun isMemoryLoggingEnabled(): Boolean = memoryLoggingEnabled && MemoryLogStorage.isEnabled()
    
    actual suspend fun getLogs(): String = withContext(Dispatchers.Default) {
        MemoryLogStorage.getAll()
    }
    
    actual suspend fun clearLogs() = withContext(Dispatchers.Default) {
        MemoryLogStorage.clear()
    }

    actual suspend fun getAllLogsForExport(): String = withContext(Dispatchers.IO) {
        val fileLogs = if (logToFile && logFile?.exists() == true) {
            try {
                logFile?.readText() ?: ""
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                "Error reading log file: ${e.message}\n\n"
            }
        } else {
            ""
        }
        val memoryLogs = getLogs()
        if (fileLogs.isNotBlank() && memoryLogs.isNotBlank()) {
            "=== File Logs ===\n$fileLogs\n\n=== Memory Logs ===\n$memoryLogs"
        } else if (fileLogs.isNotBlank()) {
            fileLogs
        } else {
            memoryLogs
        }
    }

    private fun logMessage(level: String, tag: String, message: String, context: Map<String, Any?>?, throwable: Throwable? = null) {
        // Skip verbose/debug logging (including all string building) unless debug logging
        // is explicitly enabled — these levels fire on hot paths (per-bulb refresh, discovery).
        if ((level == "V" || level == "D") && !LogConfig.debugLoggingEnabled) return
        val fullTag = "[$instanceTag] $tag"
        val contextString = context?.let { ctx ->
            if (ctx.isEmpty()) "" else " | Context: ${ctx.entries.joinToString(", ") { "${it.key}=${it.value}" }}"
        } ?: ""
        val formattedMessage = "$message$contextString"

        val output = "[$level/${LocalDateTime.now().format(dateFormatter)}] $fullTag: $formattedMessage"
        if (level == "W" || level == "E") System.err.println(output)
        else println(output)
        
        val persistMessage = if (throwable != null) {
            throwable.printStackTrace(System.err)
            "$formattedMessage\n${throwable.stackTraceToString()}"
        } else formattedMessage
        
        logToFile(level, fullTag, persistMessage)
        logToMemory(level, fullTag, persistMessage)
    }

    actual fun v(tag: String, message: String, context: Map<String, Any?>?) {
        logMessage("V", tag, message, context)
    }

    actual fun d(tag: String, message: String, context: Map<String, Any?>?) {
        logMessage("D", tag, message, context)
    }

    actual fun i(tag: String, message: String, context: Map<String, Any?>?) {
        logMessage("I", tag, message, context)
    }

    actual fun w(tag: String, message: String, context: Map<String, Any?>?) {
        logMessage("W", tag, message, context)
    }

    actual fun e(tag: String, message: String, context: Map<String, Any?>?, throwable: Throwable?) {
        logMessage("E", tag, message, context, throwable)
    }

    actual fun perf(tag: String, operation: String, durationMs: Long, context: Map<String, Any?>?) {
        val perfContext = (context ?: emptyMap()).toMutableMap()
        perfContext["durationMs"] = durationMs
        logMessage("I", tag, "PERF: $operation took $durationMs ms", perfContext)
    }
}

actual fun getCurrentLogTimestamp(): String {
    val dateFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    return LocalDateTime.now().format(dateFormatter)
}



