package app.tuloka.data.repository

import app.tuloka.core.common.AppError
import app.tuloka.core.common.AppResult
import app.tuloka.core.crypto.DriveKeys
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.core.telegram.TelegramMemberStatus
import app.tuloka.data.local.dao.FolderDao
import app.tuloka.data.local.dao.LokaAccessDao
import app.tuloka.data.local.entity.LokaFolderAccessEntity
import app.tuloka.data.local.entity.FolderEntity
import app.tuloka.data.local.entity.LokaMemberEntity
import app.tuloka.data.local.entity.LokaPermissionEntity
import app.tuloka.domain.model.FolderAccess
import app.tuloka.domain.model.FolderAccessLevel
import app.tuloka.domain.model.LokaAccess
import app.tuloka.domain.model.LokaMember
import app.tuloka.domain.model.LokaPermission
import app.tuloka.domain.model.LokaPolicy
import app.tuloka.domain.model.LokaRole
import app.tuloka.domain.model.LokaTelegramStatus
import app.tuloka.domain.model.effectivePermissions
import app.tuloka.domain.repository.LokaStateSync
import app.tuloka.domain.repository.SharedLokaRepository
import app.tuloka.domain.repository.TelegramAuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class SharedLokaRepositoryImpl(
    private val dao: LokaAccessDao,
    private val folderDao: FolderDao,
    private val telegramClient: TelegramClient,
    private val telegramAuthRepository: TelegramAuthRepository,
    private val stateSync: LokaStateSync,
    private val driveKeys: DriveKeys
) : SharedLokaRepository {

    private suspend fun encryptionReady(chatId: Long): Boolean =
        runCatching { driveKeys.shouldEncrypt(chatId) }.getOrDefault(false)

    override suspend fun isEncryptionReady(chatId: Long): Boolean = encryptionReady(chatId)

    override fun observeMembers(chatId: Long): Flow<List<LokaMember>> =
        dao.observeMembers(chatId).map { rows -> rows.map { it.toDomain() } }

    override fun observePolicy(chatId: Long): Flow<LokaPolicy> =
        dao.observePermissions(chatId).map(::policyOf)

    override fun observeFolderOverrides(chatId: Long): Flow<List<FolderAccess>> =
        dao.observeFolderAccess(chatId).map { rows ->
            rows.map { FolderAccess(it.folderId, it.userId, it.level.toLevel()) }
        }

    override fun observeAccess(chatId: Long?, folderId: String?): Flow<LokaAccess> = flow {
        if (chatId == null) {
            emit(LokaAccess.NONE)
            return@flow
        }
        val selfId = selfUserId()
        emitAll(
            combine(
                dao.observeMembers(chatId),
                dao.observePermissions(chatId),
                dao.observeFolderAccess(chatId)
            ) { members, permissions, folders ->
                accessOf(selfId, members.map { it.toDomain() }, policyOf(permissions), folders, folderId)
            }
        )
    }

    override fun observeHiddenFolders(chatId: Long?): Flow<Set<String>> = flow {
        if (chatId == null) {
            emit(emptySet())
            return@flow
        }
        val selfId = selfUserId()
        emitAll(
            combine(
                dao.observeMembers(chatId),
                dao.observeFolderAccess(chatId),
                folderDao.observeAllFolders(chatId)
            ) { members, overrides, folders ->
                val self = members.firstOrNull { it.userId == selfId }
                // Nobody is restricted before the first sync, and the owner never is.
                if (members.isEmpty() || self?.role?.toRole() == LokaRole.OWNER) {
                    emptySet()
                } else {
                    val blocked = overrides
                        .filter { it.userId == selfId && it.level.toLevel() == FolderAccessLevel.NONE }
                        .mapTo(mutableSetOf()) { it.folderId }
                    if (blocked.isEmpty()) emptySet() else hiddenTree(blocked, folders)
                }
            }
        )
    }

    override suspend fun syncMembers(chatId: Long): AppResult<Int> {
        val remote = runCatching { telegramClient.chatMembers(chatId) }.getOrNull()
            ?: return AppResult.Failure(AppError.NetworkUnavailable)
        // An empty answer means Telegram did not tell us; it must not look like a group whose
        // members all left, nor as a missing Loka.
        if (remote.isEmpty()) return AppResult.Failure(AppError.NetworkUnavailable)
        val known = dao.members(chatId).associateBy { it.userId }
        val rows = remote.map { member ->
            LokaMemberEntity(
                chatId = chatId,
                userId = member.userId,
                displayName = member.displayName,
                username = member.username,
                role = known[member.userId]?.role ?: member.status.defaultRole().name,
                status = member.status.name,
                joinedAt = member.joinedAt
            )
        }
        dao.upsertMembers(rows)
        // Clients return the whole group (paging through Telegram pages themselves) or fail
        // without a partial list, so anyone the mirror knew and the answer no longer names has
        // left. The row stays, so a re-join finds their old role again.
        val present = remote.mapTo(mutableSetOf()) { it.userId }
        known.values
            .filter { it.userId !in present && it.status != TelegramMemberStatus.LEFT.name }
            .forEach { dao.markLeft(chatId, it.userId) }
        stateSync.sync(chatId)
        return AppResult.Success(rows.count { it.status != TelegramMemberStatus.LEFT.name })
    }

    override suspend fun refreshAccess(chatId: Long) {
        stateSync.sync(chatId)
    }

    override suspend fun setRole(chatId: Long, userId: Long, role: LokaRole): AppResult<Unit> {
        if (!encryptionReady(chatId)) return AppResult.Failure(AppError.EncryptionRequired)
        stateSync.sync(chatId)
        // The same right that guards the policy guards who may hand out roles.
        if (!can(chatId, LokaPermission.MANAGE_ROLES)) {
            return AppResult.Failure(AppError.PermissionDenied("roles"))
        }
        val actor = currentRole(chatId)
            ?: return AppResult.Failure(AppError.PermissionDenied("roles"))
        val target = dao.member(chatId, userId)?.role?.toRole()
            ?: return AppResult.Failure(AppError.NotFound)
        // Exactly one owner: promoting would create an owner nobody can ever demote again.
        if (target == LokaRole.OWNER || role == LokaRole.OWNER) {
            return AppResult.Failure(AppError.PermissionDenied("owner"))
        }
        if (!actor.canChangeRole(target) || !actor.canChangeRole(role)) {
            return AppResult.Failure(AppError.PermissionDenied("roles"))
        }
        dao.setRole(chatId, userId, role.name)
        stateSync.changed(chatId)
        return AppResult.Success(Unit)
    }

    override suspend fun setPermission(
        chatId: Long,
        role: LokaRole,
        permission: LokaPermission,
        allowed: Boolean
    ): AppResult<Unit> {
        if (!encryptionReady(chatId)) return AppResult.Failure(AppError.EncryptionRequired)
        stateSync.sync(chatId)
        if (!can(chatId, LokaPermission.MANAGE_ROLES)) {
            return AppResult.Failure(AppError.PermissionDenied("policy"))
        }
        if (role == LokaRole.OWNER) return AppResult.Failure(AppError.PermissionDenied("owner"))
        dao.upsertPermission(LokaPermissionEntity(chatId, role.name, permission.name, allowed))
        stateSync.changed(chatId)
        return AppResult.Success(Unit)
    }

    override suspend fun setFolderAccess(
        chatId: Long,
        folderId: String,
        userId: Long,
        level: FolderAccessLevel?
    ): AppResult<Unit> {
        if (!encryptionReady(chatId)) return AppResult.Failure(AppError.EncryptionRequired)
        stateSync.sync(chatId)
        if (!can(chatId, LokaPermission.MANAGE_ROLES)) {
            return AppResult.Failure(AppError.PermissionDenied("folder"))
        }
        if (level == null) {
            dao.deleteFolderAccess(chatId, folderId, userId)
        } else {
            dao.upsertFolderAccess(LokaFolderAccessEntity(chatId, folderId, userId, level.name))
        }
        stateSync.changed(chatId)
        return AppResult.Success(Unit)
    }

    override suspend fun createInviteLink(
        chatId: Long,
        name: String,
        expiryDays: Int?
    ): AppResult<String> {
        if (!encryptionReady(chatId)) return AppResult.Failure(AppError.EncryptionRequired)
        if (!can(chatId, LokaPermission.INVITE)) {
            return AppResult.Failure(AppError.PermissionDenied("invite"))
        }
        val link = runCatching {
            telegramClient.createInviteLink(chatId, name, expiryDays)
        }.getOrNull() ?: return AppResult.Failure(AppError.Unknown("invite"))
        return AppResult.Success(link)
    }

    override suspend fun currentRole(chatId: Long): LokaRole? {
        val selfId = selfUserId() ?: return null
        return dao.roleOf(chatId, selfId)?.toRole()
    }

    override suspend fun can(
        chatId: Long?,
        permission: LokaPermission,
        folderId: String?
    ): Boolean {
        if (chatId == null) return false
        return accessOf(
            selfUserId(),
            dao.members(chatId).map { it.toDomain() },
            policyOf(dao.permissions(chatId)),
            dao.folderAccessEntries(chatId),
            folderId
        ).allows(permission)
    }

    private suspend fun selfUserId(): Long? = runCatching {
        telegramAuthRepository.getCurrentUser().getOrNull()?.id
    }.getOrNull()

    private suspend fun accessOf(
        selfId: Long?,
        members: List<LokaMember>,
        policy: LokaPolicy,
        folders: List<LokaFolderAccessEntity>,
        folderId: String?
    ): LokaAccess {
        // A Loka nobody has shared yet has no member rows. Refusing everything there locked the
        // owner out of their own files after upgrading, so no rows means "not yet restricted".
        if (members.isEmpty()) {
            return LokaAccess(selfId, LokaRole.OWNER, LokaPermission.entries.toSet())
        }
        val self = members.firstOrNull { it.userId == selfId }
        val role = self?.role
        // The owner keeps every right everywhere: an exception on someone else's folder could
        // otherwise lock them out of the Loka they own.
        if (role == LokaRole.OWNER) {
            return LokaAccess(selfId, role, policy.permissionsOf(role))
        }
        // The nearest exception on the way to the root wins, so hiding a folder hides its tree and
        // a folder handed back to FULL only lifts that one.
        val override = ancestorsOf(folderId).firstNotNullOfOrNull { id ->
            folders.firstOrNull { it.folderId == id && it.userId == selfId }
        }?.let { FolderAccess(it.folderId, it.userId, it.level.toLevel()) }
        return LokaAccess(selfId, role, effectivePermissions(role, policy, override))
    }

    /** The folder and its parents, nearest first, so an exception can be inherited. */
    private suspend fun ancestorsOf(folderId: String?): List<String> {
        if (folderId == null) return emptyList()
        // The folder names itself even when no row exists yet, so an exception set before a sync
        // still applies.
        val ids = mutableListOf(folderId)
        var current = folderDao.byId(folderId)?.parentId?.let { folderDao.byId(it) }
        while (current != null && ids.size < MAX_FOLDER_DEPTH) {
            ids += current.id
            current = current.parentId?.let { folderDao.byId(it) }
        }
        return ids
    }

    /** Every folder that is blocked or sits below a blocked one. */
    private fun hiddenTree(blocked: Set<String>, folders: List<FolderEntity>): Set<String> {
        val parentOf = folders.associate { it.id to it.parentId }
        return folders.filter { folder ->
            var id: String? = folder.id
            var depth = 0
            var hidden = false
            while (id != null && depth++ < MAX_FOLDER_DEPTH) {
                if (id in blocked) {
                    hidden = true
                    break
                }
                id = parentOf[id]
            }
            hidden
        }.mapTo(mutableSetOf()) { it.id }
    }

    private fun policyOf(rows: List<LokaPermissionEntity>): LokaPolicy {
        val allowed = LokaPolicy.defaults().toMutableMap()
        rows.forEach { row ->
            val role = row.role.toRole() ?: return@forEach
            val permission = row.permission.toPermission() ?: return@forEach
            val rights = allowed[role].orEmpty().toMutableSet()
            if (row.allowed) rights.add(permission) else rights.remove(permission)
            allowed[role] = rights
        }
        return LokaPolicy(allowed)
    }

    private companion object {
        /** Folder chains are a tree; this keeps a corrupt parent loop from spinning forever. */
        const val MAX_FOLDER_DEPTH = 64

        fun TelegramMemberStatus.defaultRole(): LokaRole = when (this) {
            TelegramMemberStatus.OWNER -> LokaRole.OWNER
            TelegramMemberStatus.ADMINISTRATOR -> LokaRole.ADMIN
            else -> LokaRole.MEMBER
        }
    }
}

internal fun LokaMemberEntity.toDomain(): LokaMember = LokaMember(
    userId = userId,
    displayName = displayName,
    username = username,
    role = role.toRole() ?: LokaRole.MEMBER,
    status = runCatching { LokaTelegramStatus.valueOf(status) }
        .getOrDefault(LokaTelegramStatus.UNKNOWN),
    joinedAt = joinedAt
)

internal fun String?.toRole(): LokaRole? =
    this?.let { runCatching { LokaRole.valueOf(it) }.getOrNull() }

internal fun String?.toPermission(): LokaPermission? =
    this?.let { runCatching { LokaPermission.valueOf(it) }.getOrNull() }

internal fun String.toLevel(): FolderAccessLevel =
    runCatching { FolderAccessLevel.valueOf(this) }.getOrDefault(FolderAccessLevel.FULL)
