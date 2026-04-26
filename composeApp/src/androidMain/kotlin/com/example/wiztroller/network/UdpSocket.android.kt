package com.example.wiztroller.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Android actual implementation of UdpSocket.
 * Uses standard java.net.DatagramSocket with Dispatchers.IO enforcement.
 * On Android (single WiFi NIC), standard 255.255.255.255 broadcast is sufficient.
 * 
 * Note: Socket is not bound to a specific port. The OS assigns an ephemeral port
 * when the first send() is called, and responses are automatically routed to that port.
 */
actual class UdpSocket actual constructor() {
    private val socket = DatagramSocket().apply {
        broadcast = true
        reuseAddress = true
    }

    actual suspend fun send(address: String, port: Int, data: ByteArray) {
        withContext(Dispatchers.IO) {
            val packet = DatagramPacket(
                data, data.size,
                InetAddress.getByName(address), port
            )
            socket.send(packet)
        }
    }

    actual suspend fun broadcast(port: Int, data: ByteArray) {
        // On Android, single WiFi interface — broadcast to 255.255.255.255
        send("255.255.255.255", port, data)
    }

    actual suspend fun receive(timeoutMs: Long): UdpPacket? {
        return withContext(Dispatchers.IO) {
            try {
                socket.soTimeout = timeoutMs.toInt()
                val buffer = ByteArray(4096)
                val packet = DatagramPacket(buffer, buffer.size)
                socket.receive(packet)
                UdpPacket(
                    address = packet.address.hostAddress ?: "",
                    port = packet.port,
                    data = packet.data.copyOf(packet.length)
                )
            } catch (_: java.net.SocketTimeoutException) {
                null
            } catch (_: java.net.SocketException) {
                null // Socket was closed
            }
        }
    }

    actual fun close() {
        socket.close()
    }
}
