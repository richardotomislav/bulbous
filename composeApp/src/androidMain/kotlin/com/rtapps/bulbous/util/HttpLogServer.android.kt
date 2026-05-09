package com.rtapps.bulbous.util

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
    private val connectionSemaphore = Semaphore(10)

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
                            
                            val html = """
                                <!DOCTYPE html>
                                <html>
                                <head>
                                    <title>WiZ Controller Logs</title>
                                    <meta charset="UTF-8">
                                    <style>
                                        body { 
                                            background-color: #121212; 
                                            color: #e0e0e0; 
                                            font-family: 'Consolas', 'Monaco', 'Courier New', monospace; 
                                            padding: 20px; 
                                            margin: 0;
                                            line-height: 1.5;
                                        }
                                        pre { 
                                            white-space: pre-wrap; 
                                            word-wrap: break-word; 
                                        }
                                        .header {
                                            position: sticky;
                                            top: 0;
                                            background-color: #1f1f1f;
                                            padding: 10px 20px;
                                            margin: -20px -20px 20px -20px;
                                            border-bottom: 1.5px solid #333;
                                            display: flex;
                                            justify-content: space-between;
                                            align-items: center;
                                            box-shadow: 0 4px 6px rgba(0,0,0,0.3);
                                            z-index: 100;
                                        }
                                        .status { color: #4CAF50; font-size: 0.8em; margin-right: 10px; }
                                        .controls { display: flex; align-items: center; }
                                        button {
                                            background-color: #333;
                                            color: #fff;
                                            border: none;
                                            padding: 6px 12px;
                                            border-radius: 4px;
                                            cursor: pointer;
                                            font-family: inherit;
                                            font-size: 0.8em;
                                            transition: background-color 0.2s;
                                        }
                                        button:hover { background-color: #444; }
                                        button:active { background-color: #555; }
                                        #copyBtn.success { background-color: #4CAF50; }
                                    </style>
                                    <script>
                                        // Refresh every 1 second
                                        let refreshTimer = setTimeout(() => {
                                            location.reload();
                                        }, 1000);
                                        
                                        // Auto-scroll to bottom
                                        window.onload = () => {
                                            if (!window.location.hash) {
                                                window.scrollTo(0, document.body.scrollHeight);
                                            }
                                        };

                                        function copyLogs() {
                                            const logs = document.querySelector('pre').innerText;
                                            navigator.clipboard.writeText(logs).then(() => {
                                                const btn = document.getElementById('copyBtn');
                                                btn.innerText = 'COPIED!';
                                                btn.classList.add('success');
                                                setTimeout(() => {
                                                    btn.innerText = 'COPY LOGS';
                                                    btn.classList.remove('success');
                                                }, 2000);
                                            });
                                        }
                                    </script>
                                </head>
                                <body>
                                    <div class="header">
                                        <span>WiZ Controller Logs</span>
                                        <div class="controls">
                                            <span class="status">â— LIVE</span>
                                            <button id="copyBtn" onclick="copyLogs()">COPY LOGS</button>
                                        </div>
                                    </div>
                                    <pre id="logContent">$logs</pre>
                                </body>
                                </html>
                            """.trimIndent()
                            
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
                            try { clientSocket.close() } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e}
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
            // Ignore
        }
        serverSocket = null
    }
    
    private val isActive: Boolean get() = serverJob?.isActive == true

    actual fun close() {
        stop()
        scope.cancel()
    }
}



