package app.tuloka.presentation.gallery

import app.tuloka.domain.model.FileSortField
import app.tuloka.domain.model.MediaAlbum
import app.tuloka.domain.model.SortDirection
import app.tuloka.domain.model.ViewMode
import app.tuloka.presentation.components.SelectionCapabilities

data class GalleryUiState(
    val tab: GalleryTab = GalleryTab.ALL,
    val albums: List<MediaAlbum> = emptyList(),
    val albumTitle: String? = null,
    val viewMode: ViewMode = ViewMode.GRID,
    val isAlbumView: Boolean = false,
    val gridSize: Int = 3,
    val albumGridSize: Int = 3,
    val loaded: Boolean = false,
    val capabilities: SelectionCapabilities = SelectionCapabilities(),
    val sortField: FileSortField = FileSortField.DATE_TAKEN,
    val sortDirection: SortDirection = SortDirection.DESCENDING,
    val albumSortField: FileSortField = FileSortField.DATE_TAKEN,
    val albumSortDirection: SortDirection = SortDirection.DESCENDING,
    val selection: Set<String> = emptySet()
) {
    val selectionMode: Boolean get() = selection.isNotEmpty()
    val allSelectedFavorite: Boolean get() = selectionMode && !capabilities.anyUnfavorited
    val allSelectedAvailableOffline: Boolean get() = selectionMode && !capabilities.anyNotAvailableOffline
}
