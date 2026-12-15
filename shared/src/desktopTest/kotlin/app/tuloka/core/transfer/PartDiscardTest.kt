package app.tuloka.core.transfer

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.core.telegram.TelegramException
import app.tuloka.data.local.database.TulokaDatabase
import app.tuloka.data.local.entity.FilePartEntity
import app.tuloka.data.remote.telegram.ManifestCodec
import app.tuloka.data.repository.CountingScheduler
import app.tuloka.testing.testDriveKeys
import app.tuloka.testing.unused
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PartDiscardTest {

    private val dbFile = File.createTempFile("tuloka-parts", ".db")
    private val database: TulokaDatabase = Room.databaseBuilder<TulokaDatabase>(name = dbFile.absolutePath)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
    private val scheduler = CountingScheduler()

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    @Test
    fun `parts that cannot be deleted now are queued for later`() = runBlocking {
        database.filePartDao().upsert(part(index = 0, messageId = 11))
        database.filePartDao().upsert(part(index = 1, messageId = 12))

        uploader(deleteFails = true).discardParts("file")

        val pending = database.pendingDeleteDao().oldest(10)
        assertEquals(listOf(11L, 12L), pending.map { it.messageId }.sorted())
        assertTrue(database.filePartDao().partsOf("file").isEmpty())
        assertEquals(1, scheduler.kicks)
    }

    @Test
    fun `deleted parts leave nothing queued`() = runBlocking {
        database.filePartDao().upsert(part(index = 0, messageId = 11))

        uploader(deleteFails = false).discardParts("file")

        assertTrue(database.pendingDeleteDao().oldest(10).isEmpty())
        assertTrue(database.filePartDao().partsOf("file").isEmpty())
        assertEquals(0, scheduler.kicks)
    }

    private fun uploader(deleteFails: Boolean) = PartUploader(
        storagePaths = unused(),
        telegramClient = object : TelegramClient by unused() {
            override suspend fun deleteMessages(chatId: Long, messageIds: List<Long>) {
                if (deleteFails) throw TelegramException(NETWORK_ERROR, "offline")
            }
        },
        filePartDao = database.filePartDao(),
        manifestCodec = ManifestCodec(StreamCrypto(), testDriveKeys()),
        streamCrypto = StreamCrypto(),
        driveKeys = testDriveKeys(),
        thumbnailStore = unused(),
        dispatchers = unused(),
        pendingDeleteDao = database.pendingDeleteDao(),
        publishScheduler = scheduler
    )

    private fun part(index: Int, messageId: Long) = FilePartEntity(
        fileId = "file",
        partIndex = index,
        chatId = CHAT,
        messageId = messageId,
        remoteFileId = "r$messageId",
        remoteUniqueId = "u$messageId",
        plainOffset = index * 10L,
        plainSize = 10,
        storedSize = 10,
        uploadedAt = 1
    )

    private companion object {
        const val CHAT = -100L
        const val NETWORK_ERROR = 500
    }
}
