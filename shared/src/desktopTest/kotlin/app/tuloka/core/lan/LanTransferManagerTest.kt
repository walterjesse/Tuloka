package app.tuloka.core.lan

import java.net.DatagramSocket
import java.net.ServerSocket
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanTransferManagerTest {

    private class BytesSource(
        override val name: String,
        private val data: ByteArray
    ) : LanSourceFile {
        override val sizeBytes: Long = data.size.toLong()
        override fun openStream() = data.inputStream()
    }

    @Test
    fun `a send through one manager lands on another`() = runBlocking {
        val dir = Files.createTempDirectory("tuloka-lan-mgr").toFile()
        val tcpPort = ServerSocket(0).use { it.localPort }
        val udpPort = DatagramSocket(0).use { it.localPort }

        val recvScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val sendScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val receiver = LanTransferManager("recv", "Receiver", recvScope, tcpPort, udpPort)
        receiver.receiveTargetResolver = { LanReceiveTarget(dir) }
        receiver.startReceiving()
        delay(400)

        val sender = LanTransferManager("send", "Sender", sendScope, tcpPort, udpPort)
        val peer = LanPeer("recv", "Receiver", "127.0.0.1", tcpPort)
        val pin = receiver.pin.value ?: error("receiver has no pin")
        val payload = "hello over lan".encodeToByteArray()

        val sendResult = sender.send(peer, pin, listOf(BytesSource("greeting.txt", payload)))
        val receiveResult = withTimeoutOrNull(10_000) {
            receiver.lastReceiveResult.first { it != null }
        }

        receiver.stopReceiving()
        recvScope.cancel()
        sendScope.cancel()
        dir.deleteRecursively()

        assertTrue("send failed: $sendResult", sendResult is LanSendResult.Sent)
        val received = receiveResult as? LanReceiveResult.Received
        assertTrue("receive did not complete: $receiveResult", received != null)
        assertEquals(1, received!!.files)
        assertEquals(payload.size.toLong(), received.bytes)
    }
}