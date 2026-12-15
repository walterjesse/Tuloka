package app.tuloka.presentation.settings.sections

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Downloading
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.runtime.Composable
import app.tuloka.presentation.platform.LocalPlatformCapabilities
import app.tuloka.presentation.settings.SettingsGroup
import app.tuloka.presentation.settings.SettingsSwitchRow
import app.tuloka.presentation.settings.SettingsUiState
import app.tuloka.presentation.settings.SettingsViewModel
import app.tuloka.resources.Res
import app.tuloka.resources.settings_background_playback
import app.tuloka.resources.settings_play_videos_load_instead
import app.tuloka.resources.settings_resume_playback
import app.tuloka.resources.settings_resume_playback_summary
import app.tuloka.resources.settings_stream_downloading
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PlaybackSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val prefs = state.preferences
    val capabilities = LocalPlatformCapabilities.current
    SettingsGroup {
        add {
            SettingsSwitchRow(
                icon = Icons.Filled.Downloading,
                title = stringResource(Res.string.settings_stream_downloading),
                subtitle = stringResource(Res.string.settings_play_videos_load_instead),
                checked = prefs.streamBeforeDownload,
                onChange = { value ->
                    viewModel.update { it.copy(streamBeforeDownload = value) }
                }
            )
        }
        add(visible = capabilities.supportsBackgroundPlayback) {
            SettingsSwitchRow(
                icon = Icons.Filled.Headphones,
                title = stringResource(Res.string.settings_background_playback),
                checked = prefs.backgroundPlayback,
                onChange = { value ->
                    viewModel.update { it.copy(backgroundPlayback = value) }
                }
            )
        }
        add {
            SettingsSwitchRow(
                icon = Icons.Filled.History,
                title = stringResource(Res.string.settings_resume_playback),
                subtitle = stringResource(Res.string.settings_resume_playback_summary),
                checked = prefs.resumePlayback,
                onChange = { value ->
                    viewModel.update { it.copy(resumePlayback = value) }
                }
            )
        }
    }
}
