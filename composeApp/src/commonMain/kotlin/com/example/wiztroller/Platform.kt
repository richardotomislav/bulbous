package com.example.wiztroller

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

/**
 * Get the local IP address of the device for subnet scanning.
 */
expect fun getLocalIpAddress(): String?