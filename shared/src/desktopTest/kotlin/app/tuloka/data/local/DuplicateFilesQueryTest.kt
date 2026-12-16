package app.tuloka.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.tuloka.data.local.database.TulokaDatabase
import app.tuloka.data.local.entity.FileEntity
import app.tuloka.domain.model.BackupState
import app.tuloka.domain.model.FileCategory
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class DuplicateFilesQueryTest {

    private val dbFile = File.createTempFile("tuloka-duplicates", ".db")
    private val database: TulokaDatabase = Room.databaseBuilder<TulokaDatabase>(name = dbFile.absolutePath)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    @Test
    fun `only live copies sharing a hash inside the drive are returned`() = runBlocking {
        val dao = database.fileDao()
        dao.upsert(file("a", hash = "h1", chatId = 1))
        dao.upsert(file("b", hash = "h1", chatId = 1))
        dao.upsert(file("c", hash = "h2", chatId = 1))
        dao.upsert(file("d", hash = "h1", chatId = 1, trashedAt = 5))
        dao.upsert(file("e", hash = "h1", chatId = 2))

        val duplicates = dao.observeDuplicateFiles(chatId = 1).first()

        assertEquals(listOf("a", "b"), duplicates.map { it.id })
    }

    private fun file(
        id: String,
        hash: String?,
        chatId: Long,
        trashedAt: Long? = null
    ) = FileEntity(
        id = id,
        folderId = null,
        name = "$id.bin",
        sizeBytes = 10,
        mimeType = "application/octet-stream",
        category = FileCategory.OTHER,
        localPath = null,
        contentHash = hash,
        chatId = chatId,
        messageId = 10,
        remoteFileId = "r$id",
        remoteUniqueId = "u$id",
        backupState = BackupState.BACKED_UP,
        isHidden = false,
        isArchived = false,
        isFavorite = false,
        isEncrypted = false,
        width = null,
        height = null,
        durationMs = null,
        trashedAt = trashedAt,
        createdAt = 1,
        modifiedAt = 1,
        addedAt = 1
    )
}