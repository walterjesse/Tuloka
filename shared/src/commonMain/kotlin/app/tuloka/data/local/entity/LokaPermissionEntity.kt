package app.tuloka.data.local.entity

import androidx.room.Entity

/** One right for one role; a missing row falls back to the built-in default. */
@Entity(tableName = "loka_permissions", primaryKeys = ["chatId", "role", "permission"])
data class LokaPermissionEntity(
    val chatId: Long,
    val role: String,
    val permission: String,
    val allowed: Boolean
)
