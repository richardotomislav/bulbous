package com.example.wiztroller.network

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
     */
    suspend fun send(address: String, port: Int, data: ByteArray)

    /**
     * Send a broadcast UDP datagram on all available network interfaces.
     * Critical for Windows multi-NIC support.
     */
    suspend fun broadcast(port: Int, data: ByteArray)

    /**
     * Wait for a UDP datagram with timeout.
     * Returns null if timeout expires before receiving data.
     */
    suspend fun receive(timeoutMs: Long): UdpPacket?

    /**
     * Close the socket and release resources.
     */
    fun close()
}
