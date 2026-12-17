package app.tuloka.presentation.lan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tuloka.core.lan.LanFileEntry
import app.tuloka.core.lan.LanPeer
import app.tuloka.core.lan.LanProtocol
import app.tuloka.core.lan.LanReceiveResult
import app.tuloka.core.lan.LanReceiveTarget
import app.tuloka.core.lan.LanSendResult
import app.tuloka.core.lan.LanSourceFile
import app.tuloka.core.lan.LanTransferManager
import app.tuloka.core.lan.LanTransferProgress
import app.tuloka.presentation.platform.LanSourceResolver
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LanTab { SEND, RECEIVE }

enum class LanNoticeKind {
    SEND_SENT,
    SEND_REJECTED,
    SEND_WRONG_PIN,
    SEND_FAILED,
    SEND_NO_FILES,
    RECEIVE_SAVED,
    RECEIVE_WRONG_PIN,
    RECEIVE_CHECKSUM,
    RECEIVE_FAILED
}

data class LanNotice(
    val kind: LanNoticeKind,
    val count: Int = 0,
    val detail: String = ""
)

data class LanIncoming(
    val files: List<LanFileEntry>,
    val totalBytes: Long
)

/**
 * UI state for nearby transfer. Wraps [LanTransferManager], feeds it the files the person picks,
 * and mediates the "where should these land?" prompt on the receiving side.
 */
class LanViewModel(
    private val manager: LanTransferManager,
    private val sourceResolver: LanSourceResolver
) : ViewModel() {

    val receiving: StateFlow<Boolean> = manager.receiving
    val pin: StateFlow<String?> = manager.pin
    val progress: StateFlow<LanTransferProgress?> = manager.progress

    private val _tab = MutableStateFlow(LanTab.SEND)
    val tab: StateFlow<LanTab> = _tab.asStateFlow()

    private val _discovering = MutableStateFlow(false)
    val discovering: StateFlow<Boolean> = _discovering.asStateFlow()

    private val _peers = MutableStateFlow<List<LanPeer>>(emptyList())
    val peers: StateFlow<List<LanPeer>> = _peers.asStateFlow()

    private val _selectedPeer = MutableStateFlow<LanPeer?>(null)
    val selectedPeer: StateFlow<LanPeer?> = _selectedPeer.asStateFlow()

    private val _files = MutableStateFlow<List<LanFileEntry>>(emptyList())
    val files: StateFlow<List<LanFileEntry>> = _files.asStateFlow()
    private var pickedSources: List<LanSourceFile> = emptyList()

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    private val _incoming = MutableStateFlow<LanIncoming?>(null)
    val incoming: StateFlow<LanIncoming?> = _incoming.asStateFlow()

    private val _notice = MutableStateFlow<LanNotice?>(null)
    val notice: StateFlow<LanNotice?> = _notice.asStateFlow()

    private val pendingTarget = AtomicReference<CompletableDeferred<LanReceiveTarget?>?>(null)
    private var discoveryJob: Job? = null

    init {
        manager.receiveTargetResolver = { files ->
            val deferred = CompletableDeferred<LanReceiveTarget?>()
            pendingTarget.set(deferred)
            _notice.value = null
            _incoming.value = LanIncoming(files, files.sumOf { it.sizeBytes })
            try {
                deferred.await()
            } finally {
                pendingTarget.compareAndSet(deferred, null)
            }
        }
        viewModelScope.launch {
            manager.lastReceiveResult.filterNotNull().collect { result ->
                _incoming.value = null
                _notice.value = when (result) {
                    is LanReceiveResult.Received -> LanNotice(
                        LanNoticeKind.RECEIVE_SAVED,
                        count = result.files,
                        detail = result.directory.absolutePath
                    )

                    LanReceiveResult.Declined -> null
                    LanReceiveResult.WrongPin -> LanNotice(LanNoticeKind.RECEIVE_WRONG_PIN)
                    is LanReceiveResult.Failed -> if (
                        result.message.contains("checksum", ignoreCase = true)
                    ) {
                        LanNotice(LanNoticeKind.RECEIVE_CHECKSUM)
                    } else {
                        LanNotice(LanNoticeKind.RECEIVE_FAILED, detail = result.message)
                    }
                }
            }
        }
    }

    fun open(initialTab: LanTab) {
        _notice.value = null
        selectTab(initialTab)
    }

    fun selectTab(tab: LanTab) {
        _tab.value = tab
        if (tab == LanTab.RECEIVE) {
            startReceiving()
        } else {
            stopReceiving()
            if (_peers.value.isEmpty() && !_discovering.value) discover()
        }
    }

    fun startReceiving() {
        if (manager.receiving.value) return
        _notice.value = null
        manager.startReceiving()
    }

    fun stopReceiving() {
        manager.stopReceiving()
        _incoming.value = null
        pendingTarget.getAndSet(null)?.complete(null)
    }

    fun discover() {
        if (_discovering.value) return
        _discovering.value = true
        discoveryJob = viewModelScope.launch {
            val found = runCatching { manager.discoverPeers() }.getOrDefault(emptyList())
            _peers.value = found
            val current = _selectedPeer.value
            if (current != null && current.deviceId != MANUAL_PEER_ID &&
                found.none { it.deviceId == current.deviceId }
            ) {
                _selectedPeer.value = null
            }
            _discovering.value = false
        }
    }

    fun selectPeer(peer: LanPeer) {
        _selectedPeer.value = peer
        _notice.value = null
    }

    /** Accepts an IP address or host, optionally with :port. Returns true when usable. */
    fun useManualAddress(raw: String): Boolean {
        val (host, port) = parseAddress(raw) ?: return false
        _selectedPeer.value = LanPeer(MANUAL_PEER_ID, host, host, port)
        _notice.value = null
        return true
    }

    fun pickFiles(references: List<String>) {
        if (references.isEmpty()) return
        viewModelScope.launch {
            _notice.value = null
            val resolved = runCatching {
                withContext(Dispatchers.IO) { sourceResolver.resolve(references) }
            }.getOrDefault(emptyList())
            if (resolved.isEmpty()) {
                _notice.value = LanNotice(LanNoticeKind.SEND_NO_FILES)
                return@launch
            }
            pickedSources = resolved
            _files.value = resolved.map { LanFileEntry(it.name, it.sizeBytes) }
        }
    }

    fun send(pin: String) {
        val peer = _selectedPeer.value ?: return
        val sources = pickedSources
        if (sources.isEmpty() || _sending.value || pin.length != LanProtocol.PIN_DIGITS) return
        viewModelScope.launch {
            _sending.value = true
            _notice.value = null
            val result = manager.send(peer, pin, sources)
            _sending.value = false
            _notice.value = when (result) {
                is LanSendResult.Sent -> {
                    pickedSources = emptyList()
                    _files.value = emptyList()
                    LanNotice(LanNoticeKind.SEND_SENT, count = result.files)
                }

                is LanSendResult.Rejected -> LanNotice(LanNoticeKind.SEND_REJECTED)
                is LanSendResult.Failed -> {
                    val message = result.message.lowercase()
                    if (message.contains("pin") || message.contains("did not accept")) {
                        LanNotice(LanNoticeKind.SEND_WRONG_PIN)
                    } else {
                        LanNotice(LanNoticeKind.SEND_FAILED, detail = result.message)
                    }
                }
            }
        }
    }

    fun acceptIncoming(path: String) {
        _incoming.value = null
        pendingTarget.getAndSet(null)?.complete(LanReceiveTarget(File(path)))
    }

    fun declineIncoming() {
        _incoming.value = null
        pendingTarget.getAndSet(null)?.complete(null)
    }

    fun close() {
        discoveryJob?.cancel()
        _discovering.value = false
        stopReceiving()
        _notice.value = null
    }

    override fun onCleared() {
        manager.receiveTargetResolver = null
        manager.stopReceiving()
        super.onCleared()
    }

    private fun parseAddress(raw: String): Pair<String, Int>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val host: String
        val port: Int
        if (trimmed.contains(':')) {
            host = trimmed.substringBeforeLast(':').trim()
            port = trimmed.substringAfterLast(':').trim().toIntOrNull() ?: return null
        } else {
            host = trimmed
            port = LanProtocol.DEFAULT_TCP_PORT
        }
        if (host.isEmpty() || port !in 1..65535) return null
        return host to port
    }

    companion object {
        const val MANUAL_PEER_ID = "manual"
    }
}