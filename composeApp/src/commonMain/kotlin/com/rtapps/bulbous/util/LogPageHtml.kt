package com.rtapps.bulbous.util

/**
 * Shared HTML/CSS/JS page generation for the debug log-viewer server.
 * Both the Android and JVM actuals of [HttpLogServer] serve this same page over their
 * respective ServerSocket connections; only the socket/connection plumbing differs per platform.
 */
object LogPageHtml {

    /**
     * Renders the full log-viewer HTML page.
     *
     * @param logs the current in-memory/file log contents to embed in the page.
     */
    fun render(logs: String): String = """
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
                    <span class="status">&#9679; LIVE</span>
                    <button id="copyBtn" onclick="copyLogs()">COPY LOGS</button>
                </div>
            </div>
            <pre id="logContent">${escapeHtml(logs)}</pre>
        </body>
        </html>
    """.trimIndent()

    // Log lines can contain arbitrary text (bulb names, network payloads); escape so they
    // cannot break out of the <pre> block or inject markup into the served page.
    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
