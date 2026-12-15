package app.tuloka.testing

import app.tuloka.core.crypto.DriveKeys
import app.tuloka.core.crypto.WrappedKeyRepository
import app.tuloka.data.local.dao.StorageChannelDao
import app.tuloka.data.local.entity.StorageChannelEntity
import app.tuloka.domain.repository.SettingsRepository

internal fun testDriveKeys(
    keys: WrappedKeyRepository = unused(),
    settings: SettingsRepository = unused(),
    channelDao: StorageChannelDao = sharedKeyChannels(emptySet())
): DriveKeys = DriveKeys(keys, channelDao, settings)

internal fun sharedKeyChannels(chatIds: Set<Long>): StorageChannelDao =
    object : StorageChannelDao by unused() {
        override suspend fun ownKeyChatIds(): List<Long> = emptyList()
        override suspend fun sharedKeyChatIds(): List<Long> = chatIds.toList()
        override suspend fun shareKeyWithUntouchedDrives() = Unit
        override suspend fun byId(chatId: Long): StorageChannelEntity? = null
    }
