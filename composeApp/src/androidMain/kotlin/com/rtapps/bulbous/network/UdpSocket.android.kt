package com.rtapps.bulbous.network

import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.util.AppLogger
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
    private val log = AppLogger("App", false)
    private val socket = DatagramSocket().apply {
        broadcast = true
        reuseAddress = true
    }
    private var isClosed = false

    // Reused receive buffer: sockets are pooled and used by one caller at a time, so a
    // per-socket buffer is safe and avoids a fresh 4KB allocation per receive() during scans.
    private val receiveBuffer = ByteArray(WizConstants.UDP_BUFFER_SIZE)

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

    actual suspend fun broadcast(port: Int, data: ByteArray): Result<Unit> {
        // On Android, single WiFi interface — broadcast to 255.255.255.255
        return send("255.255.255.255", port, data)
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



