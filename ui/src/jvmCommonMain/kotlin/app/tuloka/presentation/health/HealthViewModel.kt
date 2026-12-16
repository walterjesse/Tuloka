package app.tuloka.presentation.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tuloka.core.telegram.TelegramConnectionState
import app.tuloka.data.local.dao.FileDao
import app.tuloka.data.repository.ActiveChannel
import app.tuloka.domain.model.TransferSection
import app.tuloka.domain.model.duplicateGroupsOf
import app.tuloka.domain.repository.BackupRepository
import app.tuloka.domain.repository.FileRepository
import app.tuloka.domain.repository.TelegramAuthRepository
import app.tuloka.domain.repository.TransferRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class HealthUiState(
    val loading: Boolean = true,
    val connection: TelegramConnectionState = TelegramConnectionState.CONNECTING,
    val totalFiles: Int = 0,
    val backedUpFiles: Int = 0,
    val queuedFiles: Int = 0,
    val localOnlyFiles: Int = 0,
    val failedFiles: Int = 0,
    val remoteBytes: Long = 0,
    val activeTransfers: Int = 0,
    val failedTransfers: Int = 0,
    val duplicateGroups: Int = 0,
    val duplicateBytes: Long = 0,
    val lastBackupAt: Long? = null
)

/** One screen that answers "is my library healthy?" without visiting four other screens. */
@OptIn(ExperimentalCoroutinesApi::class)
class HealthViewModel(
    private val fileDao: FileDao,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val backupRepository: BackupRepository,
    private val telegramAuthRepository: TelegramAuthRepository,
    activeChannel: ActiveChannel
) : ViewModel() {

    val uiState: StateFlow<HealthUiState> = activeChannel.observe()
        .flatMapLatest { chatId ->
            val library = combine(
                fileDao.observeHomeAggregates(chatId),
                transferRepository.observeActiveCount(chatId),
                transferRepository.observeSectionCount(TransferSection.FAILED, chatId)
            ) { aggregates, activeTransfers, failedTransfers ->
                Triple(aggregates, activeTransfers, failedTransfers)
            }
            val issues = combine(
                fileRepository.observeDuplicateFiles(chatId).map(::duplicateGroupsOf),
                backupRepository.observeLastBackupAt(chatId),
                telegramAuthRepository.connectionState
            ) { duplicates, lastBackupAt, connection ->
                Triple(duplicates, lastBackupAt, connection)
            }
            combine(library, issues) { (aggregates, activeTransfers, failedTransfers), (duplicates, lastBackupAt, connection) ->
                HealthUiState(
                    loading = false,
                    connection = connection,
                    totalFiles = aggregates.total,
                    backedUpFiles = aggregates.backedUp,
                    queuedFiles = aggregates.queued,
                    localOnlyFiles = aggregates.localOnly,
                    failedFiles = aggregates.failed,
                    remoteBytes = aggregates.remoteBytes,
                    activeTransfers = activeTransfers,
                    failedTransfers = failedTransfers,
                    duplicateGroups = duplicates.size,
                    duplicateBytes = duplicates.sumOf { it.wastedBytes },
                    lastBackupAt = lastBackupAt
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HealthUiState())
}