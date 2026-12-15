package app.tuloka.core.media

import app.tuloka.core.crypto.DriveKeys
import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.data.local.dao.FilePartDao
import app.tuloka.domain.model.DriveFile

class MediaSourceFactory(
    private val telegramClient: TelegramClient,
    private val streamCrypto: StreamCrypto,
    private val driveKeys: DriveKeys,
    private val filePartDao: FilePartDao
) {

    suspend fun sourceFor(file: DriveFile): MediaByteSource? {
        val remoteFileId = file.remoteFileId ?: return null
        val stored = filePartDao.partsOf(file.id)
        val parts = stored.mapNotNull { part ->
            part.remoteFileId?.let { MediaPart(it, part.plainOffset, part.plainSize) }
        }
        if (parts.size != stored.size) return null
        return when {
            parts.isNotEmpty() -> sourceFor(remoteFileId, parts, file.isEncrypted, file.chatId)
            file.isEncrypted -> sourceFor(
                remoteFileId,
                listOf(MediaPart(remoteFileId, 0, file.sizeBytes)),
                encrypted = true,
                chatId = file.chatId
            )

            else -> sourceFor(remoteFileId, emptyList(), encrypted = false, chatId = file.chatId)
        }
    }

    fun sourceFor(
        remoteFileId: String,
        parts: List<MediaPart>,
        encrypted: Boolean,
        chatId: Long?
    ): MediaByteSource? {
        if (parts.isEmpty()) return TelegramMediaByteSource(telegramClient, remoteFileId)
        val key = if (encrypted) driveKeys.get(chatId) ?: return null else null
        return PartedMediaByteSource(
            telegramClient = telegramClient,
            streamCrypto = streamCrypto,
            parts = parts,
            encrypted = encrypted,
            contentKey = key
        )
    }
}
