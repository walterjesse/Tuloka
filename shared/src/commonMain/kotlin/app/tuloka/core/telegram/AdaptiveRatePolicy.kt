package app.tuloka.core.telegram

/**
 * Learns how fast this account tolerates message-creating calls.
 *
 * Starts at the known-safe [basePerMinute], grows by [stepPerMinute] after every
 * [cleanWindowMillis] spent without a rate limit, and halves immediately after one,
 * staying suppressed for a full clean window before growing again. The clock is
 * injected so the policy can be tested without waiting.
 */
class AdaptiveRatePolicy(
    val basePerMinute: Int = BASE_PER_MINUTE,
    private val maxPerMinute: Int = MAX_PER_MINUTE,
    private val minPerMinute: Int = MIN_PER_MINUTE,
    private val cleanWindowMillis: Long = CLEAN_WINDOW_MILLIS,
    private val stepPerMinute: Int = STEP_PER_MINUTE,
    private val now: () -> Long = System::currentTimeMillis
) {

    var currentPerMinute: Int = basePerMinute
        private set

    private var growthAllowedAt: Long = now() + cleanWindowMillis

    fun recordSend() {
        val t = now()
        if (t >= growthAllowedAt && currentPerMinute < maxPerMinute) {
            currentPerMinute = minOf(maxPerMinute, currentPerMinute + stepPerMinute)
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
        const val MAX_PER_MINUTE = 40
        const val MIN_PER_MINUTE = 10
        const val STEP_PER_MINUTE = 2
        const val CLEAN_WINDOW_MILLIS = 10 * 60 * 1000L
    }
}
