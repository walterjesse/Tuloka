package app.tuloka.core.transfer

import app.tuloka.core.common.SafeLog
import app.tuloka.core.crypto.DriveKeys
import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.core.files.PartialDownload
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.core.telegram.TelegramDownloadEvent
import app.tuloka.data.local.dao.FilePartDao
import app.tuloka.data.local.entity.FilePartEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File
import app.tuloka.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.withContext

/**
 * The partly built file is kept between attempts, so a download resumes from the part it reached.
 */
class PartDownloader(
    private val telegramClient: TelegramClient,
    private val filePartDao: FilePartDao,
    private val streamCrypto: StreamCrypto,
    private val driveKeys: DriveKeys,
    private val dispatchers: DispatcherProvider
) {

    fun download(
        fileId: String,
        encrypted: Boolean,
        target: PartialDownload
    ): Flow<PartDownloadEvent> = flow {
        val parts = filePartDao.partsOf(fileId).sortedBy { it.partIndex }
        if (parts.isEmpty()) error("File has no parts on record")

        val resumeFrom = withContext(dispatchers.io) { resumePoint(target, parts) }
        var written = resumeFrom.second
        emit(PartDownloadEvent.Progress(written))

        for (part in parts.drop(resumeFrom.first)) {
            val remoteFileId = part.remoteFileId ?: error("Part ${part.partIndex + 1} is missing")
            var downloaded: String? = null
            telegramClient.downloadDocument(remoteFileId).collect { event ->
                when (event) {
                    is TelegramDownloadEvent.Progress ->
                        emit(PartDownloadEvent.Progress(written + event.transferredBytes.coerceAtMost(part.plainSize)))

                    is TelegramDownloadEvent.Completed -> downloaded = event.localPath
                }
            }

            val source = downloaded?.let(::File)?.takeIf { it.exists() }
                ?: error("Part ${part.partIndex + 1} did not download")

            emit(PartDownloadEvent.Joining(part.partIndex))
            withContext(dispatchers.io) {
                appendPart(source, target, encrypted, part.chatId)
                if (target.length() != written + part.plainSize) {
                    target.truncate(written)
                    error("Part ${part.partIndex + 1} was not written completely")
                }
            }
            runCatching { telegramClient.deleteLocalCopy(remoteFileId) }
                .onFailure { SafeLog.w(TAG, "Could not free part ${part.partIndex + 1}", it) }

            written += part.plainSize
            emit(PartDownloadEvent.Progress(written))
        }

        emit(PartDownloadEvent.Completed(target.token))
    }

    private fun appendPart(
        source: File,
        target: PartialDownload,
        encrypted: Boolean,
        chatId: Long?
    ) {
        target.append { output ->
            val buffered = output.buffered()
            if (encrypted) {
                val key = driveKeys.require(chatId)
                source.inputStream().buffered().use { input ->
                    streamCrypto.decryptStream(key, input, buffered)
                }
            } else {
                source.inputStream().buffered().use { input -> input.copyTo(buffered) }
            }
            buffered.flush()
        }
    }

    /** Only whole parts count: a half-written one cannot be trusted and is fetched again. */
    private fun resumePoint(target: PartialDownload, parts: List<FilePartEntity>): Pair<Int, Long> {
        val length = target.length()
        if (length == 0L) return 0 to 0L
        var covered = 0L
        var index = 0
        for (part in parts) {
            if (covered + part.plainSize > length) break
            covered += part.plainSize
            index++
        }
        if (covered != length) target.truncate(covered)
        return index to covered
    }

    private companion object {
        const val TAG = "PartDownloader"
    }
}
