package app.tuloka.core.telegram

import org.junit.Assert.assertEquals
import org.junit.Test

class AdaptiveRatePolicyTest {

    private var now = 0L

    private fun policy() = AdaptiveRatePolicy(now = { now })

    @Test
    fun `starts at the safe base rate`() {
        assertEquals(20, policy().currentPerMinute)
    }

    @Test
    fun `no growth before the first clean window`() {
        val p = policy()
        p.recordSend()
        assertEquals(20, p.currentPerMinute)
    }

    @Test
    fun `grows by a quarter after a clean window`() {
        val p = policy()
        now += 10 * 60 * 1000L + 1
        p.recordSend()
        assertEquals(25, p.currentPerMinute)
    }

    @Test
    fun `halves on a rate limit and stays suppressed for a clean window`() {
        val p = policy()
        now += 10 * 60 * 1000L + 1
        p.recordSend()
        assertEquals(25, p.currentPerMinute)
        p.recordRateLimit()
        assertEquals(12, p.currentPerMinute)
        p.recordSend()
        assertEquals(12, p.currentPerMinute)
        now += 10 * 60 * 1000L + 1
        p.recordSend()
        assertEquals(15, p.currentPerMinute)
    }

    @Test
    fun `caps at the maximum`() {
        val p = policy()
        repeat(50) {
            now += 10 * 60 * 1000L + 1
            p.recordSend()
        }
        assertEquals(120, p.currentPerMinute)
    }

    @Test
    fun `floors at the minimum`() {
        val p = policy()
        repeat(10) { p.recordRateLimit() }
        assertEquals(10, p.currentPerMinute)
    }
}
