package app.tuloka.core.lan

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A Tuloka device that answered a discovery probe on the local network. */
data class LanPeer(
    val deviceId: String,
    val deviceName: String,
    val host: String,
    val tcpPort: Int
)

object LanDiscovery {
    const val PROBE_TYPE = "tuloka-lan-probe"
    const val REPLY_TYPE = "tuloka-lan-reply"
    const val DEFAULT_TIMEOUT_MS = 2_500L
    const val BROADCAST_ADDRESS = "255.255.255.255"
}

@Serializable
data class LanDiscoveryProbe(
    val type: String = LanDiscovery.PROBE_TYPE,
    val version: Int = LanProtocol.VERSION
)

@Serializable
data class LanDiscoveryReply(
    val type: String = LanDiscovery.REPLY_TYPE,
    val version: Int = LanProtocol.VERSION,
    val deviceId: String,
    val deviceName: String,
    val tcpPort: Int
)

/**
 * Receiver half of discovery. Binds the UDP port and answers each version-matched probe with the
 * device's identity and the TCP port a sender should connect to.
 */
class LanPresenceResponder(
    private val deviceId: String,
    private val deviceName: String,
    private val tcpPort: Int = LanProtocol.DEFAULT_TCP_PORT,
    private val udpPort: Int = LanProtocol.DEFAULT_UDP_PORT
) {

    private val json = Json { ignoreUnknownKeys = true }
    private var job: kotlinx.coroutines.Job? = null

    fun start(scope: CoroutineScope) {
        stop()
        job = scope.launch(Dispatchers.IO) {
            runCatching {
                DatagramSocket(udpPort).use { socket ->
                    socket.soTimeout = 1_000
                    val buffer = ByteArray(512)
                    while (isActive) {
                        val packet = DatagramPacket(buffer, buffer.size)
                        try {
                            socket.receive(packet)
                        } catch (e: SocketTimeoutException) {
                            continue
                        }
                        answer(socket, packet)
                    }
                }
            }
        }
    }

    private fun answer(socket: DatagramSocket, packet: DatagramPacket) {
        val text = String(packet.data, packet.offset, packet.length)
        val probe = runCatching { json.decodeFromString(LanDiscoveryProbe.serializer(), text) }.getOrNull()
        if (probe == null || probe.type != LanDiscovery.PROBE_TYPE || probe.version != LanProtocol.VERSION) return
        val reply = LanDiscoveryReply(deviceId = deviceId, deviceName = deviceName, tcpPort = tcpPort)
        val bytes = json.encodeToString(LanDiscoveryReply.serializer(), reply).encodeToByteArray()
        runCatching {
            socket.send(DatagramPacket(bytes, bytes.size, packet.address, packet.port))
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}

/**
 * Sender half of discovery. Broadcasts probes and collects replies until the timeout, so the user
 * can pick a device. Callers that already know the address skip this and connect directly.
 */
class LanDiscoverer {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun discover(
        timeoutMillis: Long = LanDiscovery.DEFAULT_TIMEOUT_MS,
        targets: List<String> = listOf(LanDiscovery.BROADCAST_ADDRESS),
        udpPort: Int = LanProtocol.DEFAULT_UDP_PORT
    ): List<LanPeer> = withContext(Dispatchers.IO) {
        val peers = LinkedHashMap<String, LanPeer>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = 250
                val probe = json.encodeToString(LanDiscoveryProbe.serializer(), LanDiscoveryProbe()).encodeToByteArray()
                val deadline = System.currentTimeMillis() + timeoutMillis
                while (System.currentTimeMillis() < deadline) {
                    for (target in targets) {
                        val address = runCatching { InetAddress.getByName(target) }.getOrNull() ?: continue
                        runCatching {
                            socket.send(DatagramPacket(probe, probe.size, address, udpPort))
                        }
                    }
                    collect(socket, peers)
                }
            }
        }
        peers.values.toList()
    }

    private fun collect(socket: DatagramSocket, peers: MutableMap<String, LanPeer>) {
        val buffer = ByteArray(2048)
        while (true) {
            val packet = DatagramPacket(buffer, buffer.size)
            try {
                socket.receive(packet)
            } catch (e: SocketTimeoutException) {
                break
            }
            val text = String(packet.data, packet.offset, packet.length)
            val reply = runCatching { json.decodeFromString(LanDiscoveryReply.serializer(), text) }.getOrNull()
            if (reply == null || reply.type != LanDiscovery.REPLY_TYPE || reply.version != LanProtocol.VERSION) continue
            val host = packet.address.hostAddress ?: continue
            peers[reply.deviceId] = LanPeer(reply.deviceId, reply.deviceName, host, reply.tcpPort)
        }
    }
}