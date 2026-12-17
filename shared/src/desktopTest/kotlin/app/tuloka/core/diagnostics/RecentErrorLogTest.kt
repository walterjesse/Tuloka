package app.tuloka.core.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RecentErrorLogTest {

    @Before
    fun clearLog() {
        RecentErrorLog.clear()
    }

    @Test
    fun `snapshot is most recent first`() {
        RecentErrorLog.record("transfer", "first")
        RecentErrorLog.record("telegram", "second")
        val snapshot = RecentErrorLog.snapshot()
        assertEquals(2, snapshot.size)
        assertTrue(snapshot[0].contains("telegram: second"))
        assertTrue(snapshot[1].contains("transfer: first"))
    }

    @Test
    fun `log is capped and drops the oldest`() {
        repeat(60) { RecentErrorLog.record("test", "entry $it") }
        val snapshot = RecentErrorLog.snapshot()
        assertEquals(50, snapshot.size)
        assertTrue(snapshot[0].contains("entry 59"))
    }
}