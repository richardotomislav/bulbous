package com.rtapps.bulbous.network

/**
 * Android implementation of UdpSocketPool.
 * 
 * Manages a pool of UdpSocket instances to avoid the overhead
 * of creating and closing sockets for each command.
 */
actual class UdpSocketPool actual constructor() : BaseUdpSocketPool() {
    override fun createSocket(): UdpSocket {
        return UdpSocket()
    }
}



