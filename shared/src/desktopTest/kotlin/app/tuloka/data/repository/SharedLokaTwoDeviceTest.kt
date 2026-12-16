package app.tuloka.data.repository

import app.tuloka.core.common.AppResult
import app.tuloka.core.crypto.CryptoKeys
import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.core.telegram.TelegramMember
import app.tuloka.core.telegram.TelegramMemberStatus
import app.tuloka.core.telegram.TelegramUser
import app.tuloka.data.remote.telegram.RemoteLokaState
import app.tuloka.domain.model.FolderAccess
import app.tuloka.domain.model.FolderAccessLevel
import app.tuloka.domain.model.LokaPermission
import app.tuloka.domain.model.LokaRole
import app.tuloka.domain.repository.TelegramAuthRepository
import app.tuloka.testing.unused
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedLokaTwoDeviceTest {

    private val telegram = FakeTelegram()
    private val keys = mutableMapOf<String, ByteArray>()
    private val deviceA = SyncHarness(encrypted = true, remoteTelegram = telegram, keyStore = keys)
    private val deviceB = SyncHarness(encrypted = true, remoteTelegram = telegram, keyStore = keys)
    private val repoA = repository(deviceA, self = 1L)
    private val repoB = repository(deviceB, self = 2L)
    private val json = Json { ignoreUnknownKeys = true }
    private val crypto = StreamCrypto()

    @Test
    fun `two devices sync roles rules folder access and concurrent offline edits over sealed ACLs`() =
        runBlocking {
            try {
                telegram.members = listOf(
                    member(1, TelegramMemberStatus.OWNER),
                    member(2, TelegramMemberStatus.MEMBER),
                    member(3, TelegramMemberStatus.MEMBER)
                )
                assertEquals(AppResult.Success(3), repoA.syncMembers(CHAT))
                assertEquals(AppResult.Success(3), repoB.syncMembers(CHAT))
                assertEquals(LokaRole.OWNER, repoA.currentRole(CHAT))
                assertEquals(LokaRole.MEMBER, repoB.currentRole(CHAT))

                // Device A (owner) edits role, policy and folder access; each change publishes.
                assertTrue(repoA.setRole(CHAT, 2, LokaRole.ADMIN) is AppResult.Success)
                assertTrue(
                    repoA.setPermission(CHAT, LokaRole.MEMBER, LokaPermission.UPLOAD, false)
                        is AppResult.Success
                )
                assertTrue(
                    repoA.setFolderAccess(CHAT, "finance", 3, FolderAccessLevel.VIEW)
                        is AppResult.Success
                )

                // Device B pulls the encrypted document and sees every change.
                repoB.refreshAccess(CHAT)
                assertEquals(LokaRole.ADMIN, repoB.currentRole(CHAT))
                assertFalse(
                    repoB.observePolicy(CHAT).first()
                        .allows(LokaRole.MEMBER, LokaPermission.UPLOAD)
                )
                assertEquals(
                    listOf(FolderAccess("finance", 3, FolderAccessLevel.VIEW)),
                    repoB.observeFolderOverrides(CHAT).first()
                )

                // Device B (admin) changes a role, and device A sees it.
                assertTrue(repoB.setRole(CHAT, 3, LokaRole.VIEWER) is AppResult.Success)
                repoA.refreshAccess(CHAT)
                assertEquals(
                    "VIEWER",
                    deviceA.database.lokaAccessDao().roleOf(CHAT, 3)
                )

                // Offline concurrent edits on different registers must both survive.
                telegram.failUploads = true
                assertTrue(
                    repoA.setFolderAccess(CHAT, "finance", 3, FolderAccessLevel.NONE)
                        is AppResult.Success
                )
                assertTrue(
                    repoB.setPermission(CHAT, LokaRole.VIEWER, LokaPermission.DOWNLOAD, false)
                        is AppResult.Success
                )
                telegram.failUploads = false

                repoB.refreshAccess(CHAT)
                repoA.refreshAccess(CHAT)
                repoB.refreshAccess(CHAT)

                for ((device, harness) in listOf(repoA to deviceA, repoB to deviceB)) {
                    assertEquals(
                        listOf(FolderAccess("finance", 3, FolderAccessLevel.NONE)),
                        device.observeFolderOverrides(CHAT).first()
                    )
                    assertFalse(
                        device.observePolicy(CHAT).first()
                            .allows(LokaRole.VIEWER, LokaPermission.DOWNLOAD)
                    )
                    assertEquals("VIEWER", harness.database.lokaAccessDao().roleOf(CHAT, 3))
                }

                // A real conflict on the same register resolves the same deterministic way on
                // both devices from the logical clock and device id, not the wall clock.
                val metaA = deviceA.database.lokaAccessDao().aclMeta(CHAT)!!
                val metaB = deviceB.database.lokaAccessDao().aclMeta(CHAT)!!
                val aWins = metaA.deviceId > metaB.deviceId
                telegram.failUploads = true
                assertTrue(
                    repoA.setFolderAccess(CHAT, "finance", 3, FolderAccessLevel.FULL)
                        is AppResult.Success
                )
                assertTrue(
                    repoB.setFolderAccess(CHAT, "finance", 3, FolderAccessLevel.VIEW)
                        is AppResult.Success
                )
                telegram.failUploads = false
                repoA.refreshAccess(CHAT)
                repoB.refreshAccess(CHAT)
                repoA.refreshAccess(CHAT)
                repoB.refreshAccess(CHAT)
                val expected = if (aWins) FolderAccessLevel.FULL else FolderAccessLevel.VIEW
                assertEquals(
                    listOf(FolderAccess("finance", 3, expected)),
                    repoA.observeFolderOverrides(CHAT).first()
                )
                assertEquals(
                    listOf(FolderAccess("finance", 3, expected)),
                    repoB.observeFolderOverrides(CHAT).first()
                )

                // Every ACL document that went to the chat was sealed and decryptable.
                val aclUploads = telegram.uploadBytes.filter {
                    it.first == RemoteLokaState.FILE_NAME
                }
                assertTrue(aclUploads.isNotEmpty())
                val magic = byteArrayOf(0x54, 0x44, 0x4C, 0x41)
                val key = keys[CryptoKeys.CONTENT]!!
                aclUploads.forEach { (_, bytes) ->
                    assertTrue(bytes.copyOfRange(0, magic.size).contentEquals(magic))
                    val plain = crypto.decryptBytes(key, bytes.copyOfRange(magic.size, bytes.size))
                    val state = json.decodeFromString(
                        RemoteLokaState.serializer(),
                        plain.decodeToString()
                    )
                    assertEquals(RemoteLokaState.VERSION, state.version)
                    assertTrue(
                        runCatching {
                            json.decodeFromString(
                                RemoteLokaState.serializer(),
                                bytes.decodeToString()
                            )
                        }.isFailure
                    )
                }
            } finally {
                deviceA.close()
                deviceB.close()
            }
        }

    private fun repository(harness: SyncHarness, self: Long) = SharedLokaRepositoryImpl(
        harness.database.lokaAccessDao(),
        harness.database.folderDao(),
        harness.telegram,
        auth(self),
        harness.lokaState,
        harness.driveKeys
    )

    private fun auth(self: Long) = object : TelegramAuthRepository by unused() {
        override suspend fun getCurrentUser(): AppResult<TelegramUser> = AppResult.Success(
            TelegramUser(
                id = self,
                firstName = "Device $self",
                lastName = "",
                username = null,
                phoneNumber = "1",
                isPremium = false
            )
        )
    }

    private fun member(userId: Long, status: TelegramMemberStatus) = TelegramMember(
        userId = userId,
        displayName = "Person $userId",
        username = null,
        status = status,
        joinedAt = userId
    )

    private companion object {
        const val CHAT = TEST_CHAT
    }
}
