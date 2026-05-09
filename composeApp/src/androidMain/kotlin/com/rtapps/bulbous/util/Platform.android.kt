package com.rtapps.bulbous.util

import com.rtapps.bulbous.MainActivity
import android.os.Build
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



