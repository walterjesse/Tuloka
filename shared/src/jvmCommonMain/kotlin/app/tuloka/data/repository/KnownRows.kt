package app.tuloka.data.repository

import app.tuloka.core.telegram.RemoteDocument
import app.tuloka.data.local.entity.FileEntity
import app.tuloka.data.remote.telegram.RemoteFileManifest

internal data class KnownRows(
    val manifests: Map<RemoteDocument, RemoteFileManifest?>,
    val byId: Map<String, FileEntity>,
    val byMessage: Map<Pair<Long?, Long?>, FileEntity>,
    val splitCounts: Map<String, Int>,
    val firstPartStored: Set<String>
) {
    fun sameMessage(document: RemoteDocument): FileEntity? =
        byMessage[document.chatId to document.messageId]
            ?.takeIf { it.remoteUniqueId == document.uniqueFileId }
}
