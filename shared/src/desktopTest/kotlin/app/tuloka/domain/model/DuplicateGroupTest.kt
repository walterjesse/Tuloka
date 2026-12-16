package app.tuloka.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateGroupTest {

    @Test
    fun `only hashes with more than one live copy become groups`() {
        val groups = duplicateGroupsOf(
            listOf(
                file("a", hash = "h1", addedAt = 10),
                file("b", hash = "h1", addedAt = 20),
                file("c", hash = "h2", addedAt = 30),
                file("d", hash = null, addedAt = 40)
            )
        )

        assertEquals(1, groups.size)
        assertEquals("h1", groups.single().hash)
    }

    @Test
    fun `the copy added first is the one that stays`() {
        val groups = duplicateGroupsOf(
            listOf(
                file("newer", hash = "h1", addedAt = 20),
                file("older", hash = "h1", addedAt = 10)
            )
        )

        assertEquals("older", groups.single().keep.id)
        assertEquals(listOf("newer"), groups.single().duplicates.map { it.id })
    }

    @Test
    fun `groups are ordered by how much space the extra copies waste`() {
        val groups = duplicateGroupsOf(
            listOf(
                file("small1", hash = "small", size = 100, addedAt = 1),
                file("small2", hash = "small", size = 100, addedAt = 2),
                file("big1", hash = "big", size = 500, addedAt = 3),
                file("big2", hash = "big", size = 500, addedAt = 4),
                file("big3", hash = "big", size = 500, addedAt = 5)
            )
        )

        assertEquals(listOf("big", "small"), groups.map { it.hash })
        assertEquals(1_000L, groups.first().wastedBytes)
        assertEquals(100L, groups.last().wastedBytes)
        assertTrue(groups.first().wastedBytes > groups.last().wastedBytes)
    }

    private fun file(
        id: String,
        hash: String?,
        size: Long = 10,
        addedAt: Long
    ) = DriveFile(
        id = id,
        folderId = null,
        name = "$id.bin",
        sizeBytes = size,
        mimeType = "application/octet-stream",
        category = FileCategory.OTHER,
        localPath = null,
        contentHash = hash,
        chatId = 1,
        messageId = 10,
        remoteFileId = "r$id",
        remoteUniqueId = "u$id",
        backupState = BackupState.BACKED_UP,
        isHidden = false,
        isArchived = false,
        isFavorite = false,
        isEncrypted = false,
        width = null,
        height = null,
        durationMs = null,
        trashedAt = null,
        createdAt = addedAt,
        modifiedAt = addedAt,
        addedAt = addedAt
    )
}