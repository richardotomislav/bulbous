package com.example.wiztroller.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * Desktop/JVM actual implementation of UdpSocket.
 * Critical difference from Android: broadcasts on ALL network interfaces
 * to handle Windows multi-NIC configurations where 255.255.255.255 only
 * goes out on the default route.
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

    /**
     * Broadcast on every active network interface's broadcast address.
     * This is the key fix for Windows multi-NIC discovery failures:
     * on Windows, 255.255.255.255 only goes out the default route,
     * so bulbs on other subnets/adapters would never be found.
     */
    actual suspend fun broadcast(port: Int, data: ByteArray) {
        withContext(Dispatchers.IO) {
            val broadcastAddresses = mutableSetOf<InetAddress>()

            // Collect broadcast addresses from all active network interfaces
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@withContext
            for (networkInterface in interfaces.asSequence()) {
                if (!networkInterface.isUp || networkInterface.isLoopback) continue

                for (interfaceAddress in networkInterface.interfaceAddresses) {
                    val broadcast = interfaceAddress.broadcast ?: continue
                    broadcastAddresses.add(broadcast)
                }
            }

            // Also include the global broadcast as fallback
            broadcastAddresses.add(InetAddress.getByName("255.255.255.255"))

            // Send on each broadcast address
            for (broadcastAddr in broadcastAddresses) {
                try {
                    val packet = DatagramPacket(data, data.size, broadcastAddr, port)
                    socket.send(packet)
                } catch (e: Exception) {
                    // Some interfaces may fail (e.g., VPN adapters) — skip them
                    println("Broadcast failed on $broadcastAddr: ${e.message}")
                }
            }
        }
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
