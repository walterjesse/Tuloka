package app.tuloka.data.repository

import app.tuloka.core.common.AppError
import app.tuloka.core.common.AppResult
import app.tuloka.core.files.AppStoragePaths
import app.tuloka.core.media.ChannelPhotoPreparer
import app.tuloka.data.local.entity.LokaFolderAccessEntity
import app.tuloka.data.local.entity.LokaMemberEntity
import app.tuloka.data.local.entity.LokaPermissionEntity
import app.tuloka.domain.model.FolderAccessLevel
import app.tuloka.domain.model.LokaPermission
import app.tuloka.domain.model.LokaRole
import app.tuloka.domain.repository.ExclusionRepository
import app.tuloka.domain.repository.SyncRepository
import app.tuloka.testing.unused
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedLokaEncryptionGateTest {

    private val harness = SyncHarness(encrypted = true)
    private val channels = harness.database.storageChannelDao()
    private val loka = harness.database.lokaAccessDao()

    @After
    fun tearDown() = harness.close()

    @Test
    fun `turning encryption off is refused once the Loka has members or rules`() = runBlocking {
        val repository = repository()
        assertTrue(channels.byId(TEST_CHAT)!!.encryptUploads == true)

        assertTrue(repository.setEncryptUploads(TEST_CHAT, false) is AppResult.Success)
        assertFalse(channels.byId(TEST_CHAT)!!.encryptUploads == true)
        assertTrue(repository.setEncryptUploads(TEST_CHAT, true) is AppResult.Success)

        loka.upsertMembers(
            listOf(
                member(SELF, LokaRole.OWNER),
                member(9, LokaRole.MEMBER)
            )
        )
        assertRefused(repository)

        loka.clearMembers(TEST_CHAT)
        loka.upsertMembers(listOf(member(SELF, LokaRole.OWNER)))
        loka.upsertPermission(
            LokaPermissionEntity(TEST_CHAT, LokaRole.MEMBER.name, LokaPermission.UPLOAD.name, false)
        )
        assertRefused(repository)

        loka.clearPermissions(TEST_CHAT)
        loka.upsertFolderAccess(
            LokaFolderAccessEntity(TEST_CHAT, "finance", 9, FolderAccessLevel.VIEW.name)
        )
        assertRefused(repository)
    }

    private suspend fun assertRefused(repository: ChannelRepositoryImpl) {
        val result = repository.setEncryptUploads(TEST_CHAT, false)
        assertEquals(AppError.EncryptionRequired, (result as AppResult.Failure).error)
        assertTrue(channels.byId(TEST_CHAT)!!.encryptUploads == true)
    }

    private fun repository() = ChannelRepositoryImpl(
        channelDao = channels,
        telegramClient = harness.telegram,
        settingsRepository = harness.settings,
        syncRepository = unused<SyncRepository>(),
        channelOwnership = ChannelOwnership(
            harness.database.fileDao(),
            harness.database.folderDao(),
            harness.database.exclusionDao()
        ),
        exclusionRepository = unused<ExclusionRepository>(),
        photoPreparer = unused<ChannelPhotoPreparer>(),
        storagePaths = unused<AppStoragePaths>(),
        driveKeys = harness.driveKeys,
        lokaAccessDao = loka
    )

    private fun member(userId: Long, role: LokaRole) = LokaMemberEntity(
        chatId = TEST_CHAT,
        userId = userId,
        displayName = "Person $userId",
        username = null,
        role = role.name,
        status = "MEMBER",
        joinedAt = userId
    )

    private companion object {
        const val SELF = 7L
    }
}
