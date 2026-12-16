package app.tuloka.core.telegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramMemberTest {

    @Test
    fun `invite expiry keeps Telegram's signed 32-bit limit`() {
        val now = 1_700_000_000L

        assertEquals(0, inviteExpirationDate(null, now))
        assertEquals(0, inviteExpirationDate(0, now))
        assertEquals(0, inviteExpirationDate(-3, now))
        assertEquals((now + 30 * 86_400L).toInt(), inviteExpirationDate(30, now))

        val clamped = inviteExpirationDate(100_000, now)
        assertTrue(clamped > 0)
        assertTrue(clamped.toLong() >= now)
        assertTrue(Int.MAX_VALUE.toLong() - clamped.toLong() < 86_400L)
    }
}
