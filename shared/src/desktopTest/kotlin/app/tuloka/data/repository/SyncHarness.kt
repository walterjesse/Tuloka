package app.tuloka.data.repository

import app.tuloka.core.files.MergedFolders
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.tuloka.core.crypto.CryptoKeys
import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.core.crypto.WrappedKeyRepository
import app.tuloka.core.files.NoteStore
import app.tuloka.data.local.database.TulokaDatabase
import app.tuloka.data.local.entity.StorageChannelEntity
import app.tuloka.data.remote.telegram.ManifestCodec
import app.tuloka.data.remote.telegram.RemoteFileManifest
import app.tuloka.domain.model.UserPreferences
import app.tuloka.testing.testDriveKeys
import java.io.File
import java.security.SecureRandom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

internal class SyncHarness(
    encrypted: Boolean = false,
    remoteTelegram: FakeTelegram = FakeTelegram(),
    val keyStore: MutableMap<String, ByteArray> = mutableMapOf()
) : AutoCloseable {
    private val dbFile = File.createTempFile("tuloka-sync", ".db")
    val database: TulokaDatabase = Room.databaseBuilder<TulokaDatabase>(name = dbFile.absolutePath)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

    val settings = FakeSettings(
        UserPreferences(
            storageChatId = TEST_CHAT,
            encryptFiles = encrypted,
            keyBackupCreated = encrypted
        )
    )
    val telegram: FakeTelegram = remoteTelegram
    val scheduler = CountingScheduler()

    init {
        if (encrypted) {
            keyStore.getOrPut(CryptoKeys.CONTENT) { ByteArray(32).also(SecureRandom()::nextBytes) }
            runBlocking {
                database.storageChannelDao().upsert(
                    StorageChannelEntity(
                        chatId = TEST_CHAT,
                        title = "Tuloka Test",
                        encryptUploads = true,
                        sharedKey = true,
                        addedAt = 1L,
                        lastOpenedAt = 1L
                    )
                )
            }
        }
    }

    private val wrappedKeys = object : WrappedKeyRepository {
        override fun getOrCreate(name: String, sizeBytes: Int): ByteArray =
            keyStore.getOrPut(name) { ByteArray(sizeBytes).also(SecureRandom()::nextBytes) }

        override fun wasRecreated(name: String): Boolean = false
        override fun get(name: String): ByteArray? = keyStore[name]
        override fun exists(name: String): Boolean = name in keyStore
        override fun store(name: String, key: ByteArray) {
            keyStore[name] = key
        }
    }

    val driveKeys = testDriveKeys(
        wrappedKeys,
        settings,
        database.storageChannelDao()
    )
    val codec = ManifestCodec(StreamCrypto(), driveKeys)
    val activeChannel = ActiveChannel(settings)
    val folderPaths = FolderPathResolver(
        database.folderDao(),
        activeChannel,
        database.folderTombstoneDao()
    )
    val storagePaths = FakeStoragePaths()
    val folderMerger = FolderMerger(
        database.folderDao(),
        database.fileDao(),
        database.folderTombstoneDao(),
        database,
        MergedFolders()
    )
    val folderState = FolderStateSynchronizer(
        storagePaths,
        telegram,
        database.folderDao(),
        database.folderTombstoneDao(),
        settings,
        StreamCrypto(),
        driveKeys,
        folderMerger
    )
    val indexSnapshot = IndexSnapshot(storagePaths, telegram, folderState)
    val noteStore = NoteStore(storagePaths)
    val lokaState = LokaStateSynchronizer(
        storagePaths = storagePaths,
        telegramClient = telegram,
        dao = database.lokaAccessDao(),
        streamCrypto = StreamCrypto(),
        driveKeys = driveKeys
    )

    fun newSync() = SyncRepositoryImpl(
        telegramClient = telegram,
        fileDao = database.fileDao(),
        manifestCodec = codec,
        driveKeys = driveKeys,
        pendingDeleteDao = database.pendingDeleteDao(),
        filePartDao = database.filePartDao(),
        folderDao = database.folderDao(),
        folderPathResolver = folderPaths,
        activeChannel = activeChannel,
        channelOwnership = ChannelOwnership(
            database.fileDao(),
            database.folderDao(),
            database.exclusionDao()
        ),
        folderStateSynchronizer = folderState,
        folderMerger = folderMerger,
        indexSnapshot = indexSnapshot,
        publishScheduler = scheduler,
        settingsRepository = settings,
        noteStore = noteStore,
        transferDao = database.transferDao(),
        database = database,
        lokaStateSynchronizer = lokaState
    )

    fun caption(manifest: RemoteFileManifest) = codec.encode(manifest, encrypt = false, chatId = TEST_CHAT)

    override fun close() {
        database.close()
        dbFile.delete()
        telegram.cleanUp()
        storagePaths.cacheDir.deleteRecursively()
        storagePaths.filesDir.deleteRecursively()
    }
}
