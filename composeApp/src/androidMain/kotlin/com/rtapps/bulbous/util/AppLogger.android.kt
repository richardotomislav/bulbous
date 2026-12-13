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

/** Internal-storage file-log size cap before a single rollover to "<name>.old" occurs. */
private const val MAX_LOG_FILE_BYTES = 5L * 1024 * 1024

actual class AppLogger actual constructor(
    private val instanceTag: String,
    private val logToFile: Boolean
) {
    actual companion object {
        actual val logFlow: SharedFlow<String> = MemoryLogStorage.logFlow

        /**
         * Application context for the internal-storage file sink. Set once in
         * BulbousApplication.onCreate. Without it the file sink is disabled —
         * external storage is never used (writes there fail silently on API 29+).
         */
        @Volatile
        var appContext: Context? = null
    }

    private var memoryLoggingEnabled: Boolean = false

    @Volatile
    private var cachedLogFile: File? = null

    /**
     * Resolves the internal-storage log file, caching once successful. Not `lazy` on purpose:
     * a logger constructed before BulbousApplication.onCreate sets [appContext] must still
     * pick up the file sink on later calls instead of caching null forever.
     */
    private fun logFileOrNull(): File? {
        cachedLogFile?.let { return it }
        if (!logToFile) return null
        val ctx = appContext ?: return null
        return try {
            val logsDir = File(ctx.filesDir, "logs")
            if (!logsDir.exists()) logsDir.mkdirs()
            File(logsDir, "wiz_controller.log").also { cachedLogFile = it }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // File sink unavailable (no app context yet, storage failure): memory/console
            // sinks still work, so this stays silent by design.
            null
        }
    }

    private val dateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())

    private fun logToFile(level: String, tag: String, message: String) {
        if (this.logToFile) {
            logFileOrNull()?.let { file ->
                try {
                    rotateIfNeeded(file)
                    val formatted = "[$level/${dateFormat.format(Date())}] $tag: $message"
                    FileWriter(file, true).use { writer ->
                        writer.append(formatted).append('\n')
                    }
                } catch (e: IOException) {
                    // Logging must never crash the app; swallow file-sink failures
                    // (IO errors, storage full, security restrictions).
                }
            }
        }
    }

    /**
     * Caps the log file at ~5 MB with a single rollover: when the cap is hit, the current
     * file is renamed to "<name>.old" (replacing any previous .old) and a fresh file starts.
     * Mirrors the desktop logger's rotation.
     */
    private fun rotateIfNeeded(file: File) {
        if (file.exists() && file.length() >= MAX_LOG_FILE_BYTES) {
            val oldFile = File(file.parentFile, "${file.name}.old")
            if (oldFile.exists()) oldFile.delete()
            file.renameTo(oldFile)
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
        val exportFile = logFileOrNull()
        val fileLogs = if (logToFile && exportFile?.exists() == true) {
            try {
                exportFile.readText()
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
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val exportFile = File(exportsDir, "wiz_controller_logs_${com.rtapps.bulbous.util.currentTimeMillis()}.txt")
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
        // Skip verbose/debug logging (including all string building) unless debug logging
        // is explicitly enabled — these levels fire on hot paths (per-bulb refresh, widget updates).
        if ((level == "V" || level == "D") && !LogConfig.debugLoggingEnabled) return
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



