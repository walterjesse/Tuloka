package app.tuloka.core.telegram

import it.tdlight.jni.TdApi
import kotlinx.coroutines.delay

/**
 * Empirically measures how fast this Telegram account can create messages before Telegram
 * pushes back. Sends a short burst of tiny text notes into Saved Messages (no pacing),
 * stops at the first rate-limit error, deletes everything it sent, and reports.
 *
 * Only reachable from the desktop `--rate-test` entry point; never runs automatically.
 */
class RateProbe(private val client: DesktopTelegramClient) {

    suspend fun run(
        maxMessages: Int = DEFAULT_MAX_MESSAGES,
        spacingMillis: Long = DEFAULT_SPACING_MS
    ): Report {
        val startedAt = System.currentTimeMillis()
        val sentAt = mutableListOf<Long>()
        val sentIds = mutableListOf<Long>()
        var floodSeconds: Int? = null
        var error: String? = null
        try {
            for (index in 1..maxMessages) {
                val content = TdApi.InputMessageText().apply {
                    text = TdApi.FormattedText("$PROBE_TAG $index", emptyArray())
                }
                val message = client.sendUnpaced(SAVED_MESSAGES_CHAT_ID, content)
                sentAt.add(System.currentTimeMillis())
                sentIds.add(message.id)
                if (index < maxMessages) delay(spacingMillis)
            }
        } catch (e: TelegramException) {
            if (e.isRateLimit) floodSeconds = e.retryAfterSeconds ?: FALLBACK_SECONDS
            else error = e.message
        } catch (e: Exception) {
            error = e.message ?: e::class.simpleName
        } finally {
            runCatching { client.deleteUnpaced(SAVED_MESSAGES_CHAT_ID, sentIds) }
        }
        val elapsedMillis = System.currentTimeMillis() - startedAt
        val perMinute = if (sentAt.size >= 2) {
            val spanMillis = (sentAt.last() - sentAt.first()).coerceAtLeast(1L)
            (sentAt.size - 1) * 60_000.0 / spanMillis
        } else {
            null
        }
        return Report(
            sent = sentAt.size,
            elapsedMillis = elapsedMillis,
            floodSeconds = floodSeconds,
            error = error,
            perMinute = perMinute
        )
    }

    data class Report(
        val sent: Int,
        val elapsedMillis: Long,
        val floodSeconds: Int?,
        val error: String?,
        val perMinute: Double?
    )

    private companion object {
        /** TDLib's long-standing id for the Saved Messages chat. */
        const val SAVED_MESSAGES_CHAT_ID = 777000L
        const val DEFAULT_MAX_MESSAGES = 40
        const val DEFAULT_SPACING_MS = 150L
        const val FALLBACK_SECONDS = 30
        const val PROBE_TAG = "Tuloka-rate-probe"
    }
}
