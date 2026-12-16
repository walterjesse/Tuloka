package app.tuloka.domain.repository

import app.tuloka.core.common.AppResult
import app.tuloka.domain.model.FolderAccess
import app.tuloka.domain.model.FolderAccessLevel
import app.tuloka.domain.model.LokaAccess
import app.tuloka.domain.model.LokaMember
import app.tuloka.domain.model.LokaPermission
import app.tuloka.domain.model.LokaPolicy
import app.tuloka.domain.model.LokaRole
import kotlinx.coroutines.flow.Flow

/**
 * Who may do what inside a shared Loka. Membership comes from the Loka's Telegram group, the roles
 * and folder exceptions are Tuloka's own, and every check goes through here.
 */
interface SharedLokaRepository {

    fun observeMembers(chatId: Long): Flow<List<LokaMember>>

    fun observePolicy(chatId: Long): Flow<LokaPolicy>

    fun observeFolderOverrides(chatId: Long): Flow<List<FolderAccess>>

    /**
     * The folders this person may not see at all, including everything below them. Listings
     * subtract it, so a hidden folder also hides what it holds.
     */
    fun observeHiddenFolders(chatId: Long?): Flow<Set<String>>

    /**
     * The signed-in person's rights, with folder exceptions already applied. No open Loka means
     * nothing is allowed, so a screen cannot act on a guess.
     */
    fun observeAccess(chatId: Long?, folderId: String? = null): Flow<LokaAccess>

    /** True when the Loka is set to encrypt uploads and its recovery key is ready on this device. */
    suspend fun isEncryptionReady(chatId: Long): Boolean

    /** Pulls the group's members into the local mirror; returns how many are active. */
    suspend fun syncMembers(chatId: Long): AppResult<Int>

    /** Pulls newer roles and folder rules another device published, or pushes newer local ones. */
    suspend fun refreshAccess(chatId: Long) {}

    suspend fun setRole(
        chatId: Long,
        userId: Long,
        role: LokaRole
    ): AppResult<Unit>

    suspend fun setPermission(
        chatId: Long,
        role: LokaRole,
        permission: LokaPermission,
        allowed: Boolean
    ): AppResult<Unit>

    /** [level] null removes the exception and hands the folder back to the role. */
    suspend fun setFolderAccess(
        chatId: Long,
        folderId: String,
        userId: Long,
        level: FolderAccessLevel?
    ): AppResult<Unit>

    /** An invite link for the group, so someone else can join; null when Telegram refuses. */
    suspend fun createInviteLink(chatId: Long, name: String, expiryDays: Int?): AppResult<String>

    suspend fun currentRole(chatId: Long): LokaRole?

    /** False while no Loka is open, so a screen cannot act on a guess. */
    suspend fun can(
        chatId: Long?,
        permission: LokaPermission,
        folderId: String? = null
    ): Boolean
}
