package app.tuloka.data.local.entity

import androidx.room.Entity

/** Mirrors Telegram's membership, plus the role an admin gave inside Tuloka. */
@Entity(tableName = "loka_members", primaryKeys = ["chatId", "userId"])
data class LokaMemberEntity(
    val chatId: Long,
    val userId: Long,
    val displayName: String,
    val username: String?,
    val role: String,
    val status: String,
    val joinedAt: Long
)
