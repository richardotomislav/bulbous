package com.rtapps.bulbous.util

import java.net.NetworkInterface

class JVMPlatform: Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"
}

actual fun getPlatform(): Platform = JVMPlatform()

actual fun getLocalIpAddress(): String? {
    try {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        if (interfaces != null) {
            for (networkInterface in interfaces) {
                if (networkInterface.isLoopback || !networkInterface.isUp) continue
                
                val name = networkInterface.name.lowercase()
                val displayName = networkInterface.displayName.lowercase()
                if (name.contains("vbox") || name.contains("virtual") || name.contains("wsl") || name.contains("vpn") ||
                    displayName.contains("vbox") || displayName.contains("virtual") || displayName.contains("wsl") || displayName.contains("vpn")) {
                    continue
                }
                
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
        // Ignore
    }
    return null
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



