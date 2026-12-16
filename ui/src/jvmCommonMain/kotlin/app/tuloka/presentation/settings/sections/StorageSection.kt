package app.tuloka.presentation.settings.sections

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoDelete
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tuloka.presentation.common.Formatters
import app.tuloka.presentation.components.ChoiceDialog
import app.tuloka.presentation.components.ConfirmDialog
import app.tuloka.presentation.platform.LocalDownloadLocationConfigurable
import app.tuloka.presentation.platform.LocalFolderPicker
import app.tuloka.presentation.platform.LocalPlatformCapabilities
import app.tuloka.presentation.platform.PickResult
import app.tuloka.presentation.settings.SettingsClickRow
import app.tuloka.presentation.settings.SettingsGroup
import app.tuloka.presentation.settings.SettingsSliderRow
import app.tuloka.presentation.settings.SettingsSwitchRow
import app.tuloka.presentation.settings.SettingsUiState
import app.tuloka.presentation.settings.SettingsViewModel
import app.tuloka.resources.Res
import app.tuloka.resources.common_clear
import app.tuloka.resources.common_free_space
import app.tuloka.resources.duplicates
import app.tuloka.resources.duplicates_subtitle
import app.tuloka.resources.health
import app.tuloka.resources.health_subtitle
import app.tuloka.resources.shared_loka
import app.tuloka.resources.shared_loka_subtitle
import app.tuloka.resources.settings_auto_clear_trash
import app.tuloka.resources.settings_cache_current_size
import app.tuloka.resources.settings_cache_limit
import app.tuloka.resources.settings_clear_cache_action
import app.tuloka.resources.settings_clear_thumbnails_action
import app.tuloka.resources.settings_clear_thumbnails_title
import app.tuloka.resources.settings_download_location
import app.tuloka.resources.settings_download_location_default
import app.tuloka.resources.settings_download_location_reset
import app.tuloka.resources.settings_free_up_none
import app.tuloka.resources.settings_free_up_space_title
import app.tuloka.resources.settings_free_up_subtitle
import app.tuloka.resources.settings_gallery_previews_regenerated_browse
import app.tuloka.resources.settings_group_files
import app.tuloka.resources.settings_group_space
import app.tuloka.resources.settings_keep_folder_structure
import app.tuloka.resources.settings_keep_folder_structure_summary
import app.tuloka.resources.settings_local_copies_files_already
import app.tuloka.resources.trash_clear_labels
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun StorageSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onClearCache: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenHealth: () -> Unit,
    onOpenSharedLoka: () -> Unit
) {
    val prefs = state.preferences
    val capabilities = LocalPlatformCapabilities.current
    val reclaimable by viewModel.reclaimableBytes.collectAsStateWithLifecycle()
    var showTrashDialog by remember { mutableStateOf(false) }
    var confirmFreeUpSpace by remember { mutableStateOf(false) }
    var confirmClearThumbnails by remember { mutableStateOf(false) }

    if (confirmClearThumbnails) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_clear_thumbnails_title),
            message = stringResource(Res.string.settings_gallery_previews_regenerated_browse),
            confirmLabel = stringResource(Res.string.common_clear),
            onConfirm = {
                confirmClearThumbnails = false
                viewModel.clearThumbnails()
            },
            onDismiss = { confirmClearThumbnails = false }
        )
    }

    if (confirmFreeUpSpace) {
        ConfirmDialog(
            title = stringResource(
                Res.string.settings_free_up_space_title,
                Formatters.bytes(reclaimable)
            ),
            message = stringResource(Res.string.settings_local_copies_files_already),
            confirmLabel = stringResource(Res.string.common_free_space),
            destructive = true,
            onConfirm = {
                confirmFreeUpSpace = false
                viewModel.freeUpSpace()
            },
            onDismiss = { confirmFreeUpSpace = false }
        )
    }

    if (showTrashDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_auto_clear_trash),
            options = trashDayOptions.map { it to trashDaysLabel(it) },
            selected = prefs.trashAutoClearDays,
            onSelect = { days ->
                showTrashDialog = false
                viewModel.update { it.copy(trashAutoClearDays = days) }
            },
            onDismiss = { showTrashDialog = false }
        )
    }

    val downloadLocationConfigurable = LocalDownloadLocationConfigurable.current
    val downloadFolderPicker = LocalFolderPicker.current
    SettingsGroup(stringResource(Res.string.settings_group_files)) {
        add(visible = downloadLocationConfigurable) {
            SettingsClickRow(
                icon = Icons.Filled.FileDownload,
                title = stringResource(Res.string.settings_download_location),
                subtitle = prefs.downloadDirectory
                    ?: stringResource(Res.string.settings_download_location_default),
                onClick = {
                    downloadFolderPicker.pick { result ->
                        if (result is PickResult.Picked) {
                            viewModel.update { it.copy(downloadDirectory = result.path) }
                        }
                    }
                }
            )
        }
        add(visible = downloadLocationConfigurable && prefs.downloadDirectory != null) {
            SettingsClickRow(
                icon = Icons.Filled.RestartAlt,
                title = stringResource(Res.string.settings_download_location_reset),
                subtitle = stringResource(Res.string.settings_download_location_default),
                onClick = { viewModel.update { it.copy(downloadDirectory = null) } }
            )
        }
        add {
            SettingsSwitchRow(
                icon = Icons.Filled.AccountTree,
                title = stringResource(Res.string.settings_keep_folder_structure),
                subtitle = stringResource(Res.string.settings_keep_folder_structure_summary),
                checked = prefs.keepFolderStructure,
                onChange = { value ->
                    viewModel.update { it.copy(keepFolderStructure = value) }
                }
            )
        }
    }
    SettingsGroup(stringResource(Res.string.settings_group_space)) {
        // Android cannot list the group yet, so the screen would only report a failure there.
        add(visible = capabilities.supportsSharedLoka) {
            SettingsClickRow(
                icon = Icons.Filled.Groups,
                title = stringResource(Res.string.shared_loka),
                subtitle = stringResource(Res.string.shared_loka_subtitle),
                onClick = onOpenSharedLoka
            )
        }
        add {
            SettingsClickRow(
                icon = Icons.Filled.MonitorHeart,
                title = stringResource(Res.string.health),
                subtitle = stringResource(Res.string.health_subtitle),
                onClick = onOpenHealth
            )
        }
        add {
            SettingsClickRow(
                icon = Icons.Filled.ContentCopy,
                title = stringResource(Res.string.duplicates),
                subtitle = stringResource(Res.string.duplicates_subtitle),
                onClick = onOpenDuplicates
            )
        }
        add {
            SettingsClickRow(
                icon = Icons.Filled.CleaningServices,
                title = stringResource(Res.string.common_free_space),
                subtitle = if (reclaimable > 0) {
                    stringResource(
                        Res.string.settings_free_up_subtitle,
                        Formatters.bytes(reclaimable)
                    )
                } else {
                    stringResource(Res.string.settings_free_up_none)
                },
                onClick = {
                    if (reclaimable > 0) {
                        confirmFreeUpSpace = true
                    } else {
                        viewModel.reportNothingToFree()
                    }
                }
            )
        }
        add {
            SettingsClickRow(
                icon = Icons.Filled.ClearAll,
                title = stringResource(Res.string.settings_clear_cache_action),
                subtitle = stringResource(
                    Res.string.settings_cache_current_size,
                    Formatters.bytes(state.cacheStats.totalBytes)
                ),
                onClick = onClearCache
            )
        }
        add {
            SettingsClickRow(
                icon = Icons.Filled.HideImage,
                title = stringResource(Res.string.settings_clear_thumbnails_action),
                subtitle = Formatters.bytes(state.cacheStats.thumbnailBytes),
                onClick = { confirmClearThumbnails = true }
            )
        }
        add {
            SettingsSliderRow(
                icon = Icons.Filled.SdStorage,
                title = stringResource(Res.string.settings_cache_limit),
                value = prefs.maxCacheSizeMb / 256,
                range = 1..16,
                onChange = { value ->
                    viewModel.update { it.copy(maxCacheSizeMb = value * 256) }
                },
                valueLabel = { Formatters.bytes(it * 256L * 1024 * 1024) }
            )
        }
        add {
            SettingsClickRow(
                icon = Icons.Filled.AutoDelete,
                title = stringResource(Res.string.settings_auto_clear_trash),
                subtitle = trashDaysLabel(prefs.trashAutoClearDays),
                onClick = { showTrashDialog = true }
            )
        }
    }
}

private val trashDayOptions = listOf(0, 1, 7, 30, 90, 365)

@Composable
private fun trashDaysLabel(days: Int): String =
    labelFor(Res.array.trash_clear_labels, trashDayOptions, days) { "$it d" }
