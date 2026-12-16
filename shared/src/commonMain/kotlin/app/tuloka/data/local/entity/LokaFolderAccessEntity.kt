package app.tuloka.data.local.entity

import androidx.room.Entity

/** A per-folder exception for one person; no row means the role applies. */
@Entity(tableName = "loka_folder_access", primaryKeys = ["chatId", "folderId", "userId"])
data class LokaFolderAccessEntity(
    val chatId: Long,
    val folderId: String,
    val userId: Long,
    val level: String
)
