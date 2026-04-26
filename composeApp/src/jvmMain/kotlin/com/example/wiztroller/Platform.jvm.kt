package com.example.wiztroller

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
        // Ignore
    }
    return null
}
