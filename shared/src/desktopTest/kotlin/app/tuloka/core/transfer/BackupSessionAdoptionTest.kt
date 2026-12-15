package app.tuloka.core.transfer

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.tuloka.data.local.database.TulokaDatabase
import app.tuloka.data.local.entity.BackupSessionEntity
import app.tuloka.data.local.entity.TransferEntity
import app.tuloka.domain.model.BackupSessionStatus
import app.tuloka.domain.model.BackupTrigger
import app.tuloka.domain.model.TransferState
import app.tuloka.domain.model.TransferType
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupSessionAdoptionTest {

    private val dbFile = File.createTempFile("tuloka-session", ".db")
    private val database: TulokaDatabase = Room.databaseBuilder<TulokaDatabase>(name = dbFile.absolutePath)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
    private val transfers = database.transferDao()
    private val backups = database.backupDao()
    private val tracker = CountingBackupSessionTracker(transfers, backups)

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    @Test
    fun `uploads already queued for the scanned files count toward the new session`() = runBlocking {
        backups.upsertSession(session(totalFiles = 3))
        queue("earlier", fileId = "a", state = TransferState.RUNNING)
        queue("held", fileId = "b", state = TransferState.PAUSED)
        queue("new", fileId = "c", state = TransferState.QUEUED, sessionId = SESSION)

        transfers.adoptIntoSession(listOf("a", "b"), SESSION)
        tracker.refresh(SESSION)

        assertEquals(SESSION, transfers.byId("earlier")!!.backupSessionId)
        assertNull(transfers.byId("held")!!.backupSessionId)
        val refreshed = backups.sessionById(SESSION)!!
        assertEquals(2, refreshed.totalFiles)
        assertEquals(BackupSessionStatus.RUNNING, refreshed.status)

        transfers.setCompleted("earlier", 5)
        tracker.refresh(SESSION)
        assertEquals(1, backups.sessionById(SESSION)!!.completedFiles)
    }

    @Test
    fun `a session that queued nothing is closed instead of showing a stuck count`() = runBlocking {
        backups.upsertSession(session(totalFiles = 27))

        tracker.refresh(SESSION)

        assertEquals(BackupSessionStatus.CANCELLED, backups.sessionById(SESSION)!!.status)
    }

    private fun session(totalFiles: Int) = BackupSessionEntity(
        id = SESSION,
        trigger = BackupTrigger.MANUAL,
        status = BackupSessionStatus.RUNNING,
        totalFiles = totalFiles,
        startedAt = 1
    )

    private suspend fun queue(
        id: String,
        fileId: String,
        state: TransferState,
        sessionId: String? = null
    ) {
        transfers.upsert(
            TransferEntity(
                id = id,
                type = TransferType.BACKUP,
                fileId = fileId,
                displayName = id,
                localPath = null,
                chatId = null,
                messageId = null,
                remoteFileId = null,
                sizeBytes = 1,
                state = state,
                backupSessionId = sessionId,
                createdAt = 1,
                updatedAt = 1
            )
        )
    }

    private companion object {
        const val SESSION = "session"
    }
}
