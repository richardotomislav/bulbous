package com.rtapps.bulbous.util

import com.rtapps.bulbous.model.WizConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.SocketException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.cancel

actual class HttpLogServer actual constructor() {
    private var serverJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var serverSocket: ServerSocket? = null
    private val connectionSemaphore = Semaphore(WizConstants.LOG_SERVER_MAX_CONNECTIONS)

    actual fun start(port: Int) {
        if (serverJob != null && serverJob?.isActive == true) return

        serverJob = scope.launch {
            var currentPort = port
            val maxAttempts = 10
            var attempts = 0

            while (attempts < maxAttempts && isActive) {
                try {
                    val ss = ServerSocket(currentPort)
                    serverSocket = ss
                    AppLogger().i("HttpLogServer", "Log server started on port $currentPort. Accessible via http://<device-ip>:$currentPort")
                    break
                } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                    attempts++
                    AppLogger().w("HttpLogServer", "Port $currentPort is busy, trying ${currentPort + 1}... (Attempt $attempts/$maxAttempts)")
                    currentPort++
                    if (attempts >= maxAttempts) {
                        AppLogger().e("HttpLogServer", "Could not find an available port for log server after $maxAttempts attempts.")
                        return@launch
                    }
                }
            }

            try {
                while (isActive) {
                    val clientSocket = try {
                        serverSocket?.accept()
                    } catch (e: SocketException) {
                        // Socket closed (stop() or a bind loss): leave the accept loop.
                        AppLogger().w("HttpLogServer", "accept failed: ${e.message}")
                        null
                    } ?: break

                    launch {
                        connectionSemaphore.withPermit {
                            try {
                                val reader = BufferedReader(InputStreamReader(clientSocket.getInputStream()))
                                val writer = PrintWriter(clientSocket.getOutputStream())

                                // Read request line (e.g., GET / HTTP/1.1)
                                val requestLine = reader.readLine()

                                // Send HTTP response
                                val logs = AppLogger("App", false).getAllLogsForExport()
                                val html = LogPageHtml.render(logs)

                                writer.println("HTTP/1.1 200 OK")
                                writer.println("Content-Type: text/html; charset=utf-8")
                                writer.println("Content-Length: ${html.toByteArray().size}")
                                writer.println("Connection: close")
                                writer.println()
                                writer.print(html)
                                writer.flush()

                                clientSocket.close()
                            } catch (e: Exception) {
                                if (e is kotlinx.coroutines.CancellationException) throw e
                                AppLogger().e("HttpLogServer", "Error handling client connection: ${e.message}")
                            } finally {
                                // Best-effort close: the response was already flushed.
                                try { clientSocket.close() } catch (e: Exception) {
                                    if (e is kotlinx.coroutines.CancellationException) throw e
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger().e("HttpLogServer", "Failed to start log server: ${e.message}")
            } finally {
                try {
                    serverSocket?.close()
                } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                    // Ignore
                }
                serverSocket = null
            }
        }
    }

    actual fun stop() {
        serverJob?.cancel()
        serverJob = null
        try {
            serverSocket?.close()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Socket we are disposing anyway; nothing to recover.
        }
        serverSocket = null
    }

    private val isActive: Boolean get() = serverJob?.isActive == true

    actual fun close() {
        stop()
        scope.cancel()
    }
}


