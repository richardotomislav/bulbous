package com.rtapps.bulbous.util

import com.rtapps.bulbous.model.WizError
import java.net.NetworkInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class JVMPlatform: Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"

    /** [writeBackupFile]/[readBackupFile] use the platform's own file dialogs here. */
    override val supportsBackupFiles: Boolean = true

    /** ADR-0002: no tray-resident runner exists here, so desktop hides Schedules and Timers. */
    override val supportsSchedules: Boolean = false
}

actual fun getPlatform(): Platform = JVMPlatform()

actual fun getLocalIpAddress(): String? = getLocalIpAddresses().firstOrNull()

actual fun getLocalIpAddresses(): List<String> {
    val addresses = mutableListOf<String>()
    try {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return addresses
        for (networkInterface in interfaces) {
            if (networkInterface.isLoopback || !networkInterface.isUp) continue

            val name = networkInterface.name.lowercase()
            val displayName = networkInterface.displayName.lowercase()
            if (name.contains("vbox") || name.contains("virtual") || name.contains("wsl") || name.contains("vpn") ||
                displayName.contains("vbox") || displayName.contains("virtual") || displayName.contains("wsl") || displayName.contains("vpn")) {
                continue
            }

            val interfaceAddresses = networkInterface.inetAddresses
            while (interfaceAddresses.hasMoreElements()) {
                val hostAddress = interfaceAddresses.nextElement().hostAddress ?: continue
                if (hostAddress.count { it == '.' } == 3 && !hostAddress.startsWith("127.")) {
                    addresses.add(hostAddress)
                }
            }
        }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        // NIC enumeration is best-effort: callers fall back to the default local IP.
    }
    return addresses
}

actual fun exportLogs(logs: String) {
    java.awt.EventQueue.invokeLater {
        val dialog = java.awt.FileDialog(null as java.awt.Frame?, "Export Logs", java.awt.FileDialog.SAVE)
        dialog.file = "wiz_controller_logs.txt"
        dialog.isVisible = true
        
        val dir = dialog.directory
        val file = dialog.file
        if (dir != null && file != null) {
            val path = java.io.File(dir, file)
            path.writeText(logs)
        }
    }
}

actual suspend fun writeBackupFile(content: String, suggestedName: String): Result<String?> {
    val picked = pickFile("Export backup", java.awt.FileDialog.SAVE, suggestedName)
        .getOrElse { return Result.failure(it) }
    if (picked == null) return Result.success(null) // user cancelled the dialog

    return try {
        // A name typed without an extension still gets the format's own, so the file is
        // recognisable when it comes back through the import dialog.
        val target = if (picked.name.contains('.')) picked else java.io.File(picked.parentFile, picked.name + ".json")
        withContext(Dispatchers.IO) { target.writeText(content) }
        Result.success(target.absolutePath)
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Result.failure(WizError.StorageError("could not write the backup (${e.message})", e))
    }
}

actual suspend fun readBackupFile(): Result<String?> {
    val picked = pickFile("Import backup", java.awt.FileDialog.LOAD)
        .getOrElse { return Result.failure(it) }
    if (picked == null) return Result.success(null) // user cancelled the dialog

    return try {
        Result.success(withContext(Dispatchers.IO) { picked.readText() })
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Result.failure(WizError.StorageError("could not read the backup (${e.message})", e))
    }
}

/**
 * Shows the platform's own file dialog and waits for the user. The dialog runs on the AWT event
 * thread (like [exportLogs]); the caller gets its choice, null when it was cancelled.
 */
private suspend fun pickFile(title: String, mode: Int, fileName: String? = null): Result<java.io.File?> {
    val picked = CompletableDeferred<Result<java.io.File?>>()
    java.awt.EventQueue.invokeLater {
        picked.complete(
            runCatching {
                val dialog = java.awt.FileDialog(null as java.awt.Frame?, title, mode)
                fileName?.let { dialog.file = it }
                System.getProperty("user.home")?.let { dialog.directory = it }
                dialog.isVisible = true

                val dir = dialog.directory
                val name = dialog.file
                if (dir == null || name == null) null else java.io.File(dir, name)
            }
        )
    }
    return picked.await()
}



