package com.rtapps.bulbous.network

/**
 * Thread-safe pool for managing UDP socket reuse.
 * 
 * This class manages a pool of UdpSocket instances to avoid the overhead
 * of creating and closing sockets for each command. Sockets are reused
 * when possible, and properly closed when no longer needed.
 */
expect class UdpSocketPool() {
    
    /**
     * Get a socket from the pool.
     * 
     * @return A UdpSocket instance from the pool
     */
    suspend fun getSocket(): UdpSocket
    
    /**
     * Return a socket to the pool.
     * 
     * @param socket The socket to return to the pool
     */
    suspend fun returnSocket(socket: UdpSocket)
    
    /**
     * Close all sockets in the pool and release resources.
     */
    fun closeAll()
    
    /**
     * Get the number of sockets currently in the pool.
     * 
     * @return Number of sockets in the pool
     */
    fun getPoolSize(): Int
    
    /**
     * Check if the pool is closed.
     * 
     * @return true if the pool is closed, false otherwise
     */
    fun isClosed(): Boolean
}



