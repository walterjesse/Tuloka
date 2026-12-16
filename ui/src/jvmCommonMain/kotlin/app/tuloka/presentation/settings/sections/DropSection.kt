package app.tuloka.presentation.settings.sections

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import app.tuloka.presentation.settings.SettingsGroup
import app.tuloka.presentation.settings.SettingsSwitchRow
import app.tuloka.presentation.settings.SettingsUiState
import app.tuloka.presentation.settings.SettingsViewModel
import app.tuloka.resources.Res
import app.tuloka.resources.settings_drop_auto_download
import app.tuloka.resources.settings_drop_auto_download_subtitle
import app.tuloka.resources.settings_drop_notifications
import app.tuloka.resources.settings_drop_notifications_subtitle
import app.tuloka.resources.settings_drop_wifi_only
import app.tuloka.resources.settings_drop_wifi_only_subtitle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DropSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val prefs = state.preferences
    SettingsGroup {
        add {
            SettingsSwitchRow(
                icon = Icons.Filled.Notifications,
                title = stringResource(Res.string.settings_drop_notifications),
                subtitle = stringResource(Res.string.settings_drop_notifications_subtitle),
                checked = prefs.dropNotifications,
                onChange = { value ->
                    viewModel.update { it.copy(dropNotifications = value) }
                }
            )
        }
    }
    SettingsGroup {
        add {
            SettingsSwitchRow(
                icon = Icons.Filled.Download,
                title = stringResource(Res.string.settings_drop_auto_download),
                subtitle = stringResource(Res.string.settings_drop_auto_download_subtitle),
                checked = prefs.dropAutoDownload,
                onChange = { value ->
                    viewModel.update { it.copy(dropAutoDownload = value) }
                }
            )
        }
        add {
            SettingsSwitchRow(
                icon = Icons.Filled.Wifi,
                title = stringResource(Res.string.settings_drop_wifi_only),
                subtitle = stringResource(Res.string.settings_drop_wifi_only_subtitle),
                checked = prefs.dropWifiOnly,
                enabled = prefs.dropAutoDownload,
                onChange = { value ->
                    viewModel.update { it.copy(dropWifiOnly = value) }
                }
            )
        }
    }
}
