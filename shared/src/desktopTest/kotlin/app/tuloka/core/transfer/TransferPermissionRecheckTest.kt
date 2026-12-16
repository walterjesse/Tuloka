package app.tuloka.core.transfer

import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.core.dispatchers.DispatcherProvider
import app.tuloka.core.files.AppStoragePaths
import app.tuloka.core.media.MediaPart
import app.tuloka.core.media.ThumbnailStore
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.data.local.entity.FileEntity
import app.tuloka.data.local.entity.FolderEntity
import app.tuloka.data.local.entity.TransferEntity
import app.tuloka.data.remote.telegram.ManifestCodec
import app.tuloka.data.repository.ActiveChannel
import app.tuloka.data.repository.FakeSettings
import app.tuloka.data.repository.FolderPathResolver
import app.tuloka.data.repository.PermissiveLokaAccess
import app.tuloka.data.repository.SyncHarness
import app.tuloka.domain.model.BackupState
import app.tuloka.domain.model.FileCategory
import app.tuloka.domain.model.LokaPermission
import app.tuloka.domain.model.TransferState
import app.tuloka.domain.model.TransferType
import app.tuloka.domain.model.UserPreferences
import app.tuloka.domain.repository.SharedLokaRepository
import app.tuloka.testing.testDriveKeys
import app.tuloka.testing.unused
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferPermissionRecheckTest {

    private val harness = SyncHarness()
    private val database = harness.database
    private val workDir: File = Files.createTempDirectory("perm-recheck").toFile()
    private val messages = namedErrorMessages()

    @After
    fun tearDown() {
        harness.close()
        workDir.deleteRecursively()
    }

    private fun restrictedLoka() = object : SharedLokaRepository by PermissiveLokaAccess() {
        override suspend fun can(
            chatId: Long?,
            permission: LokaPermission,
            folderId: String?
        ): Boolean = folderId != "finance" || permission == LokaPermission.VIEW_FILES
    }

    @Test
    fun `an upload is refused when the folder exception took the right after queuing`() = runBlocking {
        recordFile()

        val outcome = executor(restrictedLoka()).execute(transfer(TransferType.UPLOAD))

        assertEquals(TransferOutcome.Failed(messages.permissionDenied, permanent = true), outcome)
        assertTrue((outcome as TransferOutcome.Failed).permanent)
    }

    @Test
    fun `a download is refused when the folder exception took the right after queuing`() = runBlocking {
        recordFile()

        val outcome = executor(restrictedLoka()).execute(transfer(TransferType.DOWNLOAD))

        assertEquals(TransferOutcome.Failed(messages.permissionDenied, permanent = true), outcome)
    }

    private suspend fun recordFile() {
        database.folderDao().upsert(
            FolderEntity(
                id = "finance",
                chatId = 1,
                parentId = null,
                name = "Finance",
                createdAt = 1,
                modifiedAt = 1
            )
        )
        database.fileDao().upsert(
            FileEntity(
                id = "f1",
                folderId = "finance",
                name = "doc.bin",
                sizeBytes = 10,
                mimeType = "application/octet-stream",
                category = FileCategory.OTHER,
                localPath = null,
                contentHash = null,
                chatId = 1,
                messageId = null,
                remoteFileId = null,
                remoteUniqueId = null,
                backupState = BackupState.QUEUED,
                createdAt = 1,
                modifiedAt = 1,
                addedAt = 1
            )
        )
    }

    private fun transfer(type: TransferType) = TransferEntity(
        id = "t1",
        type = type,
        fileId = "f1",
        displayName = "doc.bin",
        localPath = null,
        chatId = 1,
        messageId = null,
        remoteFileId = null,
        sizeBytes = 10,
        state = TransferState.RUNNING,
        createdAt = 1,
        updatedAt = 1
    )

    private fun executor(sharedLoka: SharedLokaRepository): TransferExecutor {
        val settings = FakeSettings(UserPreferences(storageChatId = 1))
        val codec = ManifestCodec(StreamCrypto(), testDriveKeys())
        val telegram = object : TelegramClient by unused() {}
        val thumbnails = object : ThumbnailStore {
            override suspend fun thumbnailBytes(fileId: String): ByteArray? = null
            override suspend fun uploadThumbnailFile(fileId: String): File? = null
            override suspend fun telegramThumbnailFile(fileId: String): File? = null
            override suspend fun storeFromDecrypted(fileId: String, plain: File) = Unit
            override suspend fun storeFromStream(
                fileId: String,
                parts: List<MediaPart>,
                encrypted: Boolean
            ) = Unit
        }
        val paths = object : AppStoragePaths by unused() {
            override val filesDir: File = workDir
            override val cacheDir: File = workDir
        }
        val dispatchers = object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val io = Dispatchers.IO
            override val default = Dispatchers.Default
        }
        return TransferExecutor(
            messages = messages,
            sharedLoka = sharedLoka,
            storagePaths = paths,
            telegramClient = telegram,
            transferDao = database.transferDao(),
            fileDao = database.fileDao(),
            backupDao = database.backupDao(),
            manifestCodec = codec,
            folderPathResolver = FolderPathResolver(
                database.folderDao(),
                ActiveChannel(settings),
                database.folderTombstoneDao()
            ),
            thumbnailStore = thumbnails,
            streamCrypto = StreamCrypto(),
            driveKeys = testDriveKeys(settings = settings),
            downloadWriter = unused(),
            fileImporter = unused(),
            settingsRepository = settings,
            filePartDao = database.filePartDao(),
            partUploader = PartUploader(
                paths,
                telegram,
                database.filePartDao(),
                codec,
                StreamCrypto(),
                testDriveKeys(),
                thumbnails,
                dispatchers,
                database.pendingDeleteDao(),
                unused()
            ),
            partDownloader = PartDownloader(
                telegram,
                database.filePartDao(),
                StreamCrypto(),
                testDriveKeys(),
                dispatchers
            ),
            previewUploader = testPreviewUploader(database, telegram, thumbnails),
            localCopyDeleter = unused(),
            uploadVerifier = UploadVerifier(telegram, StreamCrypto(), testDriveKeys())
        )
    }
}
