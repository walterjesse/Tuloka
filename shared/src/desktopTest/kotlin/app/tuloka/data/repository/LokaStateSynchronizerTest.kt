package app.tuloka.data.repository

import app.tuloka.core.crypto.CryptoKeys
import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.data.local.entity.LokaAclMetaEntity
import app.tuloka.data.local.entity.LokaFolderAccessEntity
import app.tuloka.data.local.entity.LokaMemberEntity
import app.tuloka.data.local.entity.LokaPermissionEntity
import app.tuloka.data.remote.telegram.RemoteLokaState
import app.tuloka.domain.model.FolderAccessLevel
import app.tuloka.domain.model.LokaPermission
import app.tuloka.domain.model.LokaRole
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LokaStateSynchronizerTest {

    private val harness = SyncHarness(encrypted = true)
    private val dao = harness.database.lokaAccessDao()
    private val crypto = StreamCrypto()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val entriesSerializer = ListSerializer(RemoteLokaState.RemoteAclEntry.serializer())
    private val sync = LokaStateSynchronizer(
        storagePaths = harness.storagePaths,
        telegramClient = harness.telegram,
        dao = dao,
        streamCrypto = crypto,
        driveKeys = harness.driveKeys
    )

    @After
    fun tearDown() = harness.close()

    @Test
    fun `a change publishes sealed v2 registers and later changes replace the document`() = runBlocking {
        dao.upsertMembers(
            listOf(
                member(SELF, LokaRole.OWNER),
                member(9, LokaRole.MEMBER)
            )
        )
        dao.upsertPermission(
            LokaPermissionEntity(CHAT, LokaRole.MEMBER.name, LokaPermission.UPLOAD.name, false)
        )
        dao.upsertFolderAccess(
            LokaFolderAccessEntity(CHAT, "finance", 9, FolderAccessLevel.VIEW.name)
        )

        sync.changed(CHAT)

        val first = lastAclUpload()
        assertTrue(first.size > MAGIC.size)
        assertTrue(first.copyOfRange(0, MAGIC.size).contentEquals(MAGIC))
        assertFalse(first.decodeToString().contains("finance"))
        assertFalse(first.decodeToString().contains("MEMBER"))
        val state = decode(first)
        assertEquals(RemoteLokaState.VERSION, state.version)
        val values = state.entries.associate { it.key to it.value }
        assertEquals("MEMBER", values["R:9"])
        assertEquals("false", values["P:MEMBER/UPLOAD"])
        assertEquals("VIEW", values["F:finance/9"])
        assertFalse(values.containsKey("R:$SELF"))
        assertTrue(state.entries.all { it.clock > 0 && it.device.isNotBlank() })
        val meta = dao.aclMeta(CHAT)
        assertNotNull(meta?.deviceId)
        assertTrue(meta!!.deviceId.isNotBlank())
        val firstMessageId = meta.remoteMessageId
        assertNotNull(firstMessageId)
        assertEquals(state.entries.maxOf { it.clock }, meta.updatedAt)

        val uploadsBefore = aclUploads().size
        sync.changed(CHAT)
        assertEquals(uploadsBefore, aclUploads().size)

        dao.deleteFolderAccess(CHAT, "finance", 9)
        sync.changed(CHAT)

        val removed = decode(lastAclUpload())
        val tombstone = removed.entries.first { it.key == "F:finance/9" }
        assertNull(tombstone.value)
        assertTrue(harness.telegram.deletedMessages.contains(firstMessageId))
    }

    @Test
    fun `a remote ACL applies roles rules and exceptions but never crowns or demotes the owner`() =
        runBlocking {
            dao.upsertMembers(
                listOf(
                    member(SELF, LokaRole.OWNER),
                    member(9, LokaRole.MEMBER),
                    member(10, LokaRole.MEMBER)
                )
            )
            dao.upsertPermission(
                LokaPermissionEntity(CHAT, "VIEWER", "UPLOAD", true)
            )
            dao.upsertFolderAccess(
                LokaFolderAccessEntity(CHAT, "old", 9, "NONE")
            )
            val remote = RemoteLokaState(
                entries = listOf(
                    entry("R:$SELF", "ADMIN", 5_000),
                    entry("R:9", "VIEWER", 5_000),
                    entry("R:10", "OWNER", 5_000),
                    entry("R:999", "ADMIN", 5_000),
                    entry("P:MEMBER/UPLOAD", "false", 5_000),
                    entry("P:MEMBER/BOGUS", "true", 5_000),
                    entry("P:OWNER/UPLOAD", "false", 5_000),
                    entry("P:VIEWER/UPLOAD", null, 5_000),
                    entry("F:finance/9", "VIEW", 5_000),
                    entry("F:old/9", null, 5_000)
                )
            )
            harness.telegram.publishLokaStateBytes(
                seal(remote),
                messageId = 777_000
            )

            sync.sync(CHAT)

            assertEquals("OWNER", dao.roleOf(CHAT, SELF))
            assertEquals("VIEWER", dao.roleOf(CHAT, 9))
            assertEquals("MEMBER", dao.roleOf(CHAT, 10))
            assertNull(dao.member(CHAT, 999))
            assertEquals(
                listOf(Triple("MEMBER", "UPLOAD", false)),
                dao.permissions(CHAT).map { Triple(it.role, it.permission, it.allowed) }
            )
            assertEquals(
                listOf(Triple("finance", "VIEW", 9L)),
                dao.folderAccessEntries(CHAT).map {
                    Triple(it.folderId, it.level, it.userId)
                }
            )
            val meta = dao.aclMeta(CHAT)
            assertEquals(5_000L, meta?.updatedAt)
            assertEquals(777_000L, meta?.remoteMessageId)
        }

    @Test
    fun `two ACL documents from the same burst merge and an older hint does not hide newer edits`() =
        runBlocking {
            dao.upsertMembers(
                listOf(
                    member(SELF, LokaRole.OWNER),
                    member(9, LokaRole.MEMBER),
                    member(10, LokaRole.MEMBER)
                )
            )
            val hinted = RemoteLokaState(
                entries = listOf(entry("R:9", "ADMIN", 1_000, "device-a"))
            )
            harness.telegram.publishLokaStateBytes(
                seal(hinted),
                messageId = 700_000,
                dateSeconds = 100
            )
            dao.upsertAclMeta(
                LokaAclMetaEntity(
                    chatId = CHAT,
                    updatedAt = 1_000,
                    remoteMessageId = 700_000,
                    deviceId = "device-local",
                    entries = json.encodeToString(
                        entriesSerializer,
                        listOf(entry("R:9", "ADMIN", 1_000, "device-a"))
                    )
                )
            )
            val fromDeviceB = RemoteLokaState(
                entries = listOf(
                    entry("R:9", "VIEWER", 2_000, "device-b"),
                    entry("P:MEMBER/UPLOAD", "false", 2_000, "device-b")
                )
            )
            val fromDeviceC = RemoteLokaState(
                entries = listOf(entry("R:10", "ADMIN", 2_000, "device-c"))
            )
            harness.telegram.publishLokaStateBytes(
                seal(fromDeviceB),
                messageId = 700_001,
                dateSeconds = 101
            )
            harness.telegram.publishLokaStateBytes(
                seal(fromDeviceC),
                messageId = 700_002,
                dateSeconds = 102
            )

            sync.sync(CHAT)

            assertEquals("VIEWER", dao.roleOf(CHAT, 9))
            assertEquals("ADMIN", dao.roleOf(CHAT, 10))
            assertFalse(dao.permissions(CHAT).first { it.permission == "UPLOAD" }.allowed)
            assertTrue(harness.telegram.uploadBytes.isEmpty())
        }

    @Test
    fun `a pushed ACL document updates access without waiting for the next sync`() = runBlocking {
        dao.upsertMembers(
            listOf(
                member(SELF, LokaRole.OWNER),
                member(9, LokaRole.MEMBER)
            )
        )
        val remote = RemoteLokaState(
            entries = listOf(
                entry("R:9", "VIEWER", 6_000),
                entry("F:finance/9", "NONE", 6_000)
            )
        )
        harness.telegram.publishLokaStateBytes(seal(remote), messageId = 888_000)

        harness.newSync().applyRemoteChanges(CHAT, setOf(888_000), emptySet())

        assertEquals("VIEWER", dao.roleOf(CHAT, 9))
        assertEquals(
            listOf(Triple("finance", "NONE", 9L)),
            dao.folderAccessEntries(CHAT).map { Triple(it.folderId, it.level, it.userId) }
        )
        assertTrue(harness.telegram.uploadBytes.isEmpty())
    }

    @Test
    fun `roles arrive after membership is mirrored on a fresh device`() = runBlocking {
        val remote = RemoteLokaState(
            entries = listOf(
                entry("R:9", "VIEWER", 5_000),
                entry("P:MEMBER/UPLOAD", "false", 5_000)
            )
        )
        harness.telegram.publishLokaStateBytes(seal(remote), messageId = 777_001)

        sync.sync(CHAT)
        assertNull(dao.roleOf(CHAT, 9))

        dao.upsertMembers(listOf(member(SELF, LokaRole.OWNER), member(9, LokaRole.MEMBER)))
        sync.sync(CHAT)

        assertEquals("VIEWER", dao.roleOf(CHAT, 9))
        assertFalse(
            dao.permissions(CHAT).first { it.permission == "UPLOAD" }.allowed
        )
    }

    @Test
    fun `a local change newer than the chat is published on sync`() = runBlocking {
        dao.upsertMembers(listOf(member(SELF, LokaRole.OWNER), member(9, LokaRole.ADMIN)))
        dao.upsertAclMeta(
            LokaAclMetaEntity(
                chatId = CHAT,
                updatedAt = 100L,
                deviceId = "local-device",
                entries = json.encodeToString(
                    entriesSerializer,
                    listOf(entry("R:9", "ADMIN", 100, "local-device"))
                )
            )
        )
        val older = RemoteLokaState(
            entries = listOf(entry("R:9", "MEMBER", 10, "other-device"))
        )
        harness.telegram.publishLokaStateBytes(seal(older), messageId = 800_000)

        sync.sync(CHAT)

        assertEquals("ADMIN", dao.roleOf(CHAT, 9))
        val published = decode(lastAclUpload())
        val role = published.entries.first { it.key == "R:9" }
        assertEquals("ADMIN", role.value)
        assertEquals(100L, role.clock)
        assertTrue(harness.telegram.deletedMessages.contains(800_000L))
    }

    @Test
    fun `plaintext and legacy ACL documents are never accepted`() = runBlocking {
        dao.upsertMembers(
            listOf(
                member(SELF, LokaRole.OWNER),
                member(9, LokaRole.MEMBER)
            )
        )
        val plaintext = RemoteLokaState(entries = listOf(entry("R:9", "VIEWER", 9_000)))
        harness.telegram.publishLokaState(
            json.encodeToString(RemoteLokaState.serializer(), plaintext),
            messageId = 900_000
        )
        val legacy = RemoteLokaState(
            version = 1,
            entries = listOf(entry("R:9", "VIEWER", 9_000))
        )
        harness.telegram.publishLokaStateBytes(
            sealRaw(json.encodeToString(RemoteLokaState.serializer(), legacy)),
            messageId = 900_001
        )

        sync.sync(CHAT)

        assertEquals("MEMBER", dao.roleOf(CHAT, 9))
        assertTrue(dao.permissions(CHAT).isEmpty())
        assertTrue(harness.telegram.deletedMessages.containsAll(listOf(900_000L, 900_001L)))
        assertEquals("MEMBER", decode(lastAclUpload()).entries.first { it.key == "R:9" }.value)
    }

    @Test
    fun `without encryption the ACL stays local and nothing is uploaded`() = runBlocking {
        val local = SyncHarness()
        try {
            val localDao = local.database.lokaAccessDao()
            localDao.upsertMembers(
                listOf(
                    member(SELF, LokaRole.OWNER),
                    member(9, LokaRole.MEMBER)
                )
            )
            localDao.upsertPermission(
                LokaPermissionEntity(CHAT, LokaRole.MEMBER.name, LokaPermission.UPLOAD.name, false)
            )
            val localSync = LokaStateSynchronizer(
                storagePaths = local.storagePaths,
                telegramClient = local.telegram,
                dao = localDao,
                streamCrypto = crypto,
                driveKeys = local.driveKeys
            )

            localSync.changed(CHAT)
            localSync.sync(CHAT)

            assertTrue(local.telegram.uploads.isEmpty())
            assertNull(localDao.aclMeta(CHAT)?.remoteMessageId)
            assertTrue(localDao.aclMeta(CHAT)?.entries?.contains("R:9") == true)
        } finally {
            local.close()
        }
    }

    private fun lastAclUpload(): ByteArray =
        harness.telegram.uploadBytes.last { it.first == RemoteLokaState.FILE_NAME }.second

    private fun aclUploads(): List<Pair<String, ByteArray>> =
        harness.telegram.uploadBytes.filter { it.first == RemoteLokaState.FILE_NAME }

    private fun key(): ByteArray = harness.keyStore[CryptoKeys.CONTENT]!!

    private fun seal(state: RemoteLokaState): ByteArray =
        sealRaw(json.encodeToString(RemoteLokaState.serializer(), state))

    private fun sealRaw(plain: String): ByteArray =
        MAGIC + crypto.encryptBytes(key(), plain.toByteArray(Charsets.UTF_8))

    private fun decode(bytes: ByteArray): RemoteLokaState {
        assertTrue(bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC))
        val plain = crypto.decryptBytes(key(), bytes.copyOfRange(MAGIC.size, bytes.size))
        return json.decodeFromString(RemoteLokaState.serializer(), plain.decodeToString())
    }

    private fun entry(
        key: String,
        value: String?,
        clock: Long,
        device: String = "other-device"
    ) = RemoteLokaState.RemoteAclEntry(key, value, clock, device)

    private fun member(userId: Long, role: LokaRole) = LokaMemberEntity(
        chatId = CHAT,
        userId = userId,
        displayName = "Person $userId",
        username = null,
        role = role.name,
        status = "MEMBER",
        joinedAt = userId
    )

    private companion object {
        const val CHAT = TEST_CHAT
        const val SELF = 7L
        val MAGIC = byteArrayOf(0x54, 0x44, 0x4C, 0x41)
    }
}
