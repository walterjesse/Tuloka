package app.tuloka.core.transfer

import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.core.media.ThumbnailMemoryCache
import app.tuloka.core.media.ThumbnailStore
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.data.local.database.TulokaDatabase
import app.tuloka.data.remote.telegram.ManifestCodec
import app.tuloka.data.repository.ActiveChannel
import app.tuloka.data.repository.FileManifestPublisher
import app.tuloka.data.repository.FolderPathResolver
import app.tuloka.testing.testDriveKeys
import app.tuloka.testing.unused

internal fun testPreviewUploader(
    database: TulokaDatabase,
    telegram: TelegramClient = unused(),
    thumbnails: ThumbnailStore = unused()
): PreviewUploader = PreviewUploader(
    telegramClient = telegram,
    driveKeys = testDriveKeys(),
    streamCrypto = StreamCrypto(),
    thumbnailStore = thumbnails,
    storagePaths = unused(),
    fileDao = database.fileDao(),
    thumbnailDao = database.thumbnailDao(),
    thumbnailMemoryCache = object : ThumbnailMemoryCache {
        override fun remove(fileId: String) = Unit
        override fun clear() = Unit
    },
    manifestPublisher = FileManifestPublisher(
        telegram,
        ManifestCodec(StreamCrypto(), testDriveKeys()),
        FolderPathResolver(
            database.folderDao(),
            ActiveChannel(unused()),
            database.folderTombstoneDao()
        ),
        database.filePartDao()
    )
)
