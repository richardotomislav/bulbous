package com.example.wiztroller

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.SocketException

actual class HttpLogServer actual constructor() {
    private var serverJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)
    private var serverSocket: ServerSocket? = null

    actual fun start(port: Int) {
        if (serverJob != null && serverJob?.isActive == true) return

        serverJob = scope.launch {
            try {
                serverSocket = ServerSocket(port)
                AppLogger().i("HttpLogServer", "Log server started on port $port. Accessible via http://<device-ip>:$port")
                
                while (isActive) {
                    val clientSocket = try {
                        serverSocket?.accept()
                    } catch (e: SocketException) {
                        null
                    } ?: break

                    launch {
                        try {
                            val reader = BufferedReader(InputStreamReader(clientSocket.getInputStream()))
                            val writer = PrintWriter(clientSocket.getOutputStream())

                            // Read request line (e.g., GET / HTTP/1.1)
                            val requestLine = reader.readLine()
                            
                            // Send HTTP response
                            val logs = AppLogger(false).getAllLogsForExport()
                            
                            writer.println("HTTP/1.1 200 OK")
                            writer.println("Content-Type: text/plain; charset=utf-8")
                            writer.println("Content-Length: ${logs.toByteArray().size}")
                            writer.println("Connection: close")
                            writer.println()
                            writer.print(logs)
                            writer.flush()

                            clientSocket.close()
                        } catch (e: Exception) {
                            AppLogger().e("HttpLogServer", "Error handling client connection: ${e.message}")
                        }
                    }
                }
            } catch (e: Exception) {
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
            // Ignore
        }
        serverSocket = null
    }
    
    private val isActive: Boolean get() = serverJob?.isActive == true
}
