package app.tuloka.core.transfer

import app.tuloka.data.local.entity.FileEntity

data class PendingPreview(
    val entity: FileEntity,
    val chatId: Long,
    val encrypt: Boolean,
    val thumbnailPath: String?,
    val previousIcon: String?,
    val contentChanged: Boolean,
    val supersededMessageId: Long?
)
