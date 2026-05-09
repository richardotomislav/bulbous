package com.rtapps.bulbous.util

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext

actual class AppLogger actual constructor(
    private val instanceTag: String,
    private val logToFile: Boolean
) {
    actual companion object {
        actual val logFlow: SharedFlow<String> = MemoryLogStorage.logFlow
    }

    private var memoryLoggingEnabled: Boolean = false
    
    private val logFile: File? by lazy {
        if (!logToFile) null
        else try {
            val logsDir = File(android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOCUMENTS), "WiZController")
            if (!logsDir.exists()) logsDir.mkdirs()
            File(logsDir, "wiz_controller.log")
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        }
    }
    
    private val dateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    
    private fun logToFile(level: String, tag: String, message: String) {
        if (this.logToFile) {
            logFile?.let { file ->
                try {
                    val formatted = "[$level/${dateFormat.format(Date())}] $tag: $message"
                    FileWriter(file, true).use { writer ->
                        writer.append(formatted).append('\n')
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

    suspend fun exportLogs(context: Context) = withContext(Dispatchers.IO) {
        val logsContent = getAllLogsForExport()
        if (logsContent.isBlank()) return@withContext
        
        try {
            val cacheDir = context.cacheDir
            val exportFile = File(cacheDir, "wiz_controller_logs_${com.rtapps.bulbous.util.currentTimeMillis()}.txt")
            FileWriter(exportFile).use { writer ->
                writer.write(logsContent)
            }
            
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", exportFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "WiZ Controller Logs")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            
            withContext(Dispatchers.Main) {
                context.startActivity(Intent.createChooser(shareIntent, "Export WiZ Logs"))
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("AppLogger", "Failed to export logs", e)
        }
    }

    private fun logMessage(level: String, tag: String, message: String, context: Map<String, Any?>?, throwable: Throwable? = null) {
        val fullTag = "[$instanceTag] $tag"
        val contextString = context?.let { ctx ->
            if (ctx.isEmpty()) "" else " | Context: ${ctx.entries.joinToString(", ") { "${it.key}=${it.value}" }}"
        } ?: ""
        val formattedMessage = "$message$contextString"
        
        when (level) {
            "V" -> Log.v(fullTag, formattedMessage)
            "D" -> Log.d(fullTag, formattedMessage)
            "I" -> Log.i(fullTag, formattedMessage)
            "W" -> Log.w(fullTag, formattedMessage)
            "E" -> {
                if (throwable != null) Log.e(fullTag, formattedMessage, throwable)
                else Log.e(fullTag, formattedMessage)
            }
        }
        
        val persistMessage = if (throwable != null) "$formattedMessage\n${throwable.stackTraceToString()}" else formattedMessage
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
    val dateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    return dateFormat.format(Date())
}



