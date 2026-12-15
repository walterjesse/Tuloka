package app.tuloka.core.transfer

import app.tuloka.core.common.SafeLog
import app.tuloka.core.crypto.SecureFileDeleter
import app.tuloka.data.local.dao.BackupDao
import app.tuloka.data.local.dao.FileDao
import app.tuloka.data.local.dao.ThumbnailDao
import app.tuloka.data.local.dao.TransferDao
import java.io.File

class MissingSourceCleaner(
    private val fileDao: FileDao,
    private val transferDao: TransferDao,
    private val backupDao: BackupDao,
    private val partUploader: PartUploader,
    private val thumbnailDao: ThumbnailDao,
    private val secureFileDeleter: SecureFileDeleter,
    private val backupSessionTracker: BackupSessionTracker
) {

    suspend fun sweep() {
        val missing = fileDao.unsentLocalCopies()
            .filter { isGone(File(it.localPath)) }
            .map { it.id }
        if (missing.isEmpty()) return
        SafeLog.w(TAG, "Removing ${missing.size} unsent files whose source is gone")
        purge(missing)
    }

    suspend fun purge(fileIds: List<String>) {
        val sessions = mutableSetOf<String>()
        fileIds.chunked(SQL_BATCH).forEach { chunk ->
            sessions += transferDao.sessionsForFiles(chunk)
            for (id in chunk) {
                thumbnailDao.byFileId(id)?.let { thumb ->
                    secureFileDeleter.delete(File(thumb.path))
                    thumbnailDao.delete(id)
                }
            }
            chunk.forEach { partUploader.discardParts(it) }
            transferDao.deleteForFiles(chunk)
            backupDao.deleteRecordsForFiles(chunk)
            fileDao.deleteByIds(chunk)
        }
        sessions.forEach { backupSessionTracker.refresh(it) }
    }

    companion object {
        private const val TAG = "MissingSourceCleaner"
        private const val SQL_BATCH = 500

        fun isGone(source: File): Boolean =
            !source.exists() && source.parentFile?.exists() == true
    }
}
