package com.example.wiztroller

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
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

    /**
     * Export logs to a shareable file using Android's Intent system.
     * Creates a copy of the log file (or in-memory logs) and shares it via Intent.
     * 
     * @param context Android context for starting the intent
     */
    suspend fun exportLogs(context: Context) = withContext(Dispatchers.IO) {
        val logsContent = getAllLogsForExport()
        
        if (logsContent.isBlank()) {
            withContext(Dispatchers.Main) {
                Log.w("AppLogger", "No logs to export")
            }
            return@withContext
        }
        
        try {
            // Create a temporary file in cache directory for sharing
            val cacheDir = context.cacheDir
            val exportFile = File(cacheDir, "wiz_controller_logs_${System.currentTimeMillis()}.txt")
            FileWriter(exportFile).use { writer ->
                writer.write(logsContent)
            }
            
            // Share the file using FileProvider
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                exportFile
            )
            
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "WiZ Controller Logs")
                putExtra(Intent.EXTRA_TITLE, "WiZ Controller Logs Export")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            
            withContext(Dispatchers.Main) {
                context.startActivity(Intent.createChooser(shareIntent, "Export WiZ Logs"))
            }
        } catch (e: Exception) {
            Log.e("AppLogger", "Failed to export logs", e)
            withContext(Dispatchers.Main) {
                // Fallback: copy to clipboard
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val clip = android.content.ClipData.newPlainText("WiZ Logs", logsContent)
                clipboard.setPrimaryClip(clip)
            }
        }
    }
    
    actual fun v(tag: String, message: String) {
        Log.v(tag, message)
        logToFile("[V/${dateFormat.format(Date())}] $tag: $message")
        logToMemory("V", tag, message)
    }

    actual fun d(tag: String, message: String) {
        Log.d(tag, message)
        logToFile("[D/${dateFormat.format(Date())}] $tag: $message")
        logToMemory("D", tag, message)
    }

    actual fun i(tag: String, message: String) {
        Log.i(tag, message)
        logToFile("[I/${dateFormat.format(Date())}] $tag: $message")
        logToMemory("I", tag, message)
    }

    actual fun w(tag: String, message: String) {
        Log.w(tag, message)
        logToFile("[W/${dateFormat.format(Date())}] $tag: $message")
        logToMemory("W", tag, message)
    }

    actual fun e(tag: String, message: String) {
        Log.e(tag, message)
        logToFile("[E/${dateFormat.format(Date())}] $tag: $message")
        logToMemory("E", tag, message)
    }

    actual fun e(tag: String, message: String, throwable: Throwable) {
        Log.e(tag, message, throwable)
        logToFile("[E/${dateFormat.format(Date())}] $tag: $message\n${throwable.stackTraceToString()}")
        logToMemory("E", tag, "$message\n${throwable.stackTraceToString()}")
    }
}

actual fun getCurrentLogTimestamp(): String {
    val dateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    return dateFormat.format(Date())
}
