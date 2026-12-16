package app.tuloka.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.tuloka.data.local.entity.LokaAclMetaEntity
import app.tuloka.data.local.entity.LokaFolderAccessEntity
import app.tuloka.data.local.entity.LokaMemberEntity
import app.tuloka.data.local.entity.LokaPermissionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LokaAccessDao {

    @Query("SELECT * FROM loka_members WHERE chatId = :chatId ORDER BY role, displayName")
    fun observeMembers(chatId: Long): Flow<List<LokaMemberEntity>>

    @Query("SELECT * FROM loka_members WHERE chatId = :chatId")
    suspend fun members(chatId: Long): List<LokaMemberEntity>

    @Query("SELECT * FROM loka_members WHERE chatId = :chatId AND userId = :userId")
    suspend fun member(chatId: Long, userId: Long): LokaMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembers(members: List<LokaMemberEntity>)

    @Query("DELETE FROM loka_members WHERE chatId = :chatId")
    suspend fun clearMembers(chatId: Long)

    @Query("UPDATE loka_members SET role = :role WHERE chatId = :chatId AND userId = :userId")
    suspend fun setRole(chatId: Long, userId: Long, role: String)

    @Query(
        "UPDATE loka_members SET status = 'LEFT' WHERE chatId = :chatId AND userId = :userId"
    )
    suspend fun markLeft(chatId: Long, userId: Long)

    @Query("SELECT role FROM loka_members WHERE chatId = :chatId AND userId = :userId")
    suspend fun roleOf(chatId: Long, userId: Long): String?

    @Query("SELECT * FROM loka_permissions WHERE chatId = :chatId")
    fun observePermissions(chatId: Long): Flow<List<LokaPermissionEntity>>

    @Query("SELECT * FROM loka_permissions WHERE chatId = :chatId")
    suspend fun permissions(chatId: Long): List<LokaPermissionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPermission(permission: LokaPermissionEntity)

    @Query("DELETE FROM loka_permissions WHERE chatId = :chatId")
    suspend fun clearPermissions(chatId: Long)

    @Query("SELECT * FROM loka_folder_access WHERE chatId = :chatId")
    fun observeFolderAccess(chatId: Long): Flow<List<LokaFolderAccessEntity>>

    @Query("SELECT * FROM loka_folder_access WHERE chatId = :chatId")
    suspend fun folderAccessEntries(chatId: Long): List<LokaFolderAccessEntity>

    @Query(
        """SELECT * FROM loka_folder_access
            WHERE chatId = :chatId AND folderId = :folderId AND userId = :userId"""
    )
    suspend fun folderAccess(
        chatId: Long,
        folderId: String,
        userId: Long
    ): LokaFolderAccessEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolderAccess(access: LokaFolderAccessEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolderAccessEntries(entries: List<LokaFolderAccessEntity>)

    @Query(
        """DELETE FROM loka_folder_access
            WHERE chatId = :chatId AND folderId = :folderId AND userId = :userId"""
    )
    suspend fun deleteFolderAccess(chatId: Long, folderId: String, userId: Long)

    @Query("DELETE FROM loka_folder_access WHERE chatId = :chatId")
    suspend fun clearFolderAccess(chatId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPermissions(permissions: List<LokaPermissionEntity>)

    @Query("SELECT * FROM loka_acl_meta WHERE chatId = :chatId")
    suspend fun aclMeta(chatId: Long): LokaAclMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAclMeta(meta: LokaAclMetaEntity)
}
