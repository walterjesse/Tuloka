package app.tuloka.core.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueueEstimateTest {

    @Test
    fun `many small files are paced by telegram, not the connection`() {
        // 600 files of 1 KB: bandwidth says a second, the pacer says half an hour.
        val seconds = QueueEstimate.secondsRemaining(
            filesLeft = 600,
            bytesLeft = 600 * 1024L,
            bytesPerSecond = 5_000_000L
        )

        assertEquals(1_800L, seconds)
    }

    @Test
    fun `a few huge files are paced by the connection`() {
        val seconds = QueueEstimate.secondsRemaining(
            filesLeft = 3,
            bytesLeft = 3_000_000_000L,
            bytesPerSecond = 1_000_000L
        )

        assertEquals(3_000L, seconds)
    }

    @Test
    fun `a stalled connection still reports the pacer floor`() {
        val seconds = QueueEstimate.secondsRemaining(
            filesLeft = 10,
            bytesLeft = 10_000_000L,
            bytesPerSecond = 0L
        )

        assertEquals(30L, seconds)
    }

    @Test
    fun `an empty queue has no estimate`() {
        assertNull(QueueEstimate.secondsRemaining(filesLeft = 0, bytesLeft = 0L, bytesPerSecond = 0L))
    }
}