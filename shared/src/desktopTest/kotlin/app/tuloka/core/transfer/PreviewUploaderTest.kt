package app.tuloka.core.transfer

import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.data.local.entity.FileEntity
import app.tuloka.data.repository.FileManifestPublisher
import app.tuloka.data.repository.SyncHarness
import app.tuloka.data.repository.TEST_CHAT
import app.tuloka.domain.model.BackupState
import app.tuloka.domain.model.FileCategory
import app.tuloka.testing.testDriveKeys
import app.tuloka.testing.unused
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class PreviewUploaderTest {

    private val harness = SyncHarness()
    private val database = harness.database
    private val telegram = harness.telegram
    private val workDir: File = Files.createTempDirectory("preview").toFile()
    private val thumbnail = File(workDir, "thumb.jpg").apply { writeText("jpeg") }

    @After
    fun tearDown() {
        harness.close()
        workDir.deleteRecursively()
    }

    @Test
    fun `replacing an apk swaps its icon and deletes the old one`() = runBlocking {
        insert("f1", "app.apk", "application/vnd.android.package-archive", icon = "old:500")

        uploader().attach("f1", TEST_CHAT, encrypt = false, thumbnail.absolutePath, "old:500")

        val icon = database.fileDao().byId("f1")?.iconFileId
        assertTrue(icon != null && icon != "old:500")
        assertTrue(500L in telegram.deletedMessages)
        assertTrue(10L in telegram.editedCaptions)
    }

    @Test
    fun `replacing a file keeps an icon that a copy still uses`() = runBlocking {
        insert("f1", "a.pdf", "application/pdf", icon = "old:500")
        insert("f2", "a (1).pdf", "application/pdf", icon = "old:500", messageId = 11)

        uploader().attach("f1", TEST_CHAT, encrypt = false, thumbnail.absolutePath, "old:500")

        assertNull(database.fileDao().byId("f1")?.iconFileId)
        assertEquals("old:500", database.fileDao().byId("f2")?.iconFileId)
        assertFalse(500L in telegram.deletedMessages)
    }

    @Test
    fun `plain non apk files get no separate icon`() = runBlocking {
        insert("f1", "a.pdf", "application/pdf", icon = null)

        uploader().attach("f1", TEST_CHAT, encrypt = false, thumbnail.absolutePath, null)

        assertNull(database.fileDao().byId("f1")?.iconFileId)
        assertTrue(telegram.uploads.isEmpty())
    }

    private fun uploader() = PreviewUploader(
        telegramClient = telegram,
        driveKeys = testDriveKeys(),
        streamCrypto = StreamCrypto(),
        thumbnailStore = unused(),
        storagePaths = harness.storagePaths,
        fileDao = database.fileDao(),
        thumbnailDao = database.thumbnailDao(),
        thumbnailMemoryCache = unused(),
        manifestPublisher = FileManifestPublisher(
            telegram, harness.codec, harness.folderPaths, database.filePartDao()
        )
    )

    private suspend fun insert(
        id: String,
        name: String,
        mimeType: String,
        icon: String?,
        messageId: Long = 10
    ) {
        database.fileDao().upsert(
            FileEntity(
                id = id,
                folderId = null,
                name = name,
                sizeBytes = 4,
                mimeType = mimeType,
                category = FileCategory.fromMimeType(mimeType),
                localPath = null,
                contentHash = null,
                chatId = TEST_CHAT,
                messageId = messageId,
                remoteFileId = "r$id",
                remoteUniqueId = "u$id",
                backupState = BackupState.BACKED_UP,
                iconFileId = icon,
                createdAt = 1,
                modifiedAt = 1,
                addedAt = 1
            )
        )
    }
}
