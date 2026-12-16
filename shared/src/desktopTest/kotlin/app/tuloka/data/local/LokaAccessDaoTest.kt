package app.tuloka.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.tuloka.data.local.database.TulokaDatabase
import app.tuloka.data.local.entity.LokaFolderAccessEntity
import app.tuloka.data.local.entity.LokaMemberEntity
import app.tuloka.data.local.entity.LokaPermissionEntity
import app.tuloka.domain.model.FolderAccessLevel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LokaAccessDaoTest {

    private val dbFile = File.createTempFile("tuloka-loka", ".db")
    private val database: TulokaDatabase = Room.databaseBuilder<TulokaDatabase>(
        name = dbFile.absolutePath
    )
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    @Test
    fun `members keep their role across a resync`() = runBlocking {
        val dao = database.lokaAccessDao()
        dao.upsertMembers(listOf(member(1, "OWNER"), member(2, "MEMBER")))

        dao.upsertMembers(listOf(member(1, "OWNER"), member(2, "VIEWER")))
        dao.setRole(1, 2, "OWNER")

        assertEquals("OWNER", dao.roleOf(1, 2))
        assertEquals(listOf(1L, 2L), dao.members(1).map { it.userId }.sorted())
        assertNull(dao.member(1, 3))
    }

    @Test
    fun `permission and folder rows overwrite instead of piling up`() = runBlocking {
        val dao = database.lokaAccessDao()
        dao.upsertPermission(LokaPermissionEntity(1, "MEMBER", "UPLOAD", true))
        dao.upsertPermission(LokaPermissionEntity(1, "MEMBER", "UPLOAD", false))
        dao.upsertFolderAccess(
            LokaFolderAccessEntity(1, "finance", 2, FolderAccessLevel.VIEW.name)
        )
        dao.upsertFolderAccess(
            LokaFolderAccessEntity(1, "finance", 2, FolderAccessLevel.NONE.name)
        )

        val permissions = dao.permissions(1)
        assertEquals(1, permissions.size)
        assertEquals(false, permissions.single().allowed)

        val folders = dao.folderAccessEntries(1)
        assertEquals(1, folders.size)
        assertEquals(FolderAccessLevel.NONE.name, folders.single().level)

        dao.deleteFolderAccess(1, "finance", 2)
        assertEquals(0, dao.folderAccessEntries(1).size)
    }

    @Test
    fun `observation sees one Loka only`() = runBlocking {
        val dao = database.lokaAccessDao()
        dao.upsertMembers(listOf(member(1, "OWNER"), member(2, "MEMBER", chatId = 2)))
        dao.upsertPermission(LokaPermissionEntity(1, "VIEWER", "DOWNLOAD", false))

        assertEquals(
            listOf("Person 1"),
            dao.observeMembers(1).first().map { it.displayName }
        )
        assertEquals(1, dao.observePermissions(1).first().size)
        assertEquals(0, dao.observeFolderAccess(2).first().size)
    }

    private fun member(userId: Long, role: String, chatId: Long = 1) = LokaMemberEntity(
        chatId = chatId,
        userId = userId,
        displayName = "Person $userId",
        username = "person$userId",
        role = role,
        status = "MEMBER",
        joinedAt = userId
    )
}
