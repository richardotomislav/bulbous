package com.rtapps.bulbous.util

import com.rtapps.bulbous.MainActivity
import com.rtapps.bulbous.R
import android.os.Build
import com.rtapps.bulbous.model.WizError
import java.net.NetworkInterface

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"

    /** No SAF launcher is registered, so the Ajustes backup section stays hidden (ticket #17/#18). */
    override val supportsBackupFiles: Boolean = false

    /** ADR-0002: the app-side Schedules and Timers are Android-only, and this is that platform. */
    override val supportsSchedules: Boolean = true
}

actual fun getPlatform(): Platform = AndroidPlatform()

actual fun getLocalIpAddress(): String? = getLocalIpAddresses().firstOrNull()

actual fun getLocalIpAddresses(): List<String> {
    val addresses = mutableListOf<String>()
    try {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return addresses
        for (networkInterface in interfaces) {
            if (networkInterface.isLoopback || !networkInterface.isUp) continue
            val interfaceAddresses = networkInterface.inetAddresses
            while (interfaceAddresses.hasMoreElements()) {
                val hostAddress = interfaceAddresses.nextElement().hostAddress ?: continue
                // IPv4 only: WiZ speaks only IPv4 (docs/wiz-protocol.md), and a "a.b.c.d" check
                // keeps IPv6 scoped addresses (fe80::...) out of the list.
                if (hostAddress.count { it == '.' } == 3 && !hostAddress.startsWith("127.")) {
                    addresses.add(hostAddress)
                }
            }
        }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        // Best-effort: no addresses means "this phone's network is unknown", which callers treat
        // as "cannot judge the bulbs", never as an outage.
    }
    return addresses
}

actual fun exportLogs(logs: String) {
    MainActivity.instance?.exportLogs(logs)
}

/**
 * Android gap (ticket #17): the Storage Access Framework flows are asynchronous and need an
 * `ActivityResult` launcher registered on the activity (the log export in `MainActivity` shows the
 * mechanism), and the ticket's backup flow is the desktop one. Backing up on Android is therefore
 * not wired yet — `Platform.supportsBackupFiles` is false, so Ajustes hides the whole backup
 * section instead of showing buttons that could only fail; if these are ever reached anyway, the
 * shared error surface still reports "not supported" rather than silently doing nothing.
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
