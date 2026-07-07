package com.rtapps.bulbous.network

import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizError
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
    private val log = AppLogger("App", false)
    private val socket = DatagramSocket().apply {
        broadcast = true
        reuseAddress = true
    }
    private var isClosed = false

    // Reused receive buffer: sockets are pooled and used by one caller at a time, so a
    // per-socket buffer is safe and avoids a fresh 4KB allocation per receive() during scans.
    private val receiveBuffer = ByteArray(WizConstants.UDP_BUFFER_SIZE)

    companion object {
        private const val BROADCAST_CACHE_TTL_MS = 60_000L

        // NIC enumeration is expensive on Windows and discovery calls broadcast()
        // back-to-back; cache the resolved broadcast addresses briefly.
        // Single volatile pair so a reader can never observe a fresh timestamp with a
        // stale address set.
        @Volatile
        private var broadcastCache: Pair<Set<InetAddress>, Long>? = null

        private fun resolveBroadcastAddresses(): Set<InetAddress> {
            val now = System.currentTimeMillis()
            broadcastCache?.let { (addresses, timestamp) ->
                if (now - timestamp < BROADCAST_CACHE_TTL_MS && addresses.isNotEmpty()) {
                    return addresses
                }
            }
            val addresses = mutableSetOf<InetAddress>()
            val interfaces = NetworkInterface.getNetworkInterfaces()
            if (interfaces != null) {
                for (networkInterface in interfaces.asSequence()) {
                    if (!networkInterface.isUp || networkInterface.isLoopback) continue
                    for (interfaceAddress in networkInterface.interfaceAddresses) {
                        val broadcast = interfaceAddress.broadcast ?: continue
                        addresses.add(broadcast)
                    }
                }
            }
            addresses.add(InetAddress.getByName("255.255.255.255"))
            broadcastCache = addresses to now
            return addresses
        }
    }

    actual suspend fun send(address: String, port: Int, data: ByteArray): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                if (isClosed) {
                    return@withContext Result.failure(WizError.NetworkError("Socket is closed"))
                }
                
                val packet = DatagramPacket(
                    data, data.size,
                    InetAddress.getByName(address), port
                )
                socket.send(packet)
                log.d("UdpSocket", "Sent ${data.size} bytes to $address:$port")
                Result.success(Unit)
            } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                log.w("UdpSocket", "Failed to send to $address:$port: ${e.message}")
                Result.failure(WizError.NetworkError("Failed to send to $address:$port: ${e.message}", e))
            }
        }
    }

    /**
     * Broadcast on every active network interface's broadcast address.
     * This is the key fix for Windows multi-NIC discovery failures:
     * on Windows, 255.255.255.255 only goes out the default route,
     * so bulbs on other subnets/adapters would never be found.
     */
    actual suspend fun broadcast(port: Int, data: ByteArray): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                if (isClosed) {
                    return@withContext Result.failure(WizError.NetworkError("Socket is closed"))
                }
                
                val broadcastAddresses = resolveBroadcastAddresses()

                // Send on each broadcast address
                for (broadcastAddr in broadcastAddresses) {
                    try {
                        val packet = DatagramPacket(data, data.size, broadcastAddr, port)
                        socket.send(packet)
                        log.d("UdpSocket", "Broadcast ${data.size} bytes to ${broadcastAddr.hostAddress}:$port")
                    } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                        // Some interfaces may fail (e.g., VPN adapters) — skip them
                        log.w("UdpSocket", "Broadcast failed on $broadcastAddr: ${e.message}")
                    }
                }
                
                Result.success(Unit)
            } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                log.w("UdpSocket", "Failed to broadcast: ${e.message}")
                Result.failure(WizError.NetworkError("Failed to broadcast: ${e.message}", e))
            }
        }
    }

    actual suspend fun receive(timeoutMs: Long): Result<UdpPacket?> {
        return withContext(Dispatchers.IO) {
            try {
                if (isClosed) {
                    return@withContext Result.success(null)
                }
                
                socket.soTimeout = timeoutMs.toInt()
                val packet = DatagramPacket(receiveBuffer, receiveBuffer.size)
                socket.receive(packet)
                
                val result = UdpPacket(
                    address = packet.address.hostAddress ?: "",
                    port = packet.port,
                    data = packet.data.copyOf(packet.length)
                )
                
                log.d("UdpSocket", "Received ${result.data.size} bytes from ${result.address}:${result.port}")
                Result.success(result)
            } catch (e: java.net.SocketTimeoutException) {
                Result.success(null)
            } catch (e: java.net.SocketException) {
                if (isClosed) {
                    Result.success(null) // Socket was closed
                } else {
                    log.w("UdpSocket", "Socket error while receiving: ${e.message}")
                    Result.failure(WizError.NetworkError("Socket error while receiving: ${e.message}", e))
                }
            } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                log.w("UdpSocket", "Failed to receive: ${e.message}")
                Result.failure(WizError.NetworkError("Failed to receive: ${e.message}", e))
            }
        }
    }

    actual fun close() {
        if (!isClosed) {
            socket.close()
            isClosed = true
            log.d("UdpSocket", "Socket closed")
        }
    }

    actual fun isClosed(): Boolean {
        return isClosed
    }

    actual fun setTimeout(timeoutMs: Int): Result<Unit> {
        return try {
            if (isClosed) {
                Result.failure(WizError.NetworkError("Socket is closed"))
            } else {
                socket.soTimeout = timeoutMs
                Result.success(Unit)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            log.w("UdpSocket", "Failed to set timeout: ${e.message}")
            Result.failure(WizError.NetworkError("Failed to set timeout: ${e.message}", e))
        }
    }
}



