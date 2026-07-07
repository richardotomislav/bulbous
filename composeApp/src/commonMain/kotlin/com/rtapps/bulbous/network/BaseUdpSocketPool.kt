package com.rtapps.bulbous.network

import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.model.WizError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Common base implementation of UdpSocketPool.
 */
abstract class BaseUdpSocketPool {
    protected val poolScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    protected val logger = AppLogger("UdpSocketPool")
    protected val pool = ConcurrentLinkedQueue<UdpSocket>()
    protected val mutex = Mutex()
    protected val _isClosed = AtomicBoolean(false)
    protected var createdSockets = 0
    protected var reusedSockets = 0
    
    fun getPoolSize(): Int = pool.size
    fun isClosed(): Boolean = _isClosed.get()
    
    open suspend fun getSocket(): UdpSocket {
        mutex.withLock {
            if (_isClosed.get()) {
                val error = IllegalStateException("Socket pool is closed")
                logger.e("Pool", "Attempt to get socket from closed pool")
                throw error
            }

            val socket = pool.poll()
            if (socket != null) {
                reusedSockets++
                logger.d("Pool", "Reused socket", mapOf("reused" to reusedSockets, "created" to createdSockets))
                return socket
            }

            createdSockets++
            logger.d("Pool", "Created new socket", mapOf("reused" to reusedSockets, "created" to createdSockets))
        }
        // Socket creation is a blocking bind syscall — run it on IO and OUTSIDE the pool
        // mutex so concurrent callers aren't serialized behind it.
        return withContext(Dispatchers.IO) { createSocket() }
    }

    open suspend fun returnSocket(socket: UdpSocket) {
        mutex.withLock {
            if (_isClosed.get()) {
                socket.close()
                return
            }

            if (!socket.isClosed()) {
                pool.offer(socket)
                logger.d("Pool", "Returned socket to pool", mapOf("poolSize" to pool.size))
            } else {
                logger.w("Pool", "Attempt to return closed socket to pool")
            }
        }
    }

    open fun closeAll() {
        if (_isClosed.getAndSet(true)) return
        
        var closedCount = 0
        while (!pool.isEmpty()) {
            pool.poll()?.close()
            closedCount++
        }
        
        // Log the closure and cancel the scope
        logger.i("Pool", "Closed all sockets", mapOf("closed" to closedCount))
        poolScope.cancel()
    }
    
    protected abstract fun createSocket(): UdpSocket
    
    fun getStatistics(): Map<String, Any> {
        return mapOf(
            "poolSize" to pool.size,
            "createdSockets" to createdSockets,
            "reusedSockets" to reusedSockets,
            "isClosed" to _isClosed.get()
        )
    }
}



