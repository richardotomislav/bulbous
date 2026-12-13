package com.rtapps.bulbous.util

import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import java.net.Socket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class HttpLogServerTest {

    private fun startLoopbackServer(): HttpLogServer {
        val server = HttpLogServer()
        server.start(0)
        val deadline = System.currentTimeMillis() + 3000
        while (server.boundPort == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(10)
        }
        assertNotNull(server.boundPort, "server did not bind within timeout")
        return server
    }

    @Test
    fun `readRequestLineCapped reads normal HTTP request line`() {
        val input = ByteArrayInputStream("GET / HTTP/1.1\r\nHost: localhost\r\n\r\n".toByteArray(Charsets.UTF_8))
        assertEquals("GET / HTTP/1.1", HttpLogServer.readRequestLineCapped(input))
    }

    @Test
    fun `readRequestLineCapped stops at 4 KB cap without OOM`() {
        val oversized = "A".repeat(10_000).toByteArray(Charsets.UTF_8)
        val input = ByteArrayInputStream(oversized)
        val line = HttpLogServer.readRequestLineCapped(input, maxBytes = 4096)
        assertEquals(4096, line.length)
    }

    @Test
    fun `server binds loopback address on JVM, not 0_0_0_0`() {
        val server = startLoopbackServer()
        try {
            val addr = server.boundAddress
            assertNotNull(addr, "boundAddress must be set")
            assertTrue(addr.isLoopbackAddress, "expected loopback bind, got ${addr.hostAddress}")
        } finally {
            server.close()
        }
    }

    @Test
    fun `server writes valid UTF-8 with exact Content-Length for multi-byte logs`() {
        val marker = "Salón niño € café 1234"
        val logger = AppLogger("HttpLogServerTest", false)
        logger.enableMemoryLogging()
        logger.i("Test", marker)

        val server = startLoopbackServer()
        try {
            val port = server.boundPort!!
            Socket("127.0.0.1", port).use { socket ->
                socket.soTimeout = 3000
                socket.getOutputStream().write("GET / HTTP/1.1\r\nHost: localhost\r\n\r\n".toByteArray(Charsets.UTF_8))
                socket.getOutputStream().flush()
                val raw = socket.getInputStream().readBytes()

                val sep = "\r\n\r\n".toByteArray(Charsets.UTF_8)
                val sepIdx = findSequence(raw, sep)
                assertTrue(sepIdx > 0, "missing HTTP header/body separator")

                val headers = raw.copyOfRange(0, sepIdx).toString(Charsets.UTF_8)
                val bodyBytes = raw.copyOfRange(sepIdx + sep.size, raw.size)
                assertTrue(headers.startsWith("HTTP/1.1 200 OK"), "unexpected status line: $headers")

                val clMatch = Regex("""Content-Length:\s*(\d+)""", RegexOption.IGNORE_CASE).find(headers)
                assertNotNull(clMatch, "missing Content-Length header")
                assertEquals(clMatch.groupValues[1].toInt(), bodyBytes.size, "Content-Length must match UTF-8 byte count")

                val body = bodyBytes.toString(Charsets.UTF_8)
                assertTrue(body.contains(marker), "UTF-8 log marker missing or corrupted in response body")
            }
        } finally {
            server.close()
            runBlocking {
                MemoryLogStorage.clear()
                MemoryLogStorage.disable()
            }
        }
    }

    @Test
    fun `server handles oversized request line without newline cleanly`() {
        val server = startLoopbackServer()
        try {
            val port = server.boundPort!!
            Socket("127.0.0.1", port).use { socket ->
                socket.soTimeout = 3000
                socket.getOutputStream().write("A".repeat(20_000).toByteArray(Charsets.UTF_8))
                socket.getOutputStream().flush()
                val raw = socket.getInputStream().readBytes().toString(Charsets.UTF_8)
                assertTrue(raw.startsWith("HTTP/1.1 200 OK"), "server failed on oversized request line")
            }
        } finally {
            server.close()
        }
    }

    private fun findSequence(data: ByteArray, pattern: ByteArray): Int {
        outer@ for (i in 0..(data.size - pattern.size)) {
            for (j in pattern.indices) {
                if (data[i + j] != pattern[j]) continue@outer
            }
            return i
        }
        return -1
    }
}
