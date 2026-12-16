package app.tuloka.data.repository

import app.tuloka.core.common.AppResult
import app.tuloka.domain.model.FolderAccess
import app.tuloka.domain.model.FolderAccessLevel
import app.tuloka.domain.model.LokaAccess
import app.tuloka.domain.model.LokaMember
import app.tuloka.domain.model.LokaPermission
import app.tuloka.domain.model.LokaPolicy
import app.tuloka.domain.model.LokaRole
import app.tuloka.domain.repository.SharedLokaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** A Loka whose owner allows everything, for the tests that are not about sharing. */
internal class PermissiveLokaAccess : SharedLokaRepository {

    override fun observeMembers(chatId: Long): Flow<List<LokaMember>> = flowOf(emptyList())

    override fun observePolicy(chatId: Long): Flow<LokaPolicy> = flowOf(LokaPolicy())

    override fun observeFolderOverrides(chatId: Long): Flow<List<FolderAccess>> = flowOf(emptyList())

    override fun observeAccess(chatId: Long?, folderId: String?): Flow<LokaAccess> =
        flowOf(LokaAccess(1L, LokaRole.OWNER, LokaPermission.entries.toSet()))

    override fun observeHiddenFolders(chatId: Long?): Flow<Set<String>> = flowOf(emptySet())

    override suspend fun isEncryptionReady(chatId: Long): Boolean = true

    override suspend fun syncMembers(chatId: Long): AppResult<Int> = AppResult.Success(0)

    override suspend fun setRole(chatId: Long, userId: Long, role: LokaRole): AppResult<Unit> =
        AppResult.Success(Unit)

    override suspend fun setPermission(
        chatId: Long,
        role: LokaRole,
        permission: LokaPermission,
        allowed: Boolean
    ): AppResult<Unit> = AppResult.Success(Unit)

    override suspend fun setFolderAccess(
        chatId: Long,
        folderId: String,
        userId: Long,
        level: FolderAccessLevel?
    ): AppResult<Unit> = AppResult.Success(Unit)

    override suspend fun createInviteLink(
        chatId: Long,
        name: String,
        expiryDays: Int?
    ): AppResult<String> = AppResult.Success("")

    override suspend fun currentRole(chatId: Long): LokaRole? = LokaRole.OWNER

    override suspend fun can(
        chatId: Long?,
        permission: LokaPermission,
        folderId: String?
    ): Boolean = true
}
