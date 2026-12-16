package app.tuloka.presentation.transfers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tuloka.core.transfer.TransferFailureKind
import app.tuloka.domain.model.TransferTask
import app.tuloka.domain.model.TransferType
import app.tuloka.presentation.common.add
import app.tuloka.presentation.components.CollectionShortcuts
import app.tuloka.presentation.components.ConfirmDialog
import app.tuloka.presentation.components.EmptyState
import app.tuloka.presentation.components.FocusRingHost
import app.tuloka.presentation.components.IconTooltip
import app.tuloka.presentation.components.VerticalScrollbar
import app.tuloka.presentation.components.glass.GlassDropdownMenu
import app.tuloka.presentation.components.glass.GlassScaffold
import app.tuloka.presentation.components.glass.GlassToolbarItem
import app.tuloka.presentation.components.glass.GlassToolbarTitle
import app.tuloka.presentation.components.keyboardCollection
import app.tuloka.presentation.components.keyboardCollectionItem
import app.tuloka.presentation.components.liftedTopAppBarColors
import app.tuloka.presentation.components.rememberKeyboardCollection
import app.tuloka.presentation.components.rememberToolbarLift
import app.tuloka.presentation.transfers.components.TransferRow
import app.tuloka.presentation.transfers.components.section
import app.tuloka.resources.Res
import app.tuloka.resources.common_actions
import app.tuloka.resources.common_back
import app.tuloka.resources.common_clear
import app.tuloka.resources.common_pause
import app.tuloka.resources.common_resume
import app.tuloka.resources.common_retry
import app.tuloka.resources.transfers
import app.tuloka.resources.transfers_cancel
import app.tuloka.resources.transfers_cancel_transfers
import app.tuloka.resources.transfers_clear_finished
import app.tuloka.resources.transfers_clear_finished_transfers
import app.tuloka.resources.transfers_completed_canceled_entries_removed
import app.tuloka.resources.transfers_failed
import app.tuloka.resources.transfers_failed_downloads
import app.tuloka.resources.transfers_failed_transfers
import app.tuloka.resources.transfers_failed_uploads
import app.tuloka.resources.transfers_failure_damaged
import app.tuloka.resources.transfers_failure_missing_source
import app.tuloka.resources.transfers_failure_no_space
import app.tuloka.resources.transfers_failure_other
import app.tuloka.resources.transfers_failure_rate_limit
import app.tuloka.resources.transfers_retry_failed
import app.tuloka.resources.transfers_no_transfers
import app.tuloka.resources.transfers_pause
import app.tuloka.resources.transfers_queued_running_paused_failed
import app.tuloka.resources.transfers_resume
import app.tuloka.resources.transfers_section_active
import app.tuloka.resources.transfers_section_finished
import app.tuloka.resources.transfers_section_paused
import app.tuloka.resources.transfers_uploads_downloads_appear_here
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransfersScreen(
    onBack: () -> Unit,
    viewModel: TransfersViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmClearFinished by remember { mutableStateOf(false) }
    var confirmCancelAll by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    if (confirmClearFinished) {
        ConfirmDialog(
            title = stringResource(Res.string.transfers_clear_finished_transfers),
            message = stringResource(Res.string.transfers_completed_canceled_entries_removed),
            confirmLabel = stringResource(Res.string.common_clear),
            onConfirm = {
                confirmClearFinished = false
                viewModel.clearFinished()
            },
            onDismiss = { confirmClearFinished = false }
        )
    }

    if (confirmCancelAll) {
        ConfirmDialog(
            title = stringResource(Res.string.transfers_cancel_transfers),
            message = stringResource(Res.string.transfers_queued_running_paused_failed),
            confirmLabel = stringResource(Res.string.transfers_cancel),
            destructive = true,
            onConfirm = {
                confirmCancelAll = false
                viewModel.cancelAll()
            },
            onDismiss = { confirmCancelAll = false }
        )
    }

    val listState = rememberLazyListState()
    val lifted by rememberToolbarLift(listState)

    GlassScaffold(
        topBar = {
            TopAppBar(
                colors = liftedTopAppBarColors(lifted),
                title = {
                    GlassToolbarTitle { Text(stringResource(Res.string.transfers)) }
                },
                navigationIcon = {
                    GlassToolbarItem {
                        IconTooltip(label = stringResource(Res.string.common_back)) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(Res.string.common_back)
                                )
                            }
                        }
                    }
                },
                actions = {
                    GlassToolbarItem {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.active.isNotEmpty()) {
                                IconTooltip(label = stringResource(Res.string.transfers_pause)) {
                                    IconButton(onClick = viewModel::pauseAll) {
                                        Icon(
                                            Icons.Filled.Pause,
                                            contentDescription = stringResource(Res.string.transfers_pause)
                                        )
                                    }
                                }
                            } else if (state.paused.isNotEmpty()) {
                                IconTooltip(label = stringResource(Res.string.transfers_resume)) {
                                    IconButton(onClick = viewModel::resumeAll) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = stringResource(Res.string.transfers_resume)
                                        )
                                    }
                                }
                            }
                            IconTooltip(label = stringResource(Res.string.common_actions)) {
                                IconButton(onClick = { showMenu = true }) {
                                    Icon(
                                        Icons.Filled.MoreVert,
                                        contentDescription = stringResource(Res.string.common_actions)
                                    )
                                }
                            }
                            GlassDropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                FocusRingHost {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(Res.string.transfers_cancel)) },
                                        enabled = state.active.isNotEmpty() ||
                                                state.paused.isNotEmpty() ||
                                                state.failed.isNotEmpty(),
                                        onClick = {
                                            showMenu = false
                                            confirmCancelAll = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(Res.string.transfers_retry_failed)) },
                                        enabled = state.failedTotal > 0,
                                        onClick = {
                                            showMenu = false
                                            viewModel.retryAllFailed()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(Res.string.transfers_clear_finished)) },
                                        enabled = state.completed.isNotEmpty(),
                                        onClick = {
                                            showMenu = false
                                            confirmClearFinished = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        val isEmpty = state.active.isEmpty() && state.paused.isEmpty() &&
                state.failed.isEmpty() && state.completed.isEmpty()
        if (isEmpty && !state.loading) {
            EmptyState(
                icon = Icons.Outlined.SwapVert,
                title = stringResource(Res.string.transfers_no_transfers),
                description = stringResource(Res.string.transfers_uploads_downloads_appear_here),
                modifier = Modifier.padding(padding)
            )
            return@GlassScaffold
        }
        val activeTitle = stringResource(Res.string.transfers_section_active)
        val pausedTitle = stringResource(Res.string.transfers_section_paused)
        val finishedTitle = stringResource(Res.string.transfers_section_finished)
        val failedTitle = failedSectionTitle(state.failed)
        val rows = buildList {
            listOf(
                state.active to state.activeTotal,
                state.paused to state.pausedTotal,
                state.failed to state.failedTotal,
                state.completed to state.completedTotal
            ).forEach { (transfers, total) ->
                if (transfers.isEmpty()) return@forEach
                add(null)
                addAll(transfers)
                if (total > transfers.size) add(null)
            }
        }
        val keyboard = rememberKeyboardCollection(listState) { rows.getOrNull(it) != null }
        val shortcuts = CollectionShortcuts(
            onDelete = { index ->
                rows.getOrNull(index)
                    ?.takeIf { it !in state.completed }
                    ?.let { viewModel.cancel(it.id) }
            },
            onBack = onBack
        )
        val itemModifier: (TransferTask) -> Modifier = { transfer ->
            Modifier.keyboardCollectionItem(keyboard, rows.indexOf(transfer))
        }
        val actionsFocusable: (TransferTask) -> Boolean = { transfer ->
            keyboard.current == rows.indexOf(transfer)
        }
        Box {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .keyboardCollection(keyboard, rows.count { it != null }, shortcuts),
                contentPadding = padding.add(horizontal = 16.dp, top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                section("active", activeTitle, state.active, state.activeTotal) { transfer ->
                    TransferRow(
                        transfer = transfer,
                        primaryIcon = Icons.Filled.Pause,
                        primaryLabel = stringResource(Res.string.common_pause),
                        onPrimary = { viewModel.pause(transfer.id) },
                        onCancel = { viewModel.cancel(transfer.id) },
                        actionsFocusable = actionsFocusable(transfer),
                        modifier = itemModifier(transfer)
                    )
                }
                section("paused", pausedTitle, state.paused, state.pausedTotal) { transfer ->
                    TransferRow(
                        transfer = transfer,
                        primaryIcon = Icons.Filled.PlayArrow,
                        primaryLabel = stringResource(Res.string.common_resume),
                        onPrimary = { viewModel.resume(transfer.id) },
                        onCancel = { viewModel.cancel(transfer.id) },
                        actionsFocusable = actionsFocusable(transfer),
                        modifier = itemModifier(transfer)
                    )
                }
                section(
                    "failed",
                    failedTitle,
                    state.failed,
                    state.failedTotal,
                    summary = if (state.failureGroups.isNotEmpty()) {
                        { FailureGroups(state.failureGroups, viewModel::retryGroup) }
                    } else {
                        null
                    }
                ) { transfer ->
                    TransferRow(
                        transfer = transfer,
                        primaryIcon = Icons.Filled.Refresh,
                        primaryLabel = stringResource(Res.string.common_retry),
                        onPrimary = { viewModel.retry(transfer.id) },
                        onCancel = { viewModel.cancel(transfer.id) },
                        actionsFocusable = actionsFocusable(transfer),
                        modifier = itemModifier(transfer)
                    )
                }
                section("finished", finishedTitle, state.completed, state.completedTotal) { transfer ->
                    TransferRow(transfer = transfer, modifier = itemModifier(transfer))
                }
            }
            VerticalScrollbar(listState, PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FailureGroups(
    groups: List<TransferFailureGroup>,
    onRetry: (List<String>) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 6.dp)
    ) {
        groups.forEach { group ->
            AssistChip(
                onClick = { onRetry(group.ids) },
                label = { Text("${failureKindLabel(group.kind)} · ${group.count}") }
            )
        }
    }
}

@Composable
private fun failureKindLabel(kind: TransferFailureKind): String = stringResource(
    when (kind) {
        TransferFailureKind.RATE_LIMIT -> Res.string.transfers_failure_rate_limit
        TransferFailureKind.MISSING_SOURCE -> Res.string.transfers_failure_missing_source
        TransferFailureKind.DAMAGED -> Res.string.transfers_failure_damaged
        TransferFailureKind.NO_SPACE -> Res.string.transfers_failure_no_space
        TransferFailureKind.OTHER -> Res.string.transfers_failure_other
    }
)

@Composable
private fun failedSectionTitle(failed: List<TransferTask>): String {
    val uploads = failed.count {
        it.type == TransferType.UPLOAD || it.type == TransferType.BACKUP
    }
    return when {
        failed.isEmpty() -> stringResource(Res.string.transfers_failed)
        uploads == failed.size -> stringResource(Res.string.transfers_failed_uploads)
        uploads == 0 -> stringResource(Res.string.transfers_failed_downloads)
        else -> stringResource(Res.string.transfers_failed_transfers)
    }
}
