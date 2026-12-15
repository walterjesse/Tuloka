package app.tuloka.desktop.publish

import app.tuloka.core.dispatchers.DispatcherProvider
import app.tuloka.core.publish.PublishOutboxDrainer
import app.tuloka.core.publish.PublishScheduler
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class DesktopPublishScheduler(
    private val drainer: PublishOutboxDrainer,
    dispatchers: DispatcherProvider
) : PublishScheduler {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val draining = AtomicBoolean(false)

    override fun kick() {
        if (!draining.compareAndSet(false, true)) return
        scope.launch {
            try {
                var attempts = 0
                while (!drainer.drain(isStopped = { false }) && attempts++ < MAX_ATTEMPTS) {
                    delay(RETRY_DELAY_SECONDS.seconds)
                }
            } finally {
                draining.set(false)
            }
        }
    }

    private companion object {
        const val RETRY_DELAY_SECONDS = 30
        const val MAX_ATTEMPTS = 10
    }
}
