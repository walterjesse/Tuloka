package app.tuloka.domain.repository

import app.tuloka.core.common.AppResult
import app.tuloka.domain.model.TransferProgress
import app.tuloka.domain.model.TransferTask
import app.tuloka.domain.model.TransferSection
import kotlinx.coroutines.flow.Flow

interface TransferRepository {

    /** Bounded, because a backup can queue tens of thousands of transfers. */
    fun observeSection(
        section: TransferSection,
        limit: Int,
        chatId: Long? = null
    ): Flow<List<TransferTask>>

    fun observeSectionCount(section: TransferSection, chatId: Long? = null): Flow<Int>

    fun observeActiveCount(chatId: Long? = null): Flow<Int>

    fun observeActiveProgress(chatId: Long? = null): Flow<TransferProgress>

    /** Bytes per second summed over running transfers, for a queue-wide estimate. */
    fun observeActiveSpeed(chatId: Long? = null): Flow<Long>

    fun observeActiveForFile(fileId: String): Flow<TransferTask?>

    fun observeActiveDownloads(): Flow<List<TransferTask>>

    suspend fun enqueueUpload(fileId: String, priority: Int = 0): AppResult<String>

    suspend fun enqueuePendingUploads(): AppResult<Int>

    /**
     * Checks are answered once per run and rows written in batches, so a large scan avoids a round
     * trip per file.
     */
    suspend fun enqueueBackupBatch(fileIds: List<String>, sessionId: String): AppResult<Int>

    suspend fun enqueueDownload(fileId: String, priority: Int = 0): AppResult<String>

    suspend fun pause(id: String)

    suspend fun resume(id: String)

    suspend fun cancel(id: String)

    suspend fun cancelForFiles(fileIds: List<String>)

    suspend fun retry(id: String)

    suspend fun retryFailed(chatId: Long? = null)

    suspend fun pauseAll(chatId: Long? = null)

    suspend fun resumeAll(chatId: Long? = null)

    suspend fun cancelAll(chatId: Long? = null)

    suspend fun clearFinished(chatId: Long? = null)

    suspend fun recoverOrphanedTransfers()

    suspend fun requeueRunningBackups()

    suspend fun cancelWaitingBackups(chatId: Long, matches: (path: String, sizeBytes: Long) -> Boolean)
}
