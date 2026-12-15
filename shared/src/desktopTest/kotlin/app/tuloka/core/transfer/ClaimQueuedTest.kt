package app.tuloka.core.transfer

import app.tuloka.data.local.entity.TransferEntity
import app.tuloka.data.repository.SyncHarness
import app.tuloka.domain.model.TransferState
import app.tuloka.domain.model.TransferType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ClaimQueuedTest {

    @Test
    fun `claiming a stale row cannot restart a cancelled file`() = runBlocking {
        SyncHarness().use { harness ->
            val dao = harness.database.transferDao()
            dao.upsert(
                TransferEntity(
                    "cancelled", TransferType.DOWNLOAD, "id", "fixture", null, 1, null, "remote",
                    sizeBytes = 16, state = TransferState.QUEUED, createdAt = 1, updatedAt = 1
                )
            )
            val row = dao.nextQueuedOf(listOf(TransferType.DOWNLOAD), 1).single()
            dao.setState(row.id, TransferState.CANCELLED, 2)
            assertEquals(0, dao.claimQueued(row.id, 3))
            assertEquals(TransferState.CANCELLED, dao.byId(row.id)!!.state)
        }
    }
}
