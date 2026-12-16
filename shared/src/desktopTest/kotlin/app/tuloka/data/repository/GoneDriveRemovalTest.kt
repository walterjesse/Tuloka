package app.tuloka.data.repository

import app.tuloka.core.common.AppResult
import app.tuloka.core.files.AppStoragePaths
import app.tuloka.core.media.ChannelPhotoPreparer
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.core.telegram.TelegramException
import app.tuloka.data.local.entity.StorageChannelEntity
import app.tuloka.domain.repository.ExclusionRepository
import app.tuloka.domain.repository.SyncRepository
import app.tuloka.testing.unused
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoneDriveRemovalTest {

    private val harness = SyncHarness()
    private val channels = harness.database.storageChannelDao()
    private var exists: Boolean? = false

    @After
    fun tearDown() = harness.close()

    @Test
    fun `removing a drive whose channel was deleted in Telegram still removes it`() = runBlocking {
        channels.upsert(StorageChannelEntity(chatId = 1, title = "Tuloka", addedAt = 1, lastOpenedAt = 1))
        channels.upsert(StorageChannelEntity(chatId = 2, title = "Tuloka Teste", addedAt = 1, lastOpenedAt = 0))

        val result = repository().deleteRemotely(2)

        assertTrue(result is AppResult.Success)
        assertNull(channels.byId(2))
    }

    @Test
    fun `a drive that still exists keeps its entry when deleting fails`() = runBlocking {
        exists = true
        channels.upsert(StorageChannelEntity(chatId = 1, title = "Tuloka", addedAt = 1, lastOpenedAt = 1))
        channels.upsert(StorageChannelEntity(chatId = 2, title = "Tuloka Teste", addedAt = 1, lastOpenedAt = 0))

        val result = repository().deleteRemotely(2)

        assertTrue(result is AppResult.Failure)
        assertTrue(channels.byId(2) != null)
    }

    private fun repository() = ChannelRepositoryImpl(
        channelDao = channels,
        telegramClient = object : TelegramClient by unused() {
            override suspend fun deleteStorageChannel(chatId: Long) {
                throw TelegramException(400, "The chat can't be deleted")
            }

            override suspend fun chatExists(chatId: Long): Boolean? = exists
        },
        settingsRepository = harness.settings,
        syncRepository = unused<SyncRepository>(),
        channelOwnership = ChannelOwnership(
            harness.database.fileDao(),
            harness.database.folderDao(),
            harness.database.exclusionDao()
        ),
        exclusionRepository = unused<ExclusionRepository>(),
        photoPreparer = unused<ChannelPhotoPreparer>(),
        storagePaths = unused<AppStoragePaths>(),
        driveKeys = harness.driveKeys,
        lokaAccessDao = harness.database.lokaAccessDao()
    )
}
