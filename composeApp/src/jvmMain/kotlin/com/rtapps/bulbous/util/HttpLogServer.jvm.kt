package com.rtapps.bulbous.util

import com.rtapps.bulbous.model.WizConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException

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

            while (attempts < maxAttempts) {
                try {
                    val ss = ServerSocket(currentPort, 50, InetAddress.getLoopbackAddress())
                    serverSocket = ss
                    val actualPort = ss.localPort
                    AppLogger().i("HttpLogServer", "Log server started on port $actualPort. Accessible via http://localhost:$actualPort")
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
                                clientSocket.soTimeout = CLIENT_SO_TIMEOUT_MS
                                readRequestLineCapped(clientSocket.getInputStream())

                                val logs = AppLogger("App", false).getAllLogsForExport()
                                val html = LogPageHtml.render(logs)
                                val bodyBytes = html.toByteArray(Charsets.UTF_8)
                                val headerBytes = (
                                    "HTTP/1.1 200 OK\r\n" +
                                        "Content-Type: text/html; charset=utf-8\r\n" +
                                        "Content-Length: ${bodyBytes.size}\r\n" +
                                        "Connection: close\r\n\r\n"
                                    ).toByteArray(Charsets.UTF_8)

                                val out = clientSocket.getOutputStream()
                                out.write(headerBytes)
                                out.write(bodyBytes)
                                out.flush()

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

    internal val boundAddress: InetAddress? get() = serverSocket?.inetAddress
    internal val boundPort: Int? get() = serverSocket?.localPort

    actual fun close() {
        stop()
        scope.cancel()
    }

    companion object {
        private const val CLIENT_SO_TIMEOUT_MS = 5000
        private const val MAX_REQUEST_LINE_BYTES = 4096

        internal fun readRequestLineCapped(
            input: InputStream,
            maxBytes: Int = MAX_REQUEST_LINE_BYTES
        ): String {
            val out = ByteArrayOutputStream(minOf(256, maxBytes))
            var count = 0
            while (count < maxBytes) {
                val b = input.read()
                if (b == -1 || b == '\n'.code) break
                if (b != '\r'.code) out.write(b)
                count++
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}


