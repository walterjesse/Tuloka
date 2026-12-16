package app.tuloka.data.repository

import app.tuloka.core.files.AppStoragePaths
import app.tuloka.core.media.ChannelPhotoPreparer
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.data.local.entity.StorageChannelEntity
import app.tuloka.domain.repository.ExclusionRepository
import app.tuloka.domain.repository.SyncRepository
import app.tuloka.testing.unused
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class LegacyBackupFoldersTest {

    private val harness = SyncHarness()
    private val channels = harness.database.storageChannelDao()

    @After
    fun tearDown() = harness.close()

    @Test
    fun `device folders are adopted by one drive and do not come back`() = runBlocking {
        harness.settings.update { it.copy(backupFolders = setOf("/photos")) }
        channels.upsert(StorageChannelEntity(chatId = 1, title = "A", addedAt = 1, lastOpenedAt = 1))
        channels.upsert(StorageChannelEntity(chatId = 2, title = "B", addedAt = 1, lastOpenedAt = 0))
        val repository = repository()

        assertEquals(setOf("/photos"), repository.backupFolders(1))
        repository.setBackupFolders(1, emptySet())

        assertEquals(emptySet<String>(), repository.backupFolders(1))
        assertEquals(emptySet<String>(), repository.backupFolders(2))
    }

    private fun repository() = ChannelRepositoryImpl(
        channelDao = channels,
        telegramClient = unused<TelegramClient>(),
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
