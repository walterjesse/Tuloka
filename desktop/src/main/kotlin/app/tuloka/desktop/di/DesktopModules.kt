package app.tuloka.desktop.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.tuloka.core.crypto.CredentialCipher
import app.tuloka.core.crypto.FileWrappedKeyRepository
import app.tuloka.core.crypto.KeyBackupCodec
import app.tuloka.core.crypto.PassphraseKdf
import app.tuloka.core.crypto.SecureFileDeleter
import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.core.crypto.TdlibDatabaseKeyProviderImpl
import app.tuloka.core.crypto.WrappedKeyRepository
import app.tuloka.core.dispatchers.DefaultDispatcherProvider
import app.tuloka.core.dispatchers.DispatcherProvider
import app.tuloka.core.files.AppStoragePaths
import app.tuloka.core.files.DownloadWriter
import app.tuloka.core.files.FileImporter
import app.tuloka.core.files.LocalCopyDeleter
import app.tuloka.core.files.PendingShare
import app.tuloka.core.files.SpaceCleanupScheduler
import app.tuloka.core.files.sharedFilesModule
import app.tuloka.core.lan.LanTransferManager
import app.tuloka.core.logging.debugLogModule
import app.tuloka.core.media.ChannelPhotoPreparer
import app.tuloka.core.media.MediaMetadataExtractor
import app.tuloka.core.media.ThumbnailMemoryCache
import app.tuloka.core.media.ThumbnailStore
import app.tuloka.core.network.NetworkMonitor
import app.tuloka.core.permissions.PermissionChecker
import app.tuloka.core.power.PowerMonitor
import app.tuloka.core.proxy.ProxyProbe
import app.tuloka.core.publish.PublishOutboxDrainer
import app.tuloka.core.publish.PublishScheduler
import app.tuloka.core.security.AppLockManager
import app.tuloka.core.telegram.DesktopTelegramClient
import app.tuloka.core.telegram.TdlibDatabaseKeyProvider
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.core.telegram.TelegramPacer
import app.tuloka.core.transfer.BackupResumeScheduler
import app.tuloka.core.transfer.BackupSessionTracker
import app.tuloka.core.transfer.CountingBackupSessionTracker
import app.tuloka.core.transfer.DamagedUploadNotifier
import app.tuloka.core.transfer.MaintenanceScheduler
import app.tuloka.core.transfer.TransferErrorMessages
import app.tuloka.core.transfer.TransferScheduler
import app.tuloka.core.transfer.transferEngineModule
import app.tuloka.core.update.UpdateChecker
import app.tuloka.core.update.UpdateNotices
import app.tuloka.data.local.database.MIGRATION_10_11
import app.tuloka.data.local.database.MIGRATION_11_12
import app.tuloka.data.local.database.MIGRATION_12_13
import app.tuloka.data.local.database.MIGRATION_13_14
import app.tuloka.data.local.database.MIGRATION_14_15
import app.tuloka.data.local.database.MIGRATION_15_16
import app.tuloka.data.local.database.MIGRATION_16_17
import app.tuloka.data.local.database.MIGRATION_17_18
import app.tuloka.data.local.database.MIGRATION_18_19
import app.tuloka.data.local.database.MIGRATION_19_20
import app.tuloka.data.local.database.MIGRATION_20_21
import app.tuloka.data.local.database.MIGRATION_21_22
import app.tuloka.data.local.database.MIGRATION_22_23
import app.tuloka.data.local.database.MIGRATION_23_24
import app.tuloka.data.local.database.MIGRATION_24_25
import app.tuloka.data.local.database.MIGRATION_25_26
import app.tuloka.data.local.database.MIGRATION_26_27
import app.tuloka.data.local.database.MIGRATION_27_28
import app.tuloka.data.local.database.MIGRATION_28_29
import app.tuloka.data.local.database.MIGRATION_29_30
import app.tuloka.data.local.database.MIGRATION_30_31
import app.tuloka.data.local.database.MIGRATION_31_32
import app.tuloka.data.local.database.MIGRATION_1_2
import app.tuloka.data.local.database.MIGRATION_2_3
import app.tuloka.data.local.database.MIGRATION_3_4
import app.tuloka.data.local.database.MIGRATION_4_5
import app.tuloka.data.local.database.MIGRATION_5_6
import app.tuloka.data.local.database.MIGRATION_6_7
import app.tuloka.data.local.database.MIGRATION_7_8
import app.tuloka.data.local.database.MIGRATION_8_9
import app.tuloka.data.local.database.MIGRATION_9_10
import app.tuloka.data.local.database.TulokaDatabase
import app.tuloka.data.local.database.daosModule
import app.tuloka.data.repository.LocalDataWiper
import app.tuloka.data.repository.repositoryModule
import app.tuloka.desktop.BuildInfo
import app.tuloka.desktop.DesktopPlatformCapabilities
import app.tuloka.desktop.power.DesktopPowerSaveMonitor
import app.tuloka.desktop.crypto.DpapiCredentialCipher
import app.tuloka.desktop.crypto.LocalKeyCredentialCipher
import app.tuloka.desktop.data.DesktopLocalDataWiper
import app.tuloka.desktop.files.DesktopDownloadWriter
import app.tuloka.desktop.files.DesktopFileImporter
import app.tuloka.desktop.files.DesktopLocalCopyDeleter
import app.tuloka.desktop.files.DesktopPendingShare
import app.tuloka.desktop.files.DesktopSpaceCleanupScheduler
import app.tuloka.desktop.files.DesktopStandardFolderPaths
import app.tuloka.desktop.files.DesktopStoragePaths
import app.tuloka.desktop.media.DesktopChannelPhotoPreparer
import app.tuloka.desktop.media.DesktopMediaMetadataExtractor
import app.tuloka.desktop.media.DesktopThumbnailStore
import app.tuloka.desktop.media.ExternalMediaPlayer
import app.tuloka.desktop.media.MediaStreamServer
import app.tuloka.desktop.media.NoopThumbnailMemoryCache
import app.tuloka.desktop.network.DesktopNetworkMonitor
import app.tuloka.desktop.permissions.DesktopPermissionChecker
import app.tuloka.desktop.power.DesktopPowerMonitor
import app.tuloka.desktop.publish.DesktopPublishScheduler
import app.tuloka.desktop.startup.DesktopAutoStart
import app.tuloka.desktop.transfer.DesktopBackupResumeScheduler
import app.tuloka.desktop.transfer.DesktopDamagedUploadNotifier
import app.tuloka.desktop.transfer.DesktopFolderWatcher
import app.tuloka.desktop.transfer.DesktopMaintenanceScheduler
import app.tuloka.desktop.transfer.DesktopTransferErrorMessages
import app.tuloka.desktop.transfer.DesktopTransferScheduler
import app.tuloka.desktop.tray.DesktopBackgroundPolicy
import app.tuloka.domain.usecase.useCaseModule
import app.tuloka.presentation.di.sharedUiModule
import app.tuloka.presentation.platform.FileLanSourceFile
import app.tuloka.presentation.platform.LanIdentity
import app.tuloka.presentation.platform.LanSourceResolver
import app.tuloka.presentation.platform.PlatformCapabilities
import app.tuloka.presentation.platform.PowerSaveMonitor
import app.tuloka.presentation.platform.StandardFolderPaths
import java.io.File
import java.net.InetAddress
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okio.Path.Companion.toOkioPath
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val desktopModule = module {
    includes(
        daosModule,
        repositoryModule,
        useCaseModule,
        sharedFilesModule,
        debugLogModule,
        transferEngineModule,
        sharedUiModule
    )

    singleOf(::DesktopStoragePaths) bind AppStoragePaths::class
    single<CredentialCipher> {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        if (os.contains("win")) DpapiCredentialCipher() else LocalKeyCredentialCipher(get())
    }
    singleOf(::FileWrappedKeyRepository) bind WrappedKeyRepository::class
    singleOf(::TdlibDatabaseKeyProviderImpl) bind TdlibDatabaseKeyProvider::class
    singleOf(::DefaultDispatcherProvider) bind DispatcherProvider::class
    singleOf(::StreamCrypto)
    singleOf(::SecureFileDeleter)
    singleOf(::PassphraseKdf)
    singleOf(::KeyBackupCodec)
    singleOf(::TelegramPacer)
    singleOf(::ProxyProbe)
    singleOf(::AppLockManager)
    single { UpdateChecker(BuildInfo.VERSION) }
    singleOf(::UpdateNotices)
    singleOf(::DesktopPermissionChecker) bind PermissionChecker::class
    singleOf(::DesktopStandardFolderPaths) bind StandardFolderPaths::class
    singleOf(::DesktopPlatformCapabilities) bind PlatformCapabilities::class
    singleOf(::DesktopPowerSaveMonitor) bind PowerSaveMonitor::class
    singleOf(::PublishOutboxDrainer)
    singleOf(::DesktopNetworkMonitor) bind NetworkMonitor::class
    singleOf(::DesktopPowerMonitor) bind PowerMonitor::class
    singleOf(::DesktopTransferErrorMessages) bind TransferErrorMessages::class
    singleOf(::DesktopDamagedUploadNotifier) bind DamagedUploadNotifier::class
    singleOf(::DesktopDownloadWriter) bind DownloadWriter::class
    single { MediaStreamServer() }
    singleOf(::ExternalMediaPlayer)
    singleOf(::DesktopFileImporter) bind FileImporter::class
    singleOf(::DesktopPendingShare) bind PendingShare::class
    singleOf(::DesktopLocalCopyDeleter) bind LocalCopyDeleter::class
    singleOf(::DesktopSpaceCleanupScheduler) bind SpaceCleanupScheduler::class
    singleOf(::DesktopMediaMetadataExtractor) bind MediaMetadataExtractor::class
    singleOf(::DesktopThumbnailStore) bind ThumbnailStore::class
    singleOf(::DesktopChannelPhotoPreparer) bind ChannelPhotoPreparer::class
    singleOf(::NoopThumbnailMemoryCache) bind ThumbnailMemoryCache::class
    singleOf(::CountingBackupSessionTracker) bind BackupSessionTracker::class
    singleOf(::DesktopTransferScheduler) bind TransferScheduler::class
    singleOf(::DesktopBackupResumeScheduler) bind BackupResumeScheduler::class
    singleOf(::DesktopMaintenanceScheduler) bind MaintenanceScheduler::class
    singleOf(::DesktopFolderWatcher)
    singleOf(::DesktopAutoStart)
    singleOf(::DesktopBackgroundPolicy)
    singleOf(::DesktopLocalDataWiper) bind LocalDataWiper::class
    singleOf(::DesktopPublishScheduler) bind PublishScheduler::class
    single<LanIdentity> {
        val storagePaths = get<AppStoragePaths>()
        val idFile = File(storagePaths.filesDir, "lan-device-id.txt")
        val deviceId = runCatching { idFile.readText().trim() }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?: UUID.randomUUID().toString().also { id ->
                runCatching {
                    idFile.parentFile?.mkdirs()
                    idFile.writeText(id)
                }
            }
        val hostName = runCatching {
            System.getenv("COMPUTERNAME") ?: InetAddress.getLocalHost().hostName
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Computer"
        LanIdentity(deviceId, hostName)
    }
    single {
        val identity = get<LanIdentity>()
        LanTransferManager(
            deviceId = identity.deviceId,
            deviceName = identity.deviceName,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        )
    }
    single<LanSourceResolver> {
        LanSourceResolver { references ->
            references.mapNotNull { path ->
                val file = File(path)
                if (file.isFile) FileLanSourceFile(file) else null
            }
        }
    }
    single<TelegramClient> {
        DesktopTelegramClient(get(), get(), get(), BuildInfo.VERSION)
    }
    single<DataStore<Preferences>> {
        val storagePaths = get<AppStoragePaths>()
        PreferenceDataStoreFactory.createWithPath {
            File(File(storagePaths.filesDir, "datastore"), "settings.preferences_pb")
                .apply { parentFile?.mkdirs() }
                .toOkioPath()
        }
    }
    single<TulokaDatabase> {
        val storagePaths = get<AppStoragePaths>()
        Room.databaseBuilder<TulokaDatabase>(
            name = File(storagePaths.filesDir, "tuloka.db").absolutePath
        )
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
                MIGRATION_12_13,
                MIGRATION_13_14,
                MIGRATION_14_15,
                MIGRATION_15_16,
                MIGRATION_16_17,
                MIGRATION_17_18,
                MIGRATION_18_19,
                MIGRATION_19_20,
                MIGRATION_20_21,
                MIGRATION_21_22,
                MIGRATION_22_23,
                MIGRATION_23_24,
                MIGRATION_24_25,
                MIGRATION_25_26,
                MIGRATION_26_27,
                MIGRATION_27_28,
                MIGRATION_28_29,
                MIGRATION_29_30,
                MIGRATION_30_31,
                MIGRATION_31_32
            )
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
    }
}