package app.tuloka.presentation.settings.sections

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NetworkWifi
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.runtime.Composable
import app.tuloka.presentation.platform.LocalFileRevealer
import app.tuloka.presentation.platform.LocalPlatformCapabilities
import app.tuloka.presentation.settings.SettingsClickRow
import app.tuloka.presentation.settings.SettingsGroup
import app.tuloka.presentation.settings.SettingsSliderRow
import app.tuloka.presentation.settings.SettingsSwitchRow
import app.tuloka.presentation.settings.SettingsUiState
import app.tuloka.presentation.settings.SettingsViewModel
import app.tuloka.resources.Res
import app.tuloka.resources.settings_debug_logging
import app.tuloka.resources.settings_group_debugging
import app.tuloka.resources.settings_group_network
import app.tuloka.resources.settings_group_transfers
import app.tuloka.resources.settings_parallel_transfers
import app.tuloka.resources.settings_proxy
import app.tuloka.resources.settings_proxy_subtitle
import app.tuloka.resources.settings_retry_attempts
import app.tuloka.resources.settings_share_debug_log
import app.tuloka.resources.settings_share_debug_log_subtitle
import app.tuloka.resources.settings_show_debug_log
import app.tuloka.resources.settings_show_debug_log_subtitle
import app.tuloka.resources.settings_transfers_wi_fi_only
import app.tuloka.resources.settings_transfers_wi_fi_only_summary
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AdvancedSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpenProxy: () -> Unit
) {
    val prefs = state.preferences
    val capabilities = LocalPlatformCapabilities.current
    val reveals = LocalFileRevealer.current != null
    SettingsGroup(stringResource(Res.string.settings_group_network)) {
        add {
            SettingsClickRow(
                icon = Icons.Filled.Dns,
                title = stringResource(Res.string.settings_proxy),
                subtitle = stringResource(Res.string.settings_proxy_subtitle),
                onClick = onOpenProxy
            )
        }
        add(visible = capabilities.detectsMeteredNetworks) {
            SettingsSwitchRow(
                icon = Icons.Filled.NetworkWifi,
                title = stringResource(Res.string.settings_transfers_wi_fi_only),
                subtitle = stringResource(Res.string.settings_transfers_wi_fi_only_summary),
                checked = !prefs.allowMeteredTransfers,
                onChange = { value ->
                    viewModel.update { it.copy(allowMeteredTransfers = !value) }
                }
            )
        }
    }
    SettingsGroup(stringResource(Res.string.settings_group_transfers)) {
        add {
            SettingsSliderRow(
                icon = Icons.Filled.SwapVert,
                title = stringResource(Res.string.settings_parallel_transfers),
                value = prefs.transferConcurrency,
                range = 1..6,
                onChange = { value ->
                    viewModel.update { it.copy(transferConcurrency = value) }
                }
            )
        }
        add {
            SettingsSliderRow(
                icon = Icons.Filled.Replay,
                title = stringResource(Res.string.settings_retry_attempts),
                value = prefs.transferRetryCount,
                range = 0..10,
                onChange = { value ->
                    viewModel.update { it.copy(transferRetryCount = value) }
                }
            )
        }
    }
    SettingsGroup(stringResource(Res.string.settings_group_debugging)) {
        add {
            SettingsSwitchRow(
                icon = Icons.Filled.BugReport,
                title = stringResource(Res.string.settings_debug_logging),
                checked = prefs.debugLogging,
                onChange = { value -> viewModel.update { it.copy(debugLogging = value) } }
            )
        }
        if (prefs.debugLogging) {
            add {
                SettingsClickRow(
                    icon = if (reveals) Icons.Filled.FolderOpen else Icons.Filled.Share,
                    title = stringResource(
                        if (reveals) Res.string.settings_show_debug_log else Res.string.settings_share_debug_log
                    ),
                    subtitle = stringResource(
                        if (reveals) {
                            Res.string.settings_show_debug_log_subtitle
                        } else {
                            Res.string.settings_share_debug_log_subtitle
                        }
                    ),
                    onClick = viewModel::shareDebugLog
                )
            }
        }
    }
}
