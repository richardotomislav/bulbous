package com.rtapps.bulbous.network

import com.rtapps.bulbous.model.WizError

/**
 * A received UDP datagram.
 */
data class UdpPacket(
    val address: String,
    val port: Int,
    val data: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false
        other as UdpPacket
        return address == other.address && port == other.port && data.contentEquals(other.data)
    }

    override fun hashCode(): Int {
        var result = address.hashCode()
        result = 31 * result + port
        result = 31 * result + data.contentHashCode()
        return result
    }
}

/**
 * Platform-agnostic UDP socket.
 * Implementations must be thread-safe and run I/O off the main thread.
 */
expect class UdpSocket() {
    /**
     * Send a UDP datagram to the given address and port.
     * Must be called from a coroutine on Dispatchers.IO.
     * 
     * @param address Target IP address
     * @param port Target port
     * @param data Data to send
     * @return Result indicating success or failure
     */
    suspend fun send(address: String, port: Int, data: ByteArray): Result<Unit>

    /**
     * Send a broadcast UDP datagram on all available network interfaces.
     * Critical for Windows multi-NIC support.
     * 
     * @param port Target port
     * @param data Data to send
     * @return Result indicating success or failure
     */
    suspend fun broadcast(port: Int, data: ByteArray): Result<Unit>

    /**
     * Wait for a UDP datagram with timeout.
     * Returns null if timeout expires before receiving data.
     * 
     * @param timeoutMs Timeout in milliseconds
     * @return Result containing the received packet or null if timeout expired
     */
    suspend fun receive(timeoutMs: Long): Result<UdpPacket?>

    /**
     * Close the socket and release resources.
     */
    fun close()

    /**
     * Check if the socket is closed.
     * 
     * @return true if the socket is closed, false otherwise
     */
    fun isClosed(): Boolean

    /**
     * Set the socket timeout.
     * 
     * @param timeoutMs Timeout in milliseconds
     * @return Result indicating success or failure
     */
    fun setTimeout(timeoutMs: Int): Result<Unit>
}



