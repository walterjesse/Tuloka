package app.tuloka.presentation.search.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.runtime.Composable
import app.tuloka.presentation.components.MenuAction
import app.tuloka.presentation.search.SearchUiState
import app.tuloka.presentation.search.SearchViewModel
import app.tuloka.resources.Res
import app.tuloka.resources.common_add_favorites
import app.tuloka.resources.common_download
import app.tuloka.resources.common_make_available_offline
import app.tuloka.resources.common_move_trash
import app.tuloka.resources.common_organize
import app.tuloka.resources.common_remove_from_offline
import app.tuloka.resources.common_rename
import app.tuloka.resources.common_share
import app.tuloka.resources.common_storage_actions
import app.tuloka.resources.files_archive
import app.tuloka.resources.files_copy
import app.tuloka.resources.files_hide
import app.tuloka.resources.files_move
import app.tuloka.resources.info_details
import app.tuloka.resources.preview_remove_favorites
import app.tuloka.resources.preview_unarchive
import app.tuloka.resources.search_open_folder
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun searchSelectionActions(
    state: SearchUiState,
    viewModel: SearchViewModel,
    onOpenFolder: (String, String?) -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    includeMove: Boolean
): List<MenuAction> {
    val selectedFile = state.selectedFiles.singleOrNull()
    val folderId = selectedFile?.folderId
    val organize = listOf(
        MenuAction(
            label = stringResource(
                if (state.allSelectedFavorite) {
                    Res.string.preview_remove_favorites
                } else {
                    Res.string.common_add_favorites
                }
            ),
            icon = if (state.allSelectedFavorite) Icons.Filled.Star else Icons.Filled.StarOutline
        ) { viewModel.favoriteSelected(!state.allSelectedFavorite) },
        MenuAction(
            label = stringResource(
                if (state.allSelectedAvailableOffline) {
                    Res.string.common_remove_from_offline
                } else {
                    Res.string.common_make_available_offline
                }
            ),
            icon = Icons.Filled.OfflinePin
        ) { viewModel.setSelectedAvailableOffline(!state.allSelectedAvailableOffline) },
        MenuAction(
            label = stringResource(Res.string.files_hide),
            icon = Icons.Filled.VisibilityOff
        ) { viewModel.hideSelected() },
        MenuAction(
            label = stringResource(
                if (state.allSelectedArchived) Res.string.preview_unarchive else Res.string.files_archive
            ),
            icon = if (state.allSelectedArchived) Icons.Filled.Unarchive else Icons.Filled.Archive
        ) { viewModel.archiveSelected(!state.allSelectedArchived) }
    )
    return buildList {
        if (folderId != null && !selectedFile.isArchived) {
            add(
                MenuAction(
                    label = stringResource(Res.string.search_open_folder),
                    icon = Icons.Filled.FolderOpen
                ) {
                    viewModel.clearSelection()
                    onOpenFolder(folderId, selectedFile.id)
                }
            )
        }
        add(
            MenuAction(
                label = stringResource(Res.string.common_share),
                icon = Icons.Filled.Share
            ) { viewModel.shareSelected() }
        )
        if (selectedFile != null) {
            add(
                MenuAction(
                    label = stringResource(Res.string.common_rename),
                    icon = Icons.Filled.DriveFileRenameOutline
                ) { viewModel.requestRenameSelected() }
            )
        }
        if (includeMove) {
            add(
                MenuAction(
                    label = stringResource(Res.string.files_move),
                    icon = Icons.AutoMirrored.Filled.DriveFileMove,
                    onClick = onMove
                )
            )
        }
        add(
            MenuAction(
                label = stringResource(Res.string.files_copy),
                icon = Icons.Filled.ContentCopy,
                onClick = onCopy
            )
        )
        if (state.capabilities.canDownload) {
            add(
                MenuAction(
                    label = stringResource(Res.string.common_storage_actions),
                    icon = Icons.Filled.Storage,
                    children = listOf(
                        MenuAction(
                            label = stringResource(Res.string.common_download),
                            icon = Icons.Filled.Download
                        ) { viewModel.downloadSelected() }
                    )
                )
            )
        }
        add(
            MenuAction(
                label = stringResource(Res.string.common_organize),
                icon = Icons.Filled.Tune,
                children = organize
            )
        )
        if (selectedFile != null) {
            add(
                MenuAction(
                    label = stringResource(Res.string.info_details),
                    icon = Icons.Outlined.Info
                ) { viewModel.showInfoForSelection() }
            )
        }
        add(
            MenuAction(
                label = stringResource(Res.string.common_move_trash),
                icon = Icons.Filled.DeleteOutline
            ) { viewModel.trashSelected() }
        )
    }
}
