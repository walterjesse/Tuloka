package app.tuloka.presentation.transfers

import app.tuloka.core.transfer.TransferFailureKind
import app.tuloka.domain.model.TransferTask

/** Failed rows that share a cause, and the ids to retry together. */
data class TransferFailureGroup(
    val kind: TransferFailureKind,
    val count: Int,
    val ids: List<String>
)

data class TransfersUiState(
    val active: List<TransferTask> = emptyList(),
    val paused: List<TransferTask> = emptyList(),
    val failed: List<TransferTask> = emptyList(),
    val failureGroups: List<TransferFailureGroup> = emptyList(),
    val completed: List<TransferTask> = emptyList(),
    val activeTotal: Int = 0,
    val pausedTotal: Int = 0,
    val failedTotal: Int = 0,
    val completedTotal: Int = 0,
    val loading: Boolean = true
)
