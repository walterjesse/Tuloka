package app.tuloka.presentation.settings.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tuloka.domain.repository.SyncFolderError
import app.tuloka.presentation.platform.LocalExplorerMenu
import app.tuloka.presentation.platform.LocalFolderPicker
import app.tuloka.presentation.platform.PickResult
import app.tuloka.presentation.settings.SettingsGroup
import app.tuloka.presentation.settings.SettingsSwitchRow
import app.tuloka.presentation.settings.SettingsUiState
import app.tuloka.presentation.settings.SettingsViewModel
import app.tuloka.resources.Res
import app.tuloka.resources.settings_explorer_subtitle
import app.tuloka.resources.settings_explorer_title
import app.tuloka.resources.settings_sync_choose
import app.tuloka.resources.settings_sync_enabled
import app.tuloka.resources.settings_sync_enabled_subtitle
import app.tuloka.resources.settings_sync_error_folder
import app.tuloka.resources.settings_sync_error_offline
import app.tuloka.resources.settings_sync_error_remote
import app.tuloka.resources.settings_sync_hint
import app.tuloka.resources.settings_sync_last
import app.tuloka.resources.settings_sync_never
import app.tuloka.resources.settings_sync_no_folder
import app.tuloka.resources.settings_sync_now
import app.tuloka.resources.settings_sync_result
import java.text.DateFormat
import java.util.Date
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SyncedFolderSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val config = state.syncFolder
    val report = state.syncReport
    SettingsGroup {
        add {
            SettingsSwitchRow(
                icon = Icons.Filled.Sync,
                title = stringResource(Res.string.settings_sync_enabled),
                subtitle = stringResource(Res.string.settings_sync_enabled_subtitle),
                checked = config.enabled,
                onChange = viewModel::setSyncFolderEnabled
            )
        }
    }
    if (!config.enabled) return

    val picker = LocalFolderPicker.current
    val explorer = LocalExplorerMenu.current
    SettingsGroup {
        add {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    text = config.localPath.ifBlank {
                        stringResource(Res.string.settings_sync_no_folder)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = {
                        picker.pick { picked ->
                            if (picked is PickResult.Picked) viewModel.setSyncFolderPath(picked.path)
                        }
                    }
                ) {
                    Text(stringResource(Res.string.settings_sync_choose))
                }
            }
        }
        add {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = statusLine(report),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (report.moved > 0 || report.failed > 0) {
                        Text(
                            text = stringResource(
                                Res.string.settings_sync_result,
                                report.uploaded,
                                report.downloaded
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                if (state.syncFolderSyncing) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    OutlinedButton(
                        onClick = viewModel::syncFolderNow,
                        enabled = config.isReady
                    ) {
                        Text(stringResource(Res.string.settings_sync_now))
                    }
                }
            }
        }
        add {
            Text(
                text = stringResource(Res.string.settings_sync_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }

    if (explorer.isSupported) {
        SettingsGroup {
            add {
                SettingsSwitchRow(
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    title = stringResource(Res.string.settings_explorer_title),
                    subtitle = stringResource(Res.string.settings_explorer_subtitle),
                    checked = state.preferences.explorerMenuEnabled,
                    onChange = viewModel::setExplorerMenuEnabled
                )
            }
        }
    }
}

@Composable
private fun statusLine(report: app.tuloka.domain.repository.SyncFolderReport): String = when {
    report.error == SyncFolderError.FOLDER_MISSING ->
        stringResource(Res.string.settings_sync_error_folder)

    report.error == SyncFolderError.OFFLINE ->
        stringResource(Res.string.settings_sync_error_offline)

    report.error == SyncFolderError.REMOTE_FOLDER ->
        stringResource(Res.string.settings_sync_error_remote)

    report.finishedAt == 0L -> stringResource(Res.string.settings_sync_never)

    else -> stringResource(
        Res.string.settings_sync_last,
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(report.finishedAt))
    )
}
