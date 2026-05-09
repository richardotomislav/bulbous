package com.rtapps.bulbous.util

/**
 * A simple local HTTP server to serve application logs.
 * Accessible via http://localhost:port (or the device IP on the network).
 */
expect class HttpLogServer() {
    /**
     * Starts the server on the specified port.
     * Runs in the background and does not block the calling thread.
     */
    fun start(port: Int = 8080)

    /**
     * Stops the server and releases the port.
     */
    fun stop()

    /**
     * Completely shuts down the server and its coroutine scope.
     */
    fun close()
}



