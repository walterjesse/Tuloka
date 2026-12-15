package app.tuloka.data.local.dao

import androidx.room.Embedded
import app.tuloka.data.local.entity.FolderEntity

data class FolderWithCount(
    @Embedded val folder: FolderEntity,
    val fileCount: Int,
    val folderCount: Int
)
