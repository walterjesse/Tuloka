package app.tuloka.presentation.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import app.tuloka.core.telegram.TelegramConnectionState
import app.tuloka.presentation.common.Formatters
import app.tuloka.presentation.common.add
import app.tuloka.presentation.components.IconTooltip
import app.tuloka.presentation.components.LoadingState
import app.tuloka.presentation.components.VerticalScrollbar
import app.tuloka.presentation.components.glass.GlassScaffold
import app.tuloka.presentation.components.glass.GlassToolbarItem
import app.tuloka.presentation.components.glass.GlassToolbarTitle
import app.tuloka.presentation.components.liftedTopAppBarColors
import app.tuloka.presentation.components.rememberToolbarLift
import app.tuloka.presentation.platform.LocalAppVersion
import app.tuloka.presentation.platform.LocalTextClipboard
import app.tuloka.resources.Res
import app.tuloka.resources.common_back
import app.tuloka.resources.health
import app.tuloka.resources.health_active_transfers
import app.tuloka.resources.health_backed_up
import app.tuloka.resources.health_duplicate_groups
import app.tuloka.resources.health_failed_files
import app.tuloka.resources.health_failed_transfers
import app.tuloka.resources.health_files
import app.tuloka.resources.health_connection_state
import app.tuloka.resources.health_group_connection
import app.tuloka.resources.health_group_library
import app.tuloka.resources.health_group_transfers
import app.tuloka.resources.health_last_backup
import app.tuloka.resources.health_local_only
import app.tuloka.resources.health_never
import app.tuloka.resources.health_recovery_body
import app.tuloka.resources.health_recovery_title
import app.tuloka.resources.health_diagnostics
import app.tuloka.resources.health_diagnostics_copied
import app.tuloka.resources.health_diagnostics_copy
import app.tuloka.resources.health_diagnostics_hint
import app.tuloka.resources.health_remote_size
import app.tuloka.resources.health_duplicates_value
import app.tuloka.resources.health_waiting
import app.tuloka.resources.settings_state_connected
import app.tuloka.resources.settings_state_connecting
import app.tuloka.resources.settings_state_syncing
import app.tuloka.resources.settings_state_waiting_network
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthScreen(
    onBack: () -> Unit,
    viewModel: HealthViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val lifted by rememberToolbarLift(listState)

    GlassScaffold(
        topBar = {
            TopAppBar(
                colors = liftedTopAppBarColors(lifted),
                title = { GlassToolbarTitle { Text(stringResource(Res.string.health)) } },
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
                }
            )
        }
    ) { padding ->
        if (state.loading) {
            LoadingState(Modifier.padding(padding))
            return@GlassScaffold
        }
        Box {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = padding.add(horizontal = 16.dp, top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "connection") {
                    HealthGroup(
                        title = stringResource(Res.string.health_group_connection),
                        rows = listOf(
                            stringResource(Res.string.health_connection_state) to connectionLabel(state.connection)
                        )
                    )
                }
                item(key = "library") {
                    HealthGroup(
                        title = stringResource(Res.string.health_group_library),
                        rows = listOf(
                            stringResource(Res.string.health_files) to state.totalFiles.toString(),
                            stringResource(Res.string.health_backed_up) to state.backedUpFiles.toString(),
                            stringResource(Res.string.health_waiting) to state.queuedFiles.toString(),
                            stringResource(Res.string.health_local_only) to state.localOnlyFiles.toString(),
                            stringResource(Res.string.health_failed_files) to state.failedFiles.toString(),
                            stringResource(Res.string.health_remote_size) to Formatters.bytes(state.remoteBytes)
                        )
                    )
                }
                item(key = "transfers") {
                    HealthGroup(
                        title = stringResource(Res.string.health_group_transfers),
                        rows = listOf(
                            stringResource(Res.string.health_active_transfers) to
                                state.activeTransfers.toString(),
                            stringResource(Res.string.health_failed_transfers) to
                                state.failedTransfers.toString(),
                            stringResource(Res.string.health_duplicate_groups) to stringResource(
                                Res.string.health_duplicates_value,
                                state.duplicateGroups,
                                Formatters.bytes(state.duplicateBytes)
                            ),
                            stringResource(Res.string.health_last_backup) to
                                (state.lastBackupAt?.let(Formatters::dateTime)
                                    ?: stringResource(Res.string.health_never))
                        )
                    )
                }
                item(key = "recovery") {
                    RecoveryNotice()
                }
                item(key = "diagnostics") {
                    DiagnosticsCard(state)
                }
            }
            VerticalScrollbar(
                listState,
                PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding()
                )
            )
        }
    }
}

@Composable
private fun connectionLabel(connection: TelegramConnectionState): String = stringResource(
    when (connection) {
        TelegramConnectionState.READY -> Res.string.settings_state_connected
        TelegramConnectionState.UPDATING -> Res.string.settings_state_syncing
        TelegramConnectionState.CONNECTING -> Res.string.settings_state_connecting
        TelegramConnectionState.WAITING_FOR_NETWORK -> Res.string.settings_state_waiting_network
    }
)

@Composable
private fun RecoveryNotice() {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(top = 2.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = stringResource(Res.string.health_recovery_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.health_recovery_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
private fun DiagnosticsCard(state: HealthUiState) {
    val clipboard = LocalTextClipboard.current
    val version = LocalAppVersion.current
    val platform = remember { DiagnosticsText.platformName() }
    val connection = connectionLabel(state.connection)
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(3_000)
            copied = false
        }
    }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(Res.string.health_diagnostics),
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(Res.string.health_diagnostics_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val report = DiagnosticsText.build(version, platform, connection, state)
                    copied = clipboard.copy(report)
                }
            ) {
                Text(
                    stringResource(
                        if (copied) Res.string.health_diagnostics_copied
                        else Res.string.health_diagnostics_copy
                    )
                )
            }
        }
    }
}

@Composable
private fun HealthGroup(title: String, rows: List<Pair<String, String>>) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(vertical = 4.dp)) {
                rows.forEachIndexed { index, (label, value) ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
            }
        }
    }
}