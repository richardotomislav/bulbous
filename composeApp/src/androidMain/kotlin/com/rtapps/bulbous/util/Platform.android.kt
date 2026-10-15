package com.rtapps.bulbous.util

import com.rtapps.bulbous.MainActivity
import com.rtapps.bulbous.R
import android.os.Build
import com.rtapps.bulbous.model.WizError
import java.net.NetworkInterface

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

actual fun getLocalIpAddress(): String? {
    try {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        if (interfaces != null) {
            for (networkInterface in interfaces) {
                if (networkInterface.isLoopback || !networkInterface.isUp) continue
                val addresses = networkInterface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val address = addresses.nextElement()
                    val hostAddress = address.hostAddress
                    if (hostAddress != null && hostAddress.contains('.') && !hostAddress.startsWith("127.")) {
                        return hostAddress
                    }
                }
            }
        }
    } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
        // Ignore - permissions might not be available
    }
    return null
}

actual fun exportLogs(logs: String) {
    MainActivity.instance?.exportLogs(logs)
}

/**
 * Android gap (ticket #17): the Storage Access Framework flows are asynchronous and need an
 * `ActivityResult` launcher registered on the activity (the log export in `MainActivity` shows the
 * mechanism), and the ticket's backup flow is the desktop one. Backing up on Android is therefore
 * not wired yet — the shared Ajustes section surfaces this failure through the root ErrorSurface,
 * so the entry reports "not supported" instead of silently doing nothing.
 */
private fun backupFilesUnsupported(): WizError =
    WizError.StorageError(
        MainActivity.instance?.getString(R.string.backup_desktop_only)
            // Only reachable without a live activity, i.e. when no banner is on screen either.
            ?: "backup files are desktop-only for now"
    )

actual suspend fun writeBackupFile(content: String, suggestedName: String): Result<String?> =
    Result.failure(backupFilesUnsupported())

actual suspend fun readBackupFile(): Result<String?> =
    Result.failure(backupFilesUnsupported())
