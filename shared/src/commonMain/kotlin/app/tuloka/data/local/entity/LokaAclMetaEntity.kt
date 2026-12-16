package app.tuloka.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Per-chat access-sync state: [updatedAt] is the highest logical clock this device has seen,
 * [deviceId] breaks ties between concurrent edits, [entries] is the merged set of per-field
 * registers (so later changes can be diffed and tombstoned), and [remoteMessageId] is the
 * Telegram message holding the ACL document this device last read or wrote.
 */
@Entity(tableName = "loka_acl_meta")
data class LokaAclMetaEntity(
    @PrimaryKey val chatId: Long,
    val updatedAt: Long,
    val remoteMessageId: Long? = null,
    val deviceId: String = "",
    val entries: String? = null
)
