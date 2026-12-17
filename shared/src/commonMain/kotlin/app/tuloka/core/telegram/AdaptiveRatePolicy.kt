package app.tuloka.core.telegram

/**
 * Learns how fast this account tolerates message-creating calls.
 *
 * Starts at the known-safe [basePerMinute], grows by [GROWTH_PERCENT] after every
 * [cleanWindowMillis] spent without a rate limit, and halves immediately after one,
 * staying suppressed for a full clean window before growing again. The clock is
 * injected so the policy can be tested without waiting.
 */
class AdaptiveRatePolicy(
    val basePerMinute: Int = BASE_PER_MINUTE,
    private val maxPerMinute: Int = MAX_PER_MINUTE,
    private val minPerMinute: Int = MIN_PER_MINUTE,
    private val cleanWindowMillis: Long = CLEAN_WINDOW_MILLIS,
    private val growthPercent: Int = GROWTH_PERCENT,
    private val now: () -> Long = System::currentTimeMillis
) {

    var currentPerMinute: Int = basePerMinute
        private set

    private var growthAllowedAt: Long = now() + cleanWindowMillis

    fun recordSend() {
        val t = now()
        if (t >= growthAllowedAt && currentPerMinute < maxPerMinute) {
            val grown = maxOf(currentPerMinute + 1, currentPerMinute * growthPercent / 100)
            currentPerMinute = minOf(maxPerMinute, grown)
            growthAllowedAt = t + cleanWindowMillis
        }
    }

    fun recordRateLimit() {
        val t = now()
        currentPerMinute = maxOf(minPerMinute, currentPerMinute / 2)
        growthAllowedAt = t + cleanWindowMillis
    }

    companion object {
        const val BASE_PER_MINUTE = 20
        /**
         * Ceiling of the learned rate. The real-account probe sent 40 messages in ~6.6 s
         * (≈390/min burst) without a flood wait, so 120/min sustained keeps a wide margin.
         */
        const val MAX_PER_MINUTE = 120
        const val MIN_PER_MINUTE = 10
        const val GROWTH_PERCENT = 125
        const val CLEAN_WINDOW_MILLIS = 10 * 60 * 1000L
    }
}
