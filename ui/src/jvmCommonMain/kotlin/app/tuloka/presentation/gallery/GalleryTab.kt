package app.tuloka.presentation.gallery

import org.jetbrains.compose.resources.StringResource
import app.tuloka.resources.Res
import app.tuloka.resources.gallery_tab_albums
import app.tuloka.resources.gallery_tab_all
import app.tuloka.resources.gallery_tab_photos
import app.tuloka.resources.gallery_tab_videos

enum class GalleryTab(val labelRes: StringResource) {
    ALL(Res.string.gallery_tab_all),
    PHOTOS(Res.string.gallery_tab_photos),
    VIDEOS(Res.string.gallery_tab_videos),
    ALBUMS(Res.string.gallery_tab_albums)
}
