package app.tuloka.presentation.files

import app.tuloka.domain.model.DriveFolder
import app.tuloka.domain.model.FileSortField
import app.tuloka.domain.model.SortDirection
import app.tuloka.domain.model.ViewMode
import app.tuloka.presentation.common.UiText
import app.tuloka.presentation.components.SelectionCapabilities
import app.tuloka.presentation.preview.PreviewSequence

data class FilesUiState(
    val folderId: String? = null,
    val folderName: UiText = UiText.Plain(""),
    val breadcrumbs: List<FolderCrumb> = emptyList(),
    val folders: List<DriveFolder> = emptyList(),
    val selection: Set<String> = emptySet(),
    val folderSelection: Set<String> = emptySet(),
    val viewMode: ViewMode = ViewMode.GRID,
    val gridSize: Int = 3,
    val sortField: FileSortField = FileSortField.NAME,
    val sortDirection: SortDirection = SortDirection.ASCENDING,
    val showHidden: Boolean = false,
    val showArchived: Boolean = false,
    val loaded: Boolean = false,
    val folderGone: Boolean = false,
    val capabilities: SelectionCapabilities = SelectionCapabilities()
) {
    val previewSequence: PreviewSequence
        get() = PreviewSequence(
            folderId = folderId,
            filterByFolder = true,
            showHidden = showHidden,
            showArchived = showArchived,
            sortField = sortField,
            sortDirection = sortDirection
        )

    val selectionMode: Boolean get() = selection.isNotEmpty() || folderSelection.isNotEmpty()
    val selectionCount: Int get() = selection.size + folderSelection.size
    val folderInSelection: Boolean get() = folderSelection.isNotEmpty()

    val allSelectedAvailableOffline: Boolean
        get() = selectionMode &&
                !capabilities.anyNotAvailableOffline &&
                folders.filter { it.id in folderSelection }.all { it.isAvailableOffline }

    val allSelectedFavorite: Boolean
        get() = selectionMode &&
                !capabilities.anyUnfavorited &&
                folders.filter { it.id in folderSelection }.all { it.isFavorite }
}
