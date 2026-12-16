package app.tuloka.data.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.tuloka.core.common.AppError
import app.tuloka.core.common.AppResult
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.core.telegram.TelegramMember
import app.tuloka.core.telegram.TelegramMemberStatus
import app.tuloka.core.telegram.TelegramUser
import app.tuloka.data.local.database.TulokaDatabase
import app.tuloka.data.local.entity.FolderEntity
import app.tuloka.data.local.entity.LokaFolderAccessEntity
import app.tuloka.data.local.entity.LokaMemberEntity
import app.tuloka.domain.model.FolderAccessLevel
import app.tuloka.domain.model.LokaPermission
import app.tuloka.domain.model.LokaRole
import app.tuloka.domain.model.UserPreferences
import app.tuloka.domain.repository.LokaStateSync
import app.tuloka.domain.repository.TelegramAuthRepository
import app.tuloka.testing.sharedKeyChannels
import app.tuloka.testing.testDriveKeys
import app.tuloka.testing.unused
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedLokaRepositoryTest {

    private val dbFile = File.createTempFile("tuloka-shared", ".db")
    private val database: TulokaDatabase = Room.databaseBuilder<TulokaDatabase>(
        name = dbFile.absolutePath
    )
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

    private val telegram = object : TelegramClient by unused() {
        var members: List<TelegramMember> = emptyList()
        var inviteLink: String? = null

        override suspend fun chatMembers(chatId: Long): List<TelegramMember> = members

        override suspend fun createInviteLink(
            chatId: Long,
            name: String,
            expiryDays: Int?
        ): String? = inviteLink
    }

    private val auth = object : TelegramAuthRepository by unused() {
        override suspend fun getCurrentUser(): AppResult<TelegramUser> = AppResult.Success(
            TelegramUser(
                id = SELF,
                firstName = "Me",
                lastName = "",
                username = null,
                phoneNumber = "1",
                isPremium = false
            )
        )
    }

    private val settings = FakeSettings(
        UserPreferences(
            storageChatId = CHAT,
            encryptFiles = true,
            keyBackupCreated = true
        )
    )
    private val driveKeys = testDriveKeys(
        settings = settings,
        channelDao = sharedKeyChannels(setOf(CHAT))
    )

    private val stateSync = object : LokaStateSync {
        var syncs = 0
        var changes = 0
        override suspend fun sync(chatId: Long) {
            syncs++
        }

        override suspend fun changed(chatId: Long) {
            changes++
        }
    }

    private val repository = SharedLokaRepositoryImpl(
        database.lokaAccessDao(),
        database.folderDao(),
        telegram,
        auth,
        stateSync,
        driveKeys
    )

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    @Test
    fun `the group creator becomes the owner and everyone else a member`() = runBlocking {
        telegram.members = listOf(
            member(SELF, TelegramMemberStatus.OWNER),
            member(9, TelegramMemberStatus.MEMBER)
        )

        assertEquals(AppResult.Success(2), repository.syncMembers(CHAT))
        assertEquals(LokaRole.OWNER, repository.currentRole(CHAT))
        assertEquals(
            LokaRole.MEMBER,
            database.lokaAccessDao().members(CHAT).first { it.userId == 9L }.role.toRole()
        )
    }

    @Test
    fun `a resync keeps the role an admin handed out`() = runBlocking {
        telegram.members = listOf(member(SELF, TelegramMemberStatus.OWNER))
        repository.syncMembers(CHAT)
        database.lokaAccessDao().upsertMembers(
            listOf(memberEntity(9, LokaRole.ADMIN.name, TelegramMemberStatus.MEMBER.name))
        )

        telegram.members = listOf(
            member(SELF, TelegramMemberStatus.OWNER),
            member(9, TelegramMemberStatus.MEMBER)
        )
        repository.syncMembers(CHAT)

        assertEquals("ADMIN", database.lokaAccessDao().roleOf(CHAT, 9))
    }

    @Test
    fun `an admin cannot touch the owner or another admin`() = runBlocking {
        database.lokaAccessDao().upsertMembers(
            listOf(
                memberEntity(SELF, LokaRole.ADMIN.name, TelegramMemberStatus.ADMINISTRATOR.name),
                memberEntity(8, LokaRole.OWNER.name, TelegramMemberStatus.OWNER.name),
                memberEntity(9, LokaRole.MEMBER.name, TelegramMemberStatus.MEMBER.name)
            )
        )

        val owner = repository.setRole(CHAT, 8, LokaRole.MEMBER)
        val peer = repository.setRole(CHAT, 9, LokaRole.VIEWER)

        assertEquals(AppError.PermissionDenied("owner"), (owner as AppResult.Failure).error)
        assertTrue(peer is AppResult.Success)
    }

    @Test
    fun `sharing changes are refused while encryption is not ready`() = runBlocking {
        database.lokaAccessDao().upsertMembers(
            listOf(
                memberEntity(SELF, LokaRole.OWNER.name, TelegramMemberStatus.OWNER.name),
                memberEntity(9, LokaRole.MEMBER.name, TelegramMemberStatus.MEMBER.name)
            )
        )
        telegram.inviteLink = "https://t.me/+test"
        settings.update { it.copy(keyBackupCreated = false) }
        val syncsBefore = stateSync.syncs
        val changesBefore = stateSync.changes

        assertFalse(repository.isEncryptionReady(CHAT))
        val role = repository.setRole(CHAT, 9, LokaRole.VIEWER)
        val permission = repository.setPermission(
            CHAT,
            LokaRole.MEMBER,
            LokaPermission.UPLOAD,
            false
        )
        val folder = repository.setFolderAccess(
            CHAT,
            "finance",
            9,
            FolderAccessLevel.VIEW
        )
        val invite = repository.createInviteLink(CHAT, "Tuloka", 30)

        assertEquals(AppError.EncryptionRequired, (role as AppResult.Failure).error)
        assertEquals(AppError.EncryptionRequired, (permission as AppResult.Failure).error)
        assertEquals(AppError.EncryptionRequired, (folder as AppResult.Failure).error)
        assertEquals(AppError.EncryptionRequired, (invite as AppResult.Failure).error)
        assertEquals("MEMBER", database.lokaAccessDao().roleOf(CHAT, 9))
        assertTrue(database.lokaAccessDao().permissions(CHAT).isEmpty())
        assertTrue(database.lokaAccessDao().folderAccessEntries(CHAT).isEmpty())
        assertEquals(syncsBefore, stateSync.syncs)
        assertEquals(changesBefore, stateSync.changes)

        settings.update { it.copy(keyBackupCreated = true) }
        assertTrue(repository.isEncryptionReady(CHAT))
        assertEquals(
            AppResult.Success("https://t.me/+test"),
            repository.createInviteLink(CHAT, "Tuloka", 30)
        )
    }

    @Test
    fun `a folder exception decides what the person may do inside it`() = runBlocking {
        database.lokaAccessDao().upsertMembers(
            listOf(memberEntity(SELF, LokaRole.MEMBER.name, TelegramMemberStatus.MEMBER.name))
        )

        assertTrue(repository.can(CHAT, LokaPermission.UPLOAD))
        assertTrue(repository.can(CHAT, LokaPermission.UPLOAD, "finance"))

        database.lokaAccessDao().upsertFolderAccess(
            LokaFolderAccessEntity(CHAT, "finance", SELF, FolderAccessLevel.VIEW.name)
        )
        assertFalse(repository.can(CHAT, LokaPermission.UPLOAD, "finance"))
        assertTrue(repository.can(CHAT, LokaPermission.VIEW_FILES, "finance"))

        database.lokaAccessDao().upsertFolderAccess(
            LokaFolderAccessEntity(CHAT, "finance", SELF, FolderAccessLevel.NONE.name)
        )
        assertFalse(repository.can(CHAT, LokaPermission.VIEW_FILES, "finance"))

        database.lokaAccessDao().deleteFolderAccess(CHAT, "finance", SELF)
        assertTrue(repository.can(CHAT, LokaPermission.UPLOAD, "finance"))
    }

    @Test
    fun `only a role manager may restrict a folder`() = runBlocking {
        database.lokaAccessDao().upsertMembers(
            listOf(memberEntity(SELF, LokaRole.MEMBER.name, TelegramMemberStatus.MEMBER.name))
        )

        val denied = repository.setFolderAccess(CHAT, "finance", 9, FolderAccessLevel.VIEW)

        assertEquals(AppError.PermissionDenied("folder"), (denied as AppResult.Failure).error)
    }

    @Test
    fun `with no Loka open nothing is allowed`() = runBlocking {
        assertFalse(repository.can(null, LokaPermission.VIEW_FILES))
    }

    @Test
    fun `a Loka nobody has shared yet still belongs to the signed-in person`() = runBlocking {
        // Upgrading from 1.2.0 leaves the member tables empty; refusing there locked the owner out.
        assertTrue(repository.can(CHAT, LokaPermission.UPLOAD))
        assertTrue(repository.can(CHAT, LokaPermission.DELETE))
        assertTrue(repository.can(CHAT, LokaPermission.DOWNLOAD))
    }

    @Test
    fun `an admin without the role right cannot change roles`() = runBlocking {
        database.lokaAccessDao().upsertMembers(
            listOf(
                memberEntity(SELF, LokaRole.ADMIN.name, TelegramMemberStatus.ADMINISTRATOR.name),
                memberEntity(9, LokaRole.MEMBER.name, TelegramMemberStatus.MEMBER.name)
            )
        )
        repository.setPermission(CHAT, LokaRole.ADMIN, LokaPermission.MANAGE_ROLES, false)

        val denied = repository.setRole(CHAT, 9, LokaRole.VIEWER)

        assertEquals(AppError.PermissionDenied("roles"), (denied as AppResult.Failure).error)
    }

    @Test
    fun `nobody can be promoted to owner`() = runBlocking {
        database.lokaAccessDao().upsertMembers(
            listOf(
                memberEntity(SELF, LokaRole.OWNER.name, TelegramMemberStatus.OWNER.name),
                memberEntity(9, LokaRole.MEMBER.name, TelegramMemberStatus.MEMBER.name)
            )
        )

        val denied = repository.setRole(CHAT, 9, LokaRole.OWNER)

        assertEquals(AppError.PermissionDenied("owner"), (denied as AppResult.Failure).error)
        assertEquals("MEMBER", database.lokaAccessDao().roleOf(CHAT, 9))
    }

    @Test
    fun `someone missing from a sync is marked as having left`() = runBlocking {
        telegram.members = listOf(
            member(SELF, TelegramMemberStatus.OWNER),
            member(9, TelegramMemberStatus.MEMBER)
        )
        repository.syncMembers(CHAT)

        telegram.members = listOf(member(SELF, TelegramMemberStatus.OWNER))
        assertEquals(AppResult.Success(1), repository.syncMembers(CHAT))

        assertEquals(
            TelegramMemberStatus.LEFT.name,
            database.lokaAccessDao().member(CHAT, 9)?.status
        )
        assertEquals("MEMBER", database.lokaAccessDao().roleOf(CHAT, 9))
    }

    @Test
    fun `an empty group answer is a network problem and keeps everyone`() = runBlocking {
        telegram.members = listOf(
            member(SELF, TelegramMemberStatus.OWNER),
            member(9, TelegramMemberStatus.MEMBER)
        )
        repository.syncMembers(CHAT)

        telegram.members = emptyList()
        val result = repository.syncMembers(CHAT)

        assertEquals(
            AppError.NetworkUnavailable,
            (result as AppResult.Failure).error
        )
        assertEquals(
            TelegramMemberStatus.MEMBER.name,
            database.lokaAccessDao().member(CHAT, 9)?.status
        )
    }

    @Test
    fun `a group larger than 200 members syncs completely`() = runBlocking {
        val all = listOf(member(SELF, TelegramMemberStatus.OWNER)) +
            (100L until 349L).map { member(it, TelegramMemberStatus.MEMBER) }
        telegram.members = all

        assertEquals(AppResult.Success(all.size), repository.syncMembers(CHAT))
        assertEquals(all.size, database.lokaAccessDao().members(CHAT).size)
        assertEquals("MEMBER", database.lokaAccessDao().roleOf(CHAT, 348))
    }

    @Test
    fun `changing a role syncs first and publishes the change`() = runBlocking {
        database.lokaAccessDao().upsertMembers(
            listOf(
                memberEntity(SELF, LokaRole.OWNER.name, TelegramMemberStatus.OWNER.name),
                memberEntity(9, LokaRole.MEMBER.name, TelegramMemberStatus.MEMBER.name)
            )
        )
        val syncsBefore = stateSync.syncs
        val changesBefore = stateSync.changes

        assertTrue(repository.setRole(CHAT, 9, LokaRole.VIEWER) is AppResult.Success)

        assertEquals(syncsBefore + 1, stateSync.syncs)
        assertEquals(changesBefore + 1, stateSync.changes)
    }

    @Test
    fun `a hidden folder hides everything below it too`() = runBlocking {
        database.lokaAccessDao().upsertMembers(
            listOf(memberEntity(SELF, LokaRole.MEMBER.name, TelegramMemberStatus.MEMBER.name))
        )
        database.folderDao().upsert(folder("a", parentId = null))
        database.folderDao().upsert(folder("b", parentId = "a"))
        database.folderDao().upsert(folder("c", parentId = null))
        database.lokaAccessDao().upsertFolderAccess(
            LokaFolderAccessEntity(CHAT, "a", SELF, FolderAccessLevel.NONE.name)
        )

        assertFalse(repository.can(CHAT, LokaPermission.VIEW_FILES, "b"))
        assertEquals(setOf("a", "b"), repository.observeHiddenFolders(CHAT).first())
    }

    @Test
    fun `the owner is never restricted by a folder exception`() = runBlocking {
        database.lokaAccessDao().upsertMembers(
            listOf(memberEntity(SELF, LokaRole.OWNER.name, TelegramMemberStatus.OWNER.name))
        )
        database.folderDao().upsert(folder("a", parentId = null))
        database.lokaAccessDao().upsertFolderAccess(
            LokaFolderAccessEntity(CHAT, "a", SELF, FolderAccessLevel.NONE.name)
        )

        assertTrue(repository.can(CHAT, LokaPermission.UPLOAD, "a"))
        assertTrue(repository.observeHiddenFolders(CHAT).first().isEmpty())
    }

    private fun folder(id: String, parentId: String?) = FolderEntity(
        id = id,
        chatId = CHAT,
        parentId = parentId,
        name = id,
        createdAt = 1L,
        modifiedAt = 1L
    )

    private fun member(userId: Long, status: TelegramMemberStatus) = TelegramMember(
        userId = userId,
        displayName = "Person $userId",
        username = null,
        status = status,
        joinedAt = userId
    )

    private fun memberEntity(userId: Long, role: String, status: String) = LokaMemberEntity(
        chatId = CHAT,
        userId = userId,
        displayName = "Person $userId",
        username = null,
        role = role,
        status = status,
        joinedAt = userId
    )

    private companion object {
        const val CHAT = 42L
        const val SELF = 7L
    }
}
