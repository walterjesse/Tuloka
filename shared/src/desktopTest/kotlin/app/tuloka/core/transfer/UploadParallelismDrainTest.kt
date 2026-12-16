package app.tuloka.core.transfer

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.tuloka.core.crypto.SecureFileDeleter
import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.core.network.NetworkStatus
import app.tuloka.data.local.database.TulokaDatabase
import app.tuloka.data.local.entity.TransferEntity
import app.tuloka.data.remote.telegram.ManifestCodec
import app.tuloka.data.repository.ActiveChannel
import app.tuloka.data.repository.FakeSettings
import app.tuloka.data.repository.FolderPathResolver
import app.tuloka.domain.model.TransferState
import app.tuloka.domain.model.TransferType
import app.tuloka.domain.model.UserPreferences
import app.tuloka.testing.testDriveKeys
import app.tuloka.testing.unused
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Uploads used to be serialised to one at a time whatever the parallel setting said, which left
 * the connection idle while Telegram paced file messages.
 */
class UploadParallelismDrainTest {

    private val dbFile = File.createTempFile("tuloka-uploads", ".db")
    private val database: TulokaDatabase = Room.databaseBuilder<TulokaDatabase>(name = dbFile.absolutePath)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
    private val transfers = database.transferDao()

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    @Test
    fun `uploads run side by side up to three at a time`() = runBlocking {
        repeat(6) { queue("upload-$it", TransferType.UPLOAD) }
        val runner = GatedRunner()
        val drainer = drainer(UserPreferences(transferConcurrency = 6), runner)

        val job = launch(Dispatchers.Default) {
            drainer.drain(isStopped = { false }, onTerminalFailure = {})
        }
        withTimeout(20.seconds) { runner.awaitUploads(3) }
        delay(800)

        assertEquals("uploads ran three at a time", 3, runner.mostUploadsAtOnce)
        runner.release()
        withTimeout(30.seconds) { job.join() }
        assertEquals(6, runner.completed.size)
    }

    @Test
    fun `the parallel transfers setting still caps uploads`() = runBlocking {
        repeat(3) { queue("upload-$it", TransferType.UPLOAD) }
        val runner = GatedRunner()
        val drainer = drainer(UserPreferences(transferConcurrency = 1), runner)

        val job = launch(Dispatchers.Default) {
            drainer.drain(isStopped = { false }, onTerminalFailure = {})
        }
        withTimeout(20.seconds) { runner.awaitUploads(1) }
        delay(800)

        assertEquals("one slot means one upload", 1, runner.mostUploadsAtOnce)
        runner.release()
        withTimeout(30.seconds) { job.join() }
        assertEquals(3, runner.completed.size)
    }

    @Test
    fun `a download runs while the upload slots are busy`() = runBlocking {
        repeat(3) { queue("upload-$it", TransferType.UPLOAD) }
        queue("download", TransferType.DOWNLOAD)
        val runner = GatedRunner()
        val drainer = drainer(UserPreferences(transferConcurrency = 4), runner)

        val job = launch(Dispatchers.Default) {
            drainer.drain(isStopped = { false }, onTerminalFailure = {})
        }
        withTimeout(20.seconds) { runner.awaitUploads(3) }
        withTimeout(20.seconds) { runner.awaitCompleted("download") }

        assertTrue("the download had to wait for the uploads", runner.uploadsRunning == 3)
        runner.release()
        withTimeout(30.seconds) { job.join() }
    }

    private suspend fun queue(id: String, type: TransferType) {
        transfers.upsert(
            TransferEntity(
                id = id,
                type = type,
                fileId = null,
                displayName = id,
                localPath = null,
                chatId = null,
                messageId = null,
                remoteFileId = null,
                sizeBytes = 1,
                state = TransferState.QUEUED,
                createdAt = 1,
                updatedAt = 1
            )
        )
    }

    /** Holds uploads open so the test can watch how many the drainer runs at once. */
    private class GatedRunner : TransferRunner {

        private val uploads = Channel<String>(Channel.UNLIMITED)
        private val dones = Channel<String>(Channel.UNLIMITED)
        private val gate = CompletableDeferred<Unit>()
        private val lock = Any()
        private var runningUploads = 0
        private val allCompleted = mutableListOf<String>()

        @Volatile
        var mostUploadsAtOnce = 0
            private set

        val uploadsRunning: Int
            get() = synchronized(lock) { runningUploads }

        val completed: List<String>
            get() = synchronized(lock) { allCompleted.toList() }

        override suspend fun execute(transfer: TransferEntity): TransferOutcome {
            if (transfer.type.isIncoming) {
                synchronized(lock) { allCompleted += transfer.id }
                dones.send(transfer.id)
                return TransferOutcome.Completed
            }
            synchronized(lock) {
                runningUploads++
                if (runningUploads > mostUploadsAtOnce) mostUploadsAtOnce = runningUploads
            }
            uploads.send(transfer.id)
            gate.await()
            synchronized(lock) {
                runningUploads--
                allCompleted += transfer.id
            }
            dones.send(transfer.id)
            return TransferOutcome.Completed
        }

        suspend fun awaitUploads(count: Int) {
            repeat(count) { uploads.receive() }
        }

        suspend fun awaitCompleted(id: String) {
            while (true) {
                if (dones.tryReceive().getOrNull() == id) return
                if (id in completed) return
                delay(20)
            }
        }

        fun release() {
            gate.complete(Unit)
        }
    }

    private fun drainer(prefs: UserPreferences, runner: TransferRunner): TransferQueueDrainer {
        val settings = FakeSettings(prefs.copy(transferRetryCount = 0))
        val codec = ManifestCodec(StreamCrypto(), testDriveKeys())
        val partUploader = PartUploader(
            storagePaths = unused(),
            telegramClient = unused(),
            filePartDao = database.filePartDao(),
            manifestCodec = codec,
            streamCrypto = StreamCrypto(),
            driveKeys = testDriveKeys(),
            thumbnailStore = unused(),
            dispatchers = unused(),
            pendingDeleteDao = database.pendingDeleteDao(),
            publishScheduler = unused()
        )
        return TransferQueueDrainer(
            transferDao = transfers,
            fileDao = database.fileDao(),
            transferExecutor = runner,
            backupSessionTracker = NoOpBackupSessionTracker(),
            settingsRepository = settings,
            networkMonitor = FakeNetworkMonitor(NetworkStatus.UNMETERED),
            powerMonitor = FakePowerMonitor(initial = true),
            backupResumeScheduler = RecordingBackupResumeScheduler(),
            damagedUploadNotifier = {},
            missingSourceCleaner = MissingSourceCleaner(
                fileDao = database.fileDao(),
                transferDao = transfers,
                backupDao = database.backupDao(),
                partUploader = partUploader,
                thumbnailDao = database.thumbnailDao(),
                secureFileDeleter = SecureFileDeleter(),
                backupSessionTracker = NoOpBackupSessionTracker()
            )
        )
    }
}