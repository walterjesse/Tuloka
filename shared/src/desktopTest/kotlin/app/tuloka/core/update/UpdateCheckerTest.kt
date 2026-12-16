package app.tuloka.core.update

import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun findsNewerReleaseAtConfiguredEndpoint() = withRelease("""
        {
          "tag_name": "v1.2.0",
          "html_url": "https://example.test/releases/1.2.0",
          "body": "  Synced folders and Explorer menu  ",
          "draft": false,
          "prerelease": false
        }
    """.trimIndent()) { checker ->
        val release = checker.newerRelease().getOrThrow()

        assertEquals("1.2.0", release?.version)
        assertEquals("Synced folders and Explorer menu", release?.notes)
        assertEquals("https://example.test/releases/1.2.0", release?.pageUrl)
    }

    @Test
    fun ignoresCurrentVersion() = withRelease("""
        {
          "tag_name": "v1.1.0",
          "html_url": "https://example.test/releases/1.1.0",
          "draft": false,
          "prerelease": false
        }
    """.trimIndent()) { checker ->
        assertNull(checker.newerRelease().getOrThrow())
    }

    @Test
    fun comparesNumericSegmentsInsteadOfText() = withRelease("""
        {
          "tag_name": "v1.10.0",
          "html_url": "https://example.test/releases/1.10.0",
          "draft": false,
          "prerelease": false
        }
    """.trimIndent(), currentVersion = "1.9.0") { checker ->
        assertEquals("1.10.0", checker.newerRelease().getOrThrow()?.version)
    }

    @Test
    fun ignoresPrerelease() = withRelease("""
        {
          "tag_name": "v2.0.0",
          "html_url": "https://example.test/releases/2.0.0",
          "draft": false,
          "prerelease": true
        }
    """.trimIndent()) { checker ->
        assertNull(checker.newerRelease().getOrThrow())
    }

    private fun withRelease(
        responseBody: String,
        currentVersion: String = "1.1.0",
        block: suspend (UpdateChecker) -> Unit
    ) {
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        val worker = thread(isDaemon = true, name = "update-check-test-server") {
            runCatching {
                server.accept().use { socket ->
                    val reader = socket.getInputStream().bufferedReader()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    val body = responseBody.toByteArray(Charsets.UTF_8)
                    val headers = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: application/json; charset=utf-8\r\n")
                        append("Content-Length: ")
                        append(body.size)
                        append("\r\nConnection: close\r\n\r\n")
                    }
                    socket.getOutputStream().apply {
                        write(headers.toByteArray(Charsets.US_ASCII))
                        write(body)
                        flush()
                    }
                }
            }
        }
        try {
            runBlocking {
                block(
                    UpdateChecker(
                        currentVersion = currentVersion,
                        releasesUrl = "http://127.0.0.1:${server.localPort}/latest"
                    )
                )
            }
        } finally {
            server.close()
            worker.join(1_000)
        }
    }
}
