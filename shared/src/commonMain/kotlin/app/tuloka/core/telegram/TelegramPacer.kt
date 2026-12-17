package app.tuloka.core.telegram

import app.tuloka.core.common.SafeLog
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.milliseconds

/**
 * A flood wait applies to the whole account, so every message-creating call waits here,
 * not just the one that hit it.
 */
class TelegramPacer {

    private val policy = AdaptiveRatePolicy()

    /** Current learned rate; [AdaptiveRatePolicy.BASE_PER_MINUTE] is only the starting floor. */
    val currentRatePerMinute: Int
        get() = policy.currentPerMinute

    private val mutex = Mutex()
    private var tokens = BURST.toDouble()
    private var lastRefillAt = System.currentTimeMillis()

    @Volatile
    private var floodUntil = 0L

    val floodWaitSeconds: Int
        get() = ((floodUntil - System.currentTimeMillis()) / 1000L)
            .coerceAtLeast(0L)
            .toInt()

    suspend fun <T> paced(block: suspend () -> T): T {
        awaitClearance()
        return try {
            val result = block()
            policy.recordSend()
            result
        } catch (e: TelegramException) {
            if (e.isRateLimit) {
                policy.recordRateLimit()
                recordFloodWait(e.retryAfterSeconds ?: FALLBACK_SECONDS)
            }
            throw e
        }
    }

    private suspend fun awaitClearance() {
        while (true) {
            val remaining = floodUntil - System.currentTimeMillis()
            if (remaining > 0) {
                delay(remaining.milliseconds)
                continue
            }
            val wait = mutex.withLock { takeToken() }
            if (wait <= 0) return
            delay(wait.milliseconds)
        }
    }

    private fun takeToken(): Long {
        val now = System.currentTimeMillis()
        val elapsed = (now - lastRefillAt).coerceAtLeast(0)
        lastRefillAt = now
        val tokensPerMs = policy.currentPerMinute / 60_000.0
        tokens = (tokens + elapsed * tokensPerMs).coerceAtMost(BURST.toDouble())
        if (tokens >= 1.0) {
            tokens -= 1.0
            return 0
        }
        return ((1.0 - tokens) / tokensPerMs).toLong().coerceAtLeast(MIN_WAIT_MS)
    }

    private fun recordFloodWait(seconds: Int) {
        val until = System.currentTimeMillis() + (seconds + 1) * 1000L
        if (until > floodUntil) {
            floodUntil = until
            SafeLog.w(TAG, "Flood wait for ${seconds}s, holding every request")
        }
    }

    companion object {
        private const val TAG = "TelegramPacer"

        /**
         * Conservative starting and reference rate for the whole account. The live rate is
         * learned by [AdaptiveRatePolicy]; [MESSAGES_PER_MINUTE] stays the worst-case floor
         * that queue estimates use.
         */
        const val MESSAGES_PER_MINUTE = 20

        private const val BURST = 5
        private const val MIN_WAIT_MS = 50L
        private const val FALLBACK_SECONDS = 5
    }
}
