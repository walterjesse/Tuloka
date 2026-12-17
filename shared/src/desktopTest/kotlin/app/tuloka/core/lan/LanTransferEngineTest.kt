package app.tuloka.core.lan

import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanTransferEngineTest {

    private val engine = LanTransferEngine()
    private val tempDirs = mutableListOf<File>()

    @After
    fun cleanUp() {
        tempDirs.forEach { it.deleteRecursively() }
        tempDirs.clear()
    }

    private fun tempDir(): File =
        Files.createTempDirectory("tuloka-lan").toFile().also { tempDirs += it }

    private class BytesSource(
        override val name: String,
        private val data: ByteArray
    ) : LanSourceFile {
        override val sizeBytes: Long = data.size.toLong()
        override fun openStream() = data.inputStream()
    }

    /** Runs a full send/receive pair over a loopback socket and returns both results. */
    private suspend fun transfer(
        sendPin: String,
        receivePin: String,
        sources: List<LanSourceFile>,
        resolve: suspend (List<LanFileEntry>) -> LanReceiveTarget?
    ): Pair<LanSendResult, LanReceiveResult> = coroutineScope {
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        val receive = async(Dispatchers.IO) {
            server.use { s ->
                s.accept().use { socket ->
                    engine.receive(
                        socket.getInputStream(),
                        socket.getOutputStream(),
                        receivePin,
                        "receiver-id",
                        "Receiver",
                        resolve
                    )
                }
            }
        }
        val send = withContext(Dispatchers.IO) {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(InetAddress.getLoopbackAddress(), server.localPort))
                engine.send(socket.getInputStream(), socket.getOutputStream(), sendPin, sources)
            }
        }
        val receiveResult = withTimeoutOrNull(TIMEOUT_MS) { receive.await() }
            ?: error("receive did not finish")
        send to receiveResult
    }

    @Test
    fun `files arrive intact with correct checksums`() = runBlocking {
        val dir = tempDir()
        val small = "hello tuloka".encodeToByteArray()
        val large = ByteArray(LanProtocol.CHUNK_SIZE + 4096) { (it % 251).toByte() }
        val (sendResult, receiveResult) = transfer(
            "123456", "123456",
            listOf(BytesSource("small.txt", small), BytesSource("large.bin", large)),
            { LanReceiveTarget(dir) }
        )
        assertTrue("send failed: $sendResult", sendResult is LanSendResult.Sent)
        val received = receiveResult as LanReceiveResult.Received
        assertEquals(2, received.files)
        assertEquals(small.size.toLong() + large.size.toLong(), received.bytes)
        assertArrayEquals(small, File(dir, "small.txt").readBytes())
        assertArrayEquals(large, File(dir, "large.bin").readBytes())
    }

    @Test
    fun `an empty file is created`() = runBlocking {
        val dir = tempDir()
        transfer("123456", "123456", listOf(BytesSource("empty.txt", ByteArray(0)))) {
            LanReceiveTarget(dir)
        }
        val f = File(dir, "empty.txt")
        assertTrue("empty file should exist", f.exists())
        assertEquals(0L, f.length())
    }

    @Test
    fun `a wrong pin is rejected on both sides`() = runBlocking {
        val dir = tempDir()
        val (sendResult, receiveResult) = transfer(
            "111111", "222222",
            listOf(BytesSource("a.txt", "data".encodeToByteArray())),
            { LanReceiveTarget(dir) }
        )
        assertEquals(LanReceiveResult.WrongPin::class, receiveResult::class)
        assertTrue("send should fail, got $sendResult", sendResult is LanSendResult.Failed)
        assertEquals(0, dir.listFiles()?.size)
    }

    @Test
    fun `a declined transfer is reported on both sides`() = runBlocking {
        val dir = tempDir()
        val (sendResult, receiveResult) = transfer(
            "123456", "123456",
            listOf(BytesSource("a.txt", "data".encodeToByteArray())),
            { null }
        )
        assertEquals(LanReceiveResult.Declined::class, receiveResult::class)
        assertEquals(LanSendResult.Rejected::class, sendResult::class)
    }

    @Test
    fun `a path traversal name cannot escape the target folder`() = runBlocking {
        val dir = tempDir()
        val payload = "escape attempt".encodeToByteArray()
        transfer(
            "123456", "123456",
            listOf(BytesSource("../../escaped.txt", payload)),
            { LanReceiveTarget(dir) }
        )
        val landed = dir.listFiles()?.map { it.name }.orEmpty()
        assertTrue("expected a file inside the target, got $landed", landed.isNotEmpty())
        assertFalse("must not escape into the parent", File(dir.parentFile, "escaped.txt").exists())
        assertNotNull(landed.firstOrNull())
    }

    private companion object {
        const val TIMEOUT_MS = 30_000L
    }
}