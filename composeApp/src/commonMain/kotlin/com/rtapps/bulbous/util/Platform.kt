package com.rtapps.bulbous.util

interface Platform {
    val name: String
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



