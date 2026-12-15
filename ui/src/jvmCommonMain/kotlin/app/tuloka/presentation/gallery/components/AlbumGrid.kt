package app.tuloka.presentation.gallery.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tuloka.domain.model.MediaAlbum
import app.tuloka.presentation.components.EmptyState
import app.tuloka.presentation.components.VerticalScrollbar
import app.tuloka.presentation.components.keyboardCollection
import app.tuloka.presentation.components.keyboardCollectionItem
import app.tuloka.presentation.components.pinchZoom
import app.tuloka.presentation.components.pointerBackground
import app.tuloka.presentation.components.pointerSelection
import app.tuloka.presentation.components.rememberKeyboardCollection
import app.tuloka.presentation.gallery.AlbumCard
import app.tuloka.presentation.platform.LocalPlatformCapabilities
import app.tuloka.resources.Res
import app.tuloka.resources.gallery_albums_appear_organise_media
import app.tuloka.resources.gallery_no_albums
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AlbumGrid(
    albums: List<MediaAlbum>,
    columns: Int,
    topPadding: Dp,
    bottomPadding: Dp,
    onOpenAlbum: (MediaAlbum) -> Unit,
    onAlbumMenu: (MediaAlbum, Offset) -> Unit,
    selectedAlbumId: String?,
    onAlbumLongPress: (MediaAlbum) -> Unit,
    onAlbumDeselect: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit
) {
    if (albums.isEmpty()) {
        EmptyState(
            icon = Icons.Outlined.PhotoLibrary,
            title = stringResource(Res.string.gallery_no_albums),
            description = stringResource(Res.string.gallery_albums_appear_organise_media),
            modifier = Modifier.padding(top = topPadding)
        )
        return
    }
    val gridState = rememberLazyGridState()
    val keyboard = rememberKeyboardCollection(gridState, columns)
    val pointer = LocalPlatformCapabilities.current.usesPointerSelection
    var highlighted by remember { mutableStateOf<String?>(null) }
    Box {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxSize()
                .keyboardCollection(keyboard, albums.size)
                .pinchZoom(onZoomIn = onZoomIn, onZoomOut = onZoomOut)
                .pointerBackground(
                    enabled = pointer,
                    onClick = { highlighted = null },
                    onContextMenu = {},
                    onBack = null
                ),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 12.dp + topPadding,
                bottom = 12.dp + bottomPadding
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(
                albums,
                key = { _, album -> album.gridKey() }
            ) { index, album ->
                val key = album.gridKey()
                AlbumCard(
                    album = album,
                    onClick = {
                        when {
                            pointer || selectedAlbumId == null -> onOpenAlbum(album)
                            album.folderId == selectedAlbumId -> onAlbumDeselect()
                            album.folderId != null -> onAlbumLongPress(album)
                        }
                    },
                    selected = (pointer && highlighted == key) ||
                            (album.folderId != null && album.folderId == selectedAlbumId),
                    onLongClick = if (!pointer && album.folderId != null) {
                        { onAlbumLongPress(album) }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .pointerSelection(
                            enabled = pointer,
                            onClick = { highlighted = key },
                            onOpen = {
                                highlighted = null
                                onOpenAlbum(album)
                            },
                            onDrag = {},
                            onContextMenu = { at ->
                                if (album.folderId != null) {
                                    highlighted = key
                                    onAlbumMenu(album, at)
                                }
                            }
                        )
                        .keyboardCollectionItem(keyboard, index)
                        .animateItem()
                )
            }
        }
        VerticalScrollbar(gridState, PaddingValues(top = topPadding, bottom = bottomPadding))
    }
}

private fun MediaAlbum.gridKey(): String =
    if (favorites) FAVORITES_ALBUM_KEY else folderId ?: UNFILED_ALBUM_KEY

private const val UNFILED_ALBUM_KEY = "__unfiled__"

private const val FAVORITES_ALBUM_KEY = "__favorites__"
