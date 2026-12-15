package app.tuloka.desktop.network

import app.tuloka.core.dispatchers.DispatcherProvider
import app.tuloka.core.network.NetworkMonitor
import app.tuloka.core.network.NetworkStatus
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class DesktopNetworkMonitor(dispatchers: DispatcherProvider) : NetworkMonitor {

    private val probe = MeteredProbe.forCurrentOs()

    private val state = MutableStateFlow(NetworkStatus.UNMETERED)

    val detectsMetered: Boolean = probe != null

    override val status: Flow<NetworkStatus> = state

    init {
        if (probe != null) {
            CoroutineScope(SupervisorJob() + dispatchers.io).launch {
                while (true) {
                    val metered = runCatching { probe.isMetered() }.getOrNull() == true
                    state.value = if (metered) NetworkStatus.METERED else NetworkStatus.UNMETERED
                    delay(POLL_SECONDS.seconds)
                }
            }
        }
    }

    override fun currentStatus(): NetworkStatus = state.value

    private companion object {
        const val POLL_SECONDS = 30
    }
}
