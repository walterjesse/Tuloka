package app.tuloka.core.lan

import java.net.DatagramSocket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanDiscoveryTest {

    private fun freeUdpPort(): Int = DatagramSocket(0).use { it.localPort }

    @Test
    fun `a responder is found by a probe on loopback`() = runBlocking {
        val port = freeUdpPort()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val responder = LanPresenceResponder("dev-1", "Test Device", tcpPort = 4321, udpPort = port)
        responder.start(scope)
        delay(300)
        val peers = LanDiscoverer().discover(
            timeoutMillis = 2_000,
            targets = listOf("127.0.0.1"),
            udpPort = port
        )
        responder.stop()
        scope.cancel()
        assertEquals(1, peers.size)
        val peer = peers[0]
        assertEquals("dev-1", peer.deviceId)
        assertEquals("Test Device", peer.deviceName)
        assertEquals("127.0.0.1", peer.host)
        assertEquals(4321, peer.tcpPort)
    }

    @Test
    fun `with no responder there are no peers`() = runBlocking {
        val port = freeUdpPort()
        val peers = LanDiscoverer().discover(
            timeoutMillis = 800,
            targets = listOf("127.0.0.1"),
            udpPort = port
        )
        assertTrue("expected no peers, got $peers", peers.isEmpty())
    }
}