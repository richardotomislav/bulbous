package com.example.wiztroller

import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual class AppLogger actual constructor(logToFile: Boolean) {
    private val logToFile: Boolean = logToFile
    private var memoryLoggingEnabled: Boolean = false
    
    private val dateFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    
    private val logFile: File? by lazy {
        if (!logToFile) null
        else try {
            val logsDir = File(System.getProperty("user.home"), "WiZController")
            if (!logsDir.exists()) logsDir.mkdirs()
            File(logsDir, "wiz_controller.log")
        } catch (e: Exception) {
            null
        }
    }
    
    private fun logToFile(tag: String, level: String, message: String) {
        if (this.logToFile) {
            logFile?.let { file ->
                try {
                    val formattedMessage = "[$level/${LocalDateTime.now().format(dateFormatter)}] $tag: $message"
                    FileWriter(file, true).use { writer ->
                        writer.append(formattedMessage).append('\n')
                    }
                } catch (e: IOException) {
                    // Ignore
                }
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

    /**
     * Get all available logs for export (combines file and memory logs).
     * Platform implementation of the common getAllLogsForExport() method.
     */
    actual suspend fun getAllLogsForExport(): String = withContext(Dispatchers.IO) {
        val fileLogs = if (logToFile && logFile?.exists() == true) {
            try {
                logFile?.readText() ?: ""
            } catch (e: Exception) {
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
    
    actual fun v(tag: String, message: String) {
        println("[V/${LocalDateTime.now().format(dateFormatter)}] $tag: $message")
        logToFile(tag, "V", message)
        logToMemory("V", tag, message)
    }

    actual fun d(tag: String, message: String) {
        println("[D/${LocalDateTime.now().format(dateFormatter)}] $tag: $message")
        logToFile(tag, "D", message)
        logToMemory("D", tag, message)
    }

    actual fun i(tag: String, message: String) {
        println("[I/${LocalDateTime.now().format(dateFormatter)}] $tag: $message")
        logToFile(tag, "I", message)
        logToMemory("I", tag, message)
    }

    actual fun w(tag: String, message: String) {
        System.err.println("[W/${LocalDateTime.now().format(dateFormatter)}] $tag: $message")
        logToFile(tag, "W", message)
        logToMemory("W", tag, message)
    }

    actual fun e(tag: String, message: String) {
        System.err.println("[E/${LocalDateTime.now().format(dateFormatter)}] $tag: $message")
        logToFile(tag, "E", message)
        logToMemory("E", tag, message)
    }

    actual fun e(tag: String, message: String, throwable: Throwable) {
        System.err.println("[E/${LocalDateTime.now().format(dateFormatter)}] $tag: $message")
        logToFile(tag, "E", "$message\n${throwable.stackTraceToString()}")
        logToMemory("E", tag, "$message\n${throwable.stackTraceToString()}")
        throwable.printStackTrace(System.err)
    }
}

actual fun getCurrentLogTimestamp(): String {
    val dateFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    return LocalDateTime.now().format(dateFormatter)
}
