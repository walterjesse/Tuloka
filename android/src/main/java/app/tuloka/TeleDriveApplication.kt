package app.tuloka

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import app.tuloka.core.common.AppNotifications
import app.tuloka.core.common.SafeLog
import app.tuloka.core.files.DropInboxWorker
import app.tuloka.core.logging.DebugLogController
import app.tuloka.core.proxy.ProxyFailover
import app.tuloka.core.telegram.ForegroundReconnector
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.core.publish.PublishScheduler
import app.tuloka.core.transfer.MaintenanceScheduler
import app.tuloka.core.transfer.MediaStoreWatcher
import app.tuloka.core.transfer.SyncFolderWorker
import app.tuloka.di.appModules
import app.tuloka.data.repository.FolderOwnershipRepair
import app.tuloka.domain.repository.FileRepository
import app.tuloka.domain.repository.SettingsRepository
import app.tuloka.domain.repository.TransferRepository
import app.tuloka.domain.repository.TrashRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.koin.workManagerFactory
import org.koin.core.context.startKoin

class TulokaApplication : Application(), SingletonImageLoader.Factory {

    private val imageLoader: ImageLoader by inject()

    private val appNotifications: AppNotifications by inject()

    private val maintenanceScheduler: MaintenanceScheduler by inject()

    private val settingsRepository: SettingsRepository by inject()

    private val transferRepository: TransferRepository by inject()

    private val fileRepository: FileRepository by inject()

    private val folderOwnershipRepair: FolderOwnershipRepair by inject()

    private val trashRepository: TrashRepository by inject()

    private val mediaStoreWatcher: MediaStoreWatcher by inject()

    private val publishScheduler: PublishScheduler by inject()

    private val proxyFailover: ProxyFailover by inject()

    private val debugLogController: DebugLogController by inject()

    private val telegramClient: TelegramClient by inject()

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader

    override fun onCreate() {
        super.onCreate()
        SafeLog.verbose = BuildConfig.DEBUG
        startKoin {
            androidContext(this@TulokaApplication)
            workManagerFactory()
            modules(appModules)
        }
        appNotifications.createChannels()
        DropInboxWorker.schedule(this)
        SyncFolderWorker.schedule(this)
        mediaStoreWatcher.start()
        proxyFailover.start(applicationScope)
        ForegroundReconnector(
            scope = applicationScope,
            connectionState = { telegramClient.connectionState.value },
            reconnect = telegramClient::reconnect
        ).register(this)
        debugLogController.start(applicationScope, alwaysVerbose = BuildConfig.DEBUG)
        applicationScope.launch {
            transferRepository.recoverOrphanedTransfers()
            fileRepository.sweepImportOrphans()
            folderOwnershipRepair.runOnce()
            folderOwnershipRepair.refileStrayFiles()
            publishScheduler.kick()
            trashRepository.repairTrashTree()
            val prefs = settingsRepository.preferences.first()
            maintenanceScheduler.scheduleAll(
                backupEnabled = prefs.autoBackupEnabled && prefs.backupIntervalHours > 0,
                backupIntervalHours = prefs.backupIntervalHours,
                wifiOnly = prefs.backupWifiOnly,
                chargingOnly = prefs.backupChargingOnly,
                instantBackup = prefs.instantBackupEnabled,
                updateChecks = prefs.updateCheckEnabled
            )
        }
    }
}
