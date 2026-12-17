package app.tuloka.core.lan

import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Live progress of one send or receive. */
data class LanTransferProgress(
    val sending: Boolean,
    val fileIndex: Int,
    val bytesDone: Long,
    val totalBytes: Long
)

/**
 * Drives LAN sends and receives for one device. The platform layer owns the lifecycle [scope] and
 * sets [receiveTargetResolver] so the person here can choose where incoming files land; returning
 * null declines. Results surface through the state flows for the UI to turn into localised text.
 */
class LanTransferManager(
    private val deviceId: String,
    private val deviceName: String,
    private val scope: CoroutineScope,
    private val tcpPort: Int = LanProtocol.DEFAULT_TCP_PORT,
    private val udpPort: Int = LanProtocol.DEFAULT_UDP_PORT,
    private val engine: LanTransferEngine = LanTransferEngine()
) {

    private val crypto = LanCrypto()

    private val _receiving = MutableStateFlow(false)
    val receiving: StateFlow<Boolean> = _receiving.asStateFlow()

    private val _pin = MutableStateFlow<String?>(null)
    val pin: StateFlow<String?> = _pin.asStateFlow()

    private val _progress = MutableStateFlow<LanTransferProgress?>(null)
    val progress: StateFlow<LanTransferProgress?> = _progress.asStateFlow()

    private val _lastReceive = MutableStateFlow<LanReceiveResult?>(null)
    val lastReceiveResult: StateFlow<LanReceiveResult?> = _lastReceive.asStateFlow()

    /** Chosen by the UI; returning null declines an incoming transfer. */
    var receiveTargetResolver: (suspend (List<LanFileEntry>) -> LanReceiveTarget?)? = null

    private var responder: LanPresenceResponder? = null
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    fun startReceiving() {
        if (_receiving.value) return
        _lastReceive.value = null
        _pin.value = crypto.newPin()
        responder = LanPresenceResponder(deviceId, deviceName, tcpPort, udpPort)
            .also { it.start(scope) }
        _receiving.value = true
        acceptJob = scope.launch(Dispatchers.IO) { acceptLoop() }
    }

    fun stopReceiving() {
        _receiving.value = false
        _pin.value = null
        responder?.stop()
        responder = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
    }

    private suspend fun acceptLoop() = coroutineScope {
        val server = try {
            ServerSocket(tcpPort)
        } catch (e: Exception) {
            stopReceiving()
            return@coroutineScope
        }
        serverSocket = server
        try {
            while (isActive) {
                val socket = try {
                    server.accept()
                } catch (e: Exception) {
                    break
                }
                launch(Dispatchers.IO) { handle(socket) }
            }
        } finally {
            runCatching { server.close() }
            if (serverSocket === server) serverSocket = null
        }
    }

    private suspend fun handle(socket: Socket) {
        socket.use { s ->
            val activePin = _pin.value
            if (activePin == null) return@use
            val result = engine.receive(
                s.getInputStream(),
                s.getOutputStream(),
                activePin,
                deviceId,
                deviceName,
                { files -> receiveTargetResolver?.invoke(files) },
                onProgress = { index, done, total ->
                    _progress.value = LanTransferProgress(false, index, done, total)
                }
            )
            _progress.value = null
            _lastReceive.value = result
        }
    }

    suspend fun discoverPeers(): List<LanPeer> =
        LanDiscoverer().discover(timeoutMillis = DISCOVER_TIMEOUT_MS, udpPort = udpPort)

    suspend fun send(peer: LanPeer, pin: String, files: List<LanSourceFile>): LanSendResult {
        val result = try {
            withContext(Dispatchers.IO) {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(peer.host, peer.tcpPort), CONNECT_TIMEOUT_MS)
                    engine.send(
                        socket.getInputStream(),
                        socket.getOutputStream(),
                        pin,
                        files,
                        onProgress = { index, done, total ->
                            _progress.value = LanTransferProgress(true, index, done, total)
                        }
                    )
                }
            }
        } catch (e: Exception) {
            _progress.value = null
            LanSendResult.Failed(e.message ?: e::class.simpleName ?: "connection failed")
        }
        _progress.value = null
        return result
    }

    private companion object {
        const val DISCOVER_TIMEOUT_MS = 3_000L
        const val CONNECT_TIMEOUT_MS = 5_000
    }
}