package app.tuloka.data.mapper

import app.tuloka.data.local.entity.AlbumSummary
import app.tuloka.domain.model.MediaAlbum

fun AlbumSummary.toDomain(): MediaAlbum = MediaAlbum(
    folderId = folderId,
    name = name,
    itemCount = itemCount,
    coverFileId = coverFileId,
    latestAt = latestAt
)
