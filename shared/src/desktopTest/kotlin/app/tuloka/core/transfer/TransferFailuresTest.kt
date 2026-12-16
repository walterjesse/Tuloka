package app.tuloka.core.transfer

import org.junit.Assert.assertEquals
import org.junit.Test

class TransferFailuresTest {

    private val messages = namedErrorMessages()

    @Test
    fun `rate limits are recognised however telegram phrases them`() {
        assertEquals(
            TransferFailureKind.RATE_LIMIT,
            TransferFailures.classify("FLOOD_WAIT_30: retry after 30 seconds", messages)
        )
        assertEquals(
            TransferFailureKind.RATE_LIMIT,
            TransferFailures.classify("Too many requests", messages)
        )
    }

    @Test
    fun `localized rate limit messages are recognised too`() {
        assertEquals(
            TransferFailureKind.RATE_LIMIT,
            TransferFailures.classify(messages.rateLimited, messages)
        )
        assertEquals(
            TransferFailureKind.RATE_LIMIT,
            TransferFailures.classify(messages.rateLimitedFor(30), messages)
        )
    }

    @Test
    fun `files that left the disk are their own group`() {
        assertEquals(
            TransferFailureKind.MISSING_SOURCE,
            TransferFailures.classify(messages.localFileGone, messages)
        )
        assertEquals(
            TransferFailureKind.MISSING_SOURCE,
            TransferFailures.classify(messages.downloadedMissing, messages)
        )
    }

    @Test
    fun `damaged uploads are not lumped in with missing files`() {
        assertEquals(
            TransferFailureKind.DAMAGED,
            TransferFailures.classify(messages.uploadDamaged, messages)
        )
    }

    @Test
    fun `a full disk is recognised whatever size the message names`() {
        val stored = messages.destinationFull(120_000_000L)

        assertEquals(
            TransferFailureKind.NO_SPACE,
            TransferFailures.classify(stored, messages)
        )
    }

    @Test
    fun `anything unexpected falls back to other`() {
        assertEquals(TransferFailureKind.OTHER, TransferFailures.classify("Kaboom", messages))
        assertEquals(TransferFailureKind.OTHER, TransferFailures.classify(null, messages))
        assertEquals(TransferFailureKind.OTHER, TransferFailures.classify("   ", messages))
    }
}