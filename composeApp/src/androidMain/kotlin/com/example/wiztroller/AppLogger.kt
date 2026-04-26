package com.example.wiztroller

import android.util.Log
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual class AppLogger actual constructor(logToFile: Boolean) {
    private val logToFile: Boolean = logToFile
    private var memoryLoggingEnabled: Boolean = false
    
    private val logFile: File? by lazy {
        if (!logToFile) null
        else try {
            val logsDir = File(android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOCUMENTS), "WiZController")
            if (!logsDir.exists()) logsDir.mkdirs()
            File(logsDir, "wiz_controller.log")
        } catch (e: Exception) {
            null
        }
    }
    
    private val dateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    
    private fun logToFile(message: String) {
        if (this.logToFile) {
            logFile?.let { file ->
                try {
                    FileWriter(file, true).use { writer ->
                        writer.append(message).append('\n')
                    }
                } catch (e: IOException) {
                    // Ignore
                }
            }
        }
    }
    
    private suspend fun logToMemory(level: String, tag: String, message: String) {
        if (memoryLoggingEnabled) {
            withContext(Dispatchers.Default) {
                MemoryLogStorage.add(tag, level, message)
            }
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
    
    actual fun v(tag: String, message: String) {
        Log.v(tag, message)
        logToFile("[V/${dateFormat.format(Date())}] $tag: $message")
        // Don't store verbose logs in memory by default
    }

    actual fun d(tag: String, message: String) {
        Log.d(tag, message)
        logToFile("[D/${dateFormat.format(Date())}] $tag: $message")
        // Don't store debug logs in memory by default
    }

    actual fun i(tag: String, message: String) {
        Log.i(tag, message)
        logToFile("[I/${dateFormat.format(Date())}] $tag: $message")
        // Note: For in-memory logging that persists across instances, 
        // consider enabling memory logging explicitly
    }

    actual fun w(tag: String, message: String) {
        Log.w(tag, message)
        logToFile("[W/${dateFormat.format(Date())}] $tag: $message")
    }

    actual fun e(tag: String, message: String) {
        Log.e(tag, message)
        logToFile("[E/${dateFormat.format(Date())}] $tag: $message")
    }

    actual fun e(tag: String, message: String, throwable: Throwable) {
        Log.e(tag, message, throwable)
        logToFile("[E/${dateFormat.format(Date())}] $tag: $message\n${throwable.stackTraceToString()}")
    }
}

