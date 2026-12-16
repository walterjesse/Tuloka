package app.tuloka.data.repository

import app.tuloka.core.common.SafeLog
import app.tuloka.core.crypto.DriveKeys
import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.core.files.AppStoragePaths
import app.tuloka.core.telegram.RemoteDocument
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.core.telegram.TelegramDownloadEvent
import app.tuloka.core.telegram.TelegramException
import app.tuloka.core.telegram.TelegramUploadEvent
import app.tuloka.data.local.dao.LokaAccessDao
import app.tuloka.data.local.entity.LokaAclMetaEntity
import app.tuloka.data.local.entity.LokaFolderAccessEntity
import app.tuloka.data.local.entity.LokaPermissionEntity
import app.tuloka.data.remote.telegram.RemoteLokaState
import app.tuloka.domain.model.FolderAccessLevel
import app.tuloka.domain.model.LokaPermission
import app.tuloka.domain.model.LokaRole
import app.tuloka.domain.repository.LokaStateSync
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Mirrors the ACL as one small encrypted JSON document in the Loka's chat. Every role, permission
 * and folder exception is its own register with a logical clock and a device id, so edits made
 * offline on two devices merge field by field instead of one whole document overwriting the
 * other, and wall-clock skew cannot decide which copy wins. Plaintext ACL documents are never
 * written or accepted: sharing requires encryption with a backed-up key.
 */
class LokaStateSynchronizer(
    private val storagePaths: AppStoragePaths,
    private val telegramClient: TelegramClient,
    private val dao: LokaAccessDao,
    private val streamCrypto: StreamCrypto,
    private val driveKeys: DriveKeys
) : LokaStateSync {

    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val entriesSerializer = ListSerializer(RemoteLokaState.RemoteAclEntry.serializer())

    override suspend fun changed(chatId: Long) = mutex.withLock {
        val meta = ensuredMeta(chatId)
        val previous = readEntries(meta)
        val snapshot = localSnapshot(chatId)
        val updated = previous.associateBy { it.key }.toMutableMap()
        var clock = maxOf(meta.updatedAt, previous.maxOfOrNull { it.clock } ?: 0L)
        var dirty = false

        for ((key, value) in snapshot) {
            if (updated[key]?.value != value) {
                updated[key] = RemoteLokaState.RemoteAclEntry(
                    key = key,
                    value = value,
                    clock = ++clock,
                    device = meta.deviceId
                )
                dirty = true
            }
        }
        for ((key, old) in updated.entries.toList()) {
            if (old.value != null && key !in snapshot) {
                updated[key] = RemoteLokaState.RemoteAclEntry(
                    key = key,
                    value = null,
                    clock = ++clock,
                    device = meta.deviceId
                )
                dirty = true
            }
        }
        if (!dirty) return@withLock
        val entries = updated.values.sortedBy { it.key }
        val nextMeta = meta.copy(
            updatedAt = clock,
            entries = encodeEntries(entries)
        )
        dao.upsertAclMeta(nextMeta)
        publishOrKeep(chatId, nextMeta)
    }

    override suspend fun sync(chatId: Long) = mutex.withLock {
        val meta = ensuredMeta(chatId)
        try {
            val remoteDocument = readRemote(chatId, meta.remoteMessageId)
            val remoteEntries = remoteDocument?.first?.entries.orEmpty()
            var localEntries = readEntries(meta)
            val snapshot = localSnapshot(chatId)
            if (localEntries.isEmpty() && snapshot.isNotEmpty()) {
                localEntries = snapshot.map { (key, value) ->
                    RemoteLokaState.RemoteAclEntry(
                        key = key,
                        value = value,
                        clock = 1,
                        device = meta.deviceId
                    )
                }
            }
            val merged = merge(localEntries, remoteEntries)
            val clock = maxOf(
                meta.updatedAt,
                merged.maxOfOrNull { it.clock } ?: 0L
            )
            applyEntries(chatId, merged)
            val mergedMeta = meta.copy(
                updatedAt = clock,
                entries = encodeEntries(merged),
                remoteMessageId = remoteDocument?.second ?: meta.remoteMessageId
            )
            val remoteHasEverything = sameEntries(merged, remoteEntries)
            if (!remoteHasEverything && merged.isNotEmpty()) {
                publishOrKeep(chatId, mergedMeta, merged)
            } else {
                dao.upsertAclMeta(mergedMeta)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SafeLog.w(TAG, "ACL sync failed; kept locally", e)
        }
    }

    private suspend fun publishOrKeep(
        chatId: Long,
        meta: LokaAclMetaEntity,
        entries: List<RemoteLokaState.RemoteAclEntry>? = null
    ) {
        val stateEntries = entries ?: readEntries(meta)
        dao.upsertAclMeta(meta)
        if (!driveKeys.shouldEncrypt(chatId)) {
            SafeLog.w(TAG, "ACL kept locally: encryption is required before sharing")
            return
        }
        try {
            val messageId = publish(chatId, RemoteLokaState(entries = stateEntries))
            dao.upsertAclMeta(meta.copy(remoteMessageId = messageId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SafeLog.w(TAG, "ACL publish failed; kept locally", e)
        }
    }

    private suspend fun publish(chatId: Long, state: RemoteLokaState): Long {
        if (!driveKeys.shouldEncrypt(chatId)) error("Shared Loka encryption is required")
        val key = driveKeys.get(chatId) ?: error("ACL key unavailable")
        val existing = findStateDocuments(chatId)
        val payload = json.encodeToString(RemoteLokaState.serializer(), state)
            .toByteArray(Charsets.UTF_8)
        val bytes = seal(payload, key)
        val staging = File(storagePaths.cacheDir, RemoteLokaState.FILE_NAME)
        staging.writeBytes(bytes)
        try {
            var uploaded: RemoteDocument? = null
            telegramClient.uploadDocument(
                chatId = chatId,
                localPath = staging.absolutePath,
                fileName = RemoteLokaState.FILE_NAME,
                mimeType = "application/json",
                caption = RemoteLokaState.MARKER
            ).collect { event ->
                if (event is TelegramUploadEvent.Completed) uploaded = event.document
            }
            val written = uploaded ?: error("ACL upload did not finish")
            val stale = existing.map { it.messageId }.filter { it != written.messageId }
            if (stale.isNotEmpty()) telegramClient.deleteMessages(chatId, stale)
            return written.messageId
        } finally {
            staging.delete()
        }
    }

    /**
     * Reads the newest state first and merges every valid document from the same publish burst, so
     * two devices publishing at once keep both sets of edits and an old message hint cannot hide a
     * newer document.
     */
    private suspend fun readRemote(chatId: Long, hint: Long?): Pair<RemoteLokaState, Long>? {
        var combined: List<RemoteLokaState.RemoteAclEntry>? = null
        var newestId: Long? = null
        for (document in findStateDocuments(chatId)) {
            val state = decode(document, chatId) ?: continue
            combined = combined?.let { merge(it, state.entries) } ?: merge(emptyList(), state.entries)
            newestId = maxOf(newestId ?: 0L, document.messageId)
        }
        if (combined != null && newestId != null) {
            return RemoteLokaState(entries = combined) to newestId
        }
        // A chat history page can fail while the hinted document is still reachable.
        if (hint != null) {
            val document = runCatching { telegramClient.getDocument(chatId, hint) }.getOrNull()
            if (document != null && isAclDocument(document)) {
                decode(document, chatId)?.let { return it to document.messageId }
            }
        }
        return null
    }

    private suspend fun decode(document: RemoteDocument, chatId: Long): RemoteLokaState? {
        var localPath: String? = null
        try {
            telegramClient.downloadDocument(document.remoteFileId).collect { event ->
                if (event is TelegramDownloadEvent.Completed) localPath = event.localPath
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        val blob = localPath?.let(::File)?.takeIf { it.exists() }?.readBytes() ?: return null
        val text = unseal(blob, chatId) ?: return null
        val state = runCatching {
            json.decodeFromString(RemoteLokaState.serializer(), text)
        }.getOrNull() ?: return null
        return state.takeIf { it.version == RemoteLokaState.VERSION }
    }

    private fun isAclDocument(document: RemoteDocument): Boolean =
        document.fileName == RemoteLokaState.FILE_NAME ||
            document.caption.startsWith(RemoteLokaState.MARKER)

    private suspend fun applyEntries(
        chatId: Long,
        entries: List<RemoteLokaState.RemoteAclEntry>
    ) {
        val roles = mutableMapOf<Long, LokaRole>()
        val permissions = mutableListOf<LokaPermissionEntity>()
        val folderAccess = mutableListOf<LokaFolderAccessEntity>()

        for (entry in entries) {
            val value = entry.value ?: continue
            when {
                entry.key.startsWith(ROLE_PREFIX) -> {
                    val userId = entry.key.substring(ROLE_PREFIX.length).toLongOrNull() ?: continue
                    val role = roleOf(value)?.takeUnless { it == LokaRole.OWNER } ?: continue
                    roles[userId] = role
                }

                entry.key.startsWith(PERMISSION_PREFIX) -> {
                    val parts = entry.key.substring(PERMISSION_PREFIX.length).split('/', limit = 2)
                    if (parts.size != 2) continue
                    val role = roleOf(parts[0])?.takeUnless { it == LokaRole.OWNER } ?: continue
                    val permission = permissionOf(parts[1]) ?: continue
                    permissions += LokaPermissionEntity(
                        chatId = chatId,
                        role = role.name,
                        permission = permission.name,
                        allowed = value.toBooleanStrictOrNull() ?: continue
                    )
                }

                entry.key.startsWith(FOLDER_PREFIX) -> {
                    val body = entry.key.substring(FOLDER_PREFIX.length)
                    val divider = body.lastIndexOf('/')
                    if (divider <= 0) continue
                    val folderId = body.substring(0, divider)
                    val userId = body.substring(divider + 1).toLongOrNull() ?: continue
                    val level = levelOf(value) ?: continue
                    folderAccess += LokaFolderAccessEntity(
                        chatId = chatId,
                        folderId = folderId,
                        userId = userId,
                        level = level.name
                    )
                }
            }
        }

        val members = dao.members(chatId).associateBy { it.userId }
        for ((userId, role) in roles) {
            val row = members[userId] ?: continue
            if (roleOf(row.role) == LokaRole.OWNER) continue
            if (row.role != role.name) dao.setRole(chatId, userId, role.name)
        }

        dao.clearPermissions(chatId)
        val distinctPermissions = permissions.distinctBy { it.role to it.permission }
        if (distinctPermissions.isNotEmpty()) dao.upsertPermissions(distinctPermissions)

        dao.clearFolderAccess(chatId)
        val distinctFolderAccess = folderAccess.distinctBy { it.folderId to it.userId }
        if (distinctFolderAccess.isNotEmpty()) {
            dao.upsertFolderAccessEntries(distinctFolderAccess)
        }
    }

    private suspend fun localSnapshot(chatId: Long): Map<String, String> {
        val snapshot = mutableMapOf<String, String>()
        for (member in dao.members(chatId)) {
            val role = roleOf(member.role) ?: continue
            if (role == LokaRole.OWNER) continue
            snapshot[roleKey(member.userId)] = role.name
        }
        for (row in dao.permissions(chatId)) {
            val role = roleOf(row.role) ?: continue
            if (role == LokaRole.OWNER) continue
            val permission = permissionOf(row.permission) ?: continue
            snapshot[permissionKey(role, permission)] = row.allowed.toString()
        }
        for (row in dao.folderAccessEntries(chatId)) {
            val level = levelOf(row.level) ?: continue
            snapshot[folderKey(row.folderId, row.userId)] = level.name
        }
        return snapshot
    }

    private fun merge(
        local: List<RemoteLokaState.RemoteAclEntry>,
        remote: List<RemoteLokaState.RemoteAclEntry>
    ): List<RemoteLokaState.RemoteAclEntry> {
        val merged = local.associateBy { it.key }.toMutableMap()
        for (entry in remote) {
            val current = merged[entry.key]
            if (current == null || entry.beats(current)) {
                merged[entry.key] = entry
            }
        }
        return merged.values.sortedBy { it.key }
    }

    private fun sameEntries(
        first: List<RemoteLokaState.RemoteAclEntry>,
        second: List<RemoteLokaState.RemoteAclEntry>
    ): Boolean = first.size == second.size &&
        first.zip(second.sortedBy { it.key }).all { (a, b) -> a == b }

    private suspend fun ensuredMeta(chatId: Long): LokaAclMetaEntity {
        val existing = dao.aclMeta(chatId)
        if (existing != null && existing.deviceId.isNotBlank()) return existing
        val next = (existing ?: LokaAclMetaEntity(chatId, 0L)).copy(
            deviceId = existing?.deviceId?.takeIf { it.isNotBlank() } ?: newDeviceId()
        )
        dao.upsertAclMeta(next)
        return next
    }

    private suspend fun readEntries(meta: LokaAclMetaEntity): List<RemoteLokaState.RemoteAclEntry> {
        val encoded = meta.entries ?: return emptyList()
        return runCatching {
            json.decodeFromString(entriesSerializer, encoded)
        }.getOrDefault(emptyList())
    }

    private fun encodeEntries(entries: List<RemoteLokaState.RemoteAclEntry>): String =
        json.encodeToString(entriesSerializer, entries)

    private fun newDeviceId(): String =
        Random.nextBytes(8).joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
        }

    private fun roleKey(userId: Long) = "$ROLE_PREFIX$userId"

    private fun permissionKey(role: LokaRole, permission: LokaPermission) =
        "$PERMISSION_PREFIX${role.name}/${permission.name}"

    private fun folderKey(folderId: String, userId: Long) =
        "$FOLDER_PREFIX$folderId/$userId"

    private fun seal(payload: ByteArray, key: ByteArray): ByteArray =
        MAGIC + streamCrypto.encryptBytes(key, payload)

    private fun unseal(blob: ByteArray, chatId: Long): String? {
        if (blob.size < MAGIC.size) return null
        if (!blob.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            return null
        }
        val sealed = blob.copyOfRange(MAGIC.size, blob.size)
        val keys = listOfNotNull(
            driveKeys.ownKey(chatId),
            driveKeys.get(chatId),
            driveKeys.sharedKey()
        ).distinctBy { it.contentHashCode() }
        return keys.firstNotNullOfOrNull { key ->
            runCatching { String(streamCrypto.decryptBytes(key, sealed), Charsets.UTF_8) }
                .getOrNull()
        }
    }

    private suspend fun findStateDocuments(chatId: Long): List<RemoteDocument> {
        val found = mutableListOf<RemoteDocument>()
        var fromMessageId = 0L
        var pages = 0
        var pagesAfterFirst = 0
        while (pages++ < MAX_PAGES) {
            val page = try {
                telegramClient.fetchDocuments(chatId, fromMessageId, PAGE_SIZE)
            } catch (e: CancellationException) {
                throw e
            } catch (e: TelegramException) {
                SafeLog.w(TAG, "ACL lookup failed: ${e.code}")
                break
            } catch (e: Exception) {
                SafeLog.w(TAG, "ACL lookup failed", e)
                break
            }
            found += page.documents.filter(::isAclDocument)
            if (found.isNotEmpty() && pagesAfterFirst++ >= EXTRA_PAGES) break
            if (page.nextFromMessageId == 0L) break
            fromMessageId = page.nextFromMessageId
        }
        val newest = found.maxByOrNull { it.messageId } ?: return emptyList()
        return found
            .filter { newest.dateSeconds - it.dateSeconds <= SAME_BURST_SECONDS }
            .sortedByDescending { it.messageId }
    }

    private fun roleOf(value: String): LokaRole? =
        runCatching { LokaRole.valueOf(value) }.getOrNull()

    private fun permissionOf(value: String): LokaPermission? =
        runCatching { LokaPermission.valueOf(value) }.getOrNull()

    private fun levelOf(value: String): FolderAccessLevel? =
        runCatching { FolderAccessLevel.valueOf(value) }.getOrNull()

    private companion object {
        const val TAG = "LokaStateSync"
        val MAGIC = byteArrayOf(0x54, 0x44, 0x4C, 0x41) // "TDLA"
        const val ROLE_PREFIX = "R:"
        const val PERMISSION_PREFIX = "P:"
        const val FOLDER_PREFIX = "F:"
        const val PAGE_SIZE = 100
        const val MAX_PAGES = 200
        const val EXTRA_PAGES = 1
        const val SAME_BURST_SECONDS = 600
    }
}
