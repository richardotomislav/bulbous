package com.rtapps.bulbous.util

interface Platform {
    val name: String

    /**
     * Whether [writeBackupFile]/[readBackupFile] are actually wired on this platform. Android's
     * Storage Access Framework flows need an `ActivityResult` launcher registered on the activity
     * and are not built yet, so Ajustes hides its whole backup section there (see
     * `SettingsScreen`) instead of offering buttons that can only fail; the `actual`s still
     * report the gap loudly if called from anywhere else.
     */
    val supportsBackupFiles: Boolean
}

expect fun getPlatform(): Platform

/**
 * Get the local IP address of the device for subnet scanning.
 */
expect fun getLocalIpAddress(): String?

/**
 * Export logs to a file chosen by the user.
 */
expect fun exportLogs(logs: String)

/**
 * Writes a backup document to a file the user picks ([suggestedName] pre-fills the platform
 * dialog). Returns the written path, null when the user cancelled, or a failure when the
 * platform cannot write it — see the Android gap note in `Platform.android.kt`.
 */
expect suspend fun writeBackupFile(content: String, suggestedName: String): Result<String?>

/**
 * Reads the backup document the user picks. Returns its text, null when the user cancelled, or a
 * failure when the platform cannot read it.
 */
expect suspend fun readBackupFile(): Result<String?>



