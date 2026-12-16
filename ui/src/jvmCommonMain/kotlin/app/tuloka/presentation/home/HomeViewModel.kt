package app.tuloka.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tuloka.core.common.AppResult
import app.tuloka.core.files.FileImporter
import app.tuloka.core.files.ImportedFile
import app.tuloka.core.network.NetworkMonitor
import app.tuloka.core.network.NetworkStatus
import app.tuloka.core.permissions.PermissionChecker
import app.tuloka.core.power.PowerMonitor
import app.tuloka.core.publish.PublishScheduler
import app.tuloka.core.security.AppLockManager
import app.tuloka.core.transfer.BackupGate
import app.tuloka.data.local.dao.FileDao
import app.tuloka.data.local.dao.FolderDao
import app.tuloka.data.repository.ActiveChannel
import app.tuloka.domain.model.BackupTrigger
import app.tuloka.domain.model.DriveChannel
import app.tuloka.domain.model.StorageSlice
import app.tuloka.domain.model.TransferProgress
import app.tuloka.domain.model.TransferSection
import app.tuloka.domain.model.UserPreferences
import app.tuloka.domain.repository.BackupRepository
import app.tuloka.domain.repository.ChannelRepository
import app.tuloka.domain.repository.FileRepository
import app.tuloka.domain.repository.SettingsRepository
import app.tuloka.domain.repository.SyncRepository
import app.tuloka.domain.repository.TelegramAuthRepository
import app.tuloka.domain.repository.TransferRepository
import app.tuloka.presentation.common.UiText
import app.tuloka.presentation.common.toUiText
import app.tuloka.resources.Res
import app.tuloka.resources.home_backing_up_new_files
import app.tuloka.resources.home_nothing_new_to_back_up
import app.tuloka.resources.home_send_to_device_added
import app.tuloka.resources.home_send_to_device_failed
import app.tuloka.resources.home_send_to_device_sending
import app.tuloka.resources.home_queued_files
import app.tuloka.resources.home_switched_drive
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val backupRepository: BackupRepository,
    private val syncRepository: SyncRepository,
    private val telegramAuthRepository: TelegramAuthRepository,
    private val networkMonitor: NetworkMonitor,
    private val permissionChecker: PermissionChecker,
    private val appLockManager: AppLockManager,
    private val settingsRepository: SettingsRepository,
    private val fileDao: FileDao,
    private val activeChannel: ActiveChannel,
    private val channelRepository: ChannelRepository,
    private val powerMonitor: PowerMonitor,
    private val folderDao: FolderDao,
    private val publishScheduler: PublishScheduler,
    private val fileImporter: FileImporter
) : ViewModel() {

    private val missingPermissions = MutableStateFlow(permissionChecker.missingCritical())
    private val _scanning = MutableStateFlow(false)
    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)

    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()
    val messages: SharedFlow<UiText> = _messages.asSharedFlow()

    private val activeDrive: Flow<DriveChannel?> = activeChannel.observe()
        .flatMapLatest { chatId ->
            channelRepository.observeChannels().map { channels ->
                channels.firstOrNull { it.chatId == chatId }
            }
        }

    val driveCount: StateFlow<Int> = channelRepository.observeChannels()
        .map { it.size }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1)

    fun cycleDrive(direction: Int) {
        viewModelScope.launch {
            val channels = channelRepository.observeChannels().first()
            if (channels.size < 2) return@launch
            val index = channels.indexOfFirst { it.isActive }
            if (index < 0) return@launch
            val target = channels[(index + direction).mod(channels.size)]
            if (channelRepository.switchTo(target.chatId) is AppResult.Success) {
                _messages.tryEmit(
                    UiText.Resource(Res.string.home_switched_drive, target.displayName)
                )
            }
        }
    }

    @OptIn(FlowPreview::class)
    private val counts: Flow<HomeCounts> = activeChannel.observe().flatMapLatest { chatId ->
        fileDao.observeHomeAggregates(chatId)
            .debounce(COUNTS_DEBOUNCE_MS.milliseconds)
            .distinctUntilChanged()
            .map { aggregates ->
                HomeCounts(
                    total = aggregates.total,
                    remoteBytes = aggregates.remoteBytes,
                    backedUp = aggregates.backedUp,
                    pending = aggregates.queued,
                    failed = aggregates.failed,
                    localOnly = aggregates.localOnly,
                    offlineBytes = aggregates.offlineBytes
                )
            }
    }

    private val countsAndStorage: Flow<Triple<HomeCounts, List<StorageSlice>, Long?>> = combine(
        counts,
        fileRepository.observeStorageByCategory(),
        activeChannel.observe().flatMapLatest { backupRepository.observeLastBackupAt(it) }
    ) { totals, slices, lastBackupAt -> Triple(totals, slices, lastBackupAt) }

    private val transfers: Flow<Pair<TransferProgress, Int>> = activeChannel.observe()
        .flatMapLatest { chatId ->
            combine(
                transferRepository.observeActiveProgress(chatId),
                transferRepository.observeSectionCount(TransferSection.FAILED, chatId)
            ) { progress, failed -> progress to failed }
        }

    val uiState: StateFlow<HomeUiState> = combine(
        countsAndStorage,
        fileRepository.observeRecent(12),
        fileRepository.observeFavoriteFolders(),
        transfers,
        combine(
            backupRepository.observeActiveSession(),
            telegramAuthRepository.connectionState,
            networkMonitor.status,
            missingPermissions,
            combine(
                settingsRepository.preferences,
                syncRepository.syncing,
                activeDrive,
                powerMonitor.charging,
                ::HomeSettings
            )
        ) { session, connection, network, missing, settings ->
            val (prefs, syncing, drive, charging) = settings
            HomeMisc(
                syncing,
                session,
                connection,
                network,
                missing,
                drive,
                prefs.autoBackupEnabled,
                prefs.appLockEnabled,
                prefs.showArchivedFiles,
                prefs.showHiddenFiles,
                prefs.showRecentFiles,
                BackupGate.hold(prefs, network, charging),
                prefs
            )
        }
    ) { countsWithStorage, recents, favorites, transferState, misc ->
        val (progress, failedTransfers) = transferState
        val (counts, storage, lastBackupAt) = countsWithStorage
        val (syncing, session, connection, network, missing, drive) = misc
        val appLockEnabled = misc.appLockEnabled
        val showArchived = misc.showArchivedSection
        val showHidden = misc.showHiddenSection
        HomeUiState(
            loading = false,
            connection = connection,
            offline = network == NetworkStatus.UNAVAILABLE,
            totalFiles = counts.total,
            remoteBytes = counts.remoteBytes,
            backedUpCount = counts.backedUp,
            pendingCount = counts.pending,
            localOnlyCount = counts.localOnly,
            failedCount = counts.failed,
            recentFiles = recents,
            favoriteFolders = favorites,
            activeBackup = session,
            missingPermissions = missing,
            backupFoldersSelected = drive?.activeBackupFolders?.isNotEmpty() == true,
            activeChannel = drive,
            storage = storage,
            autoBackupEnabled = misc.autoBackupEnabled,
            lastBackupAt = lastBackupAt,
            appLockEnabled = appLockEnabled,
            rebuilding = syncing,
            showArchivedSection = showArchived,
            showHiddenSection = showHidden,
            showRecentSection = misc.showRecentSection,
            activeTransferCount = progress.count,
            transferProgress = progress,
            failedTransferCount = failedTransfers,
            offlineBytes = counts.offlineBytes,
            backupHold = misc.backupHold,
            showFirstBackupCelebration = !misc.prefs.firstBackupCelebrated &&
                misc.prefs.onboardingComplete &&
                counts.backedUp > 0 &&
                counts.pending == 0 &&
                session == null &&
                !syncing,
            firstBackupBytes = counts.remoteBytes,
            firstBackupFiles = counts.backedUp
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** A folder scan never reaches files added by hand, or canceled or failed on their way up. */
    fun backUpPending() {
        if (_scanning.value) return
        viewModelScope.launch {
            _scanning.value = true
            val message = when (val result = transferRepository.enqueuePendingUploads()) {
                is AppResult.Success -> if (result.value == 0) {
                    UiText.Resource(Res.string.home_nothing_new_to_back_up)
                } else {
                    UiText.PluralResource(
                        Res.plurals.home_queued_files, result.value,
                        result.value
                    )
                }

                is AppResult.Failure -> result.error.toUiText()
            }
            _scanning.value = false
            _messages.tryEmit(message)
        }
    }

    val pendingSync: StateFlow<PendingSync> = activeChannel.observe()
        .flatMapLatest { chatId ->
            combine(
                fileDao.observePendingPublishCount(chatId),
                folderDao.observePendingPublishCount(chatId)
            ) { files, folders -> PendingSync(files, folders > 0) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PendingSync())

    fun syncNow() = publishScheduler.kick()

    fun retryFailedTransfers() {
        viewModelScope.launch { transferRepository.retryFailed(activeChannel.observe().first()) }
    }

    val sections: StateFlow<HomeSections> = settingsRepository.preferences
        .map(HomeSections::of)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeSections.of(UserPreferences()))

    fun claimFirstConnect(): Boolean = firstConnectClaimed.compareAndSet(false, true)

    private val lockedPromptDismissed = MutableStateFlow(false)

    val lockedFilesPrompt: StateFlow<Int> = combine(
        activeChannel.observe(),
        syncRepository.lockedFileCounts,
        lockedPromptDismissed
    ) { chatId, counts, dismissed ->
        if (dismissed || chatId == null) 0 else counts[chatId] ?: 0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun dismissLockedFilesPrompt() {
        lockedPromptDismissed.value = true
    }

    fun scanNow() {
        if (_scanning.value) return
        viewModelScope.launch {
            _scanning.value = true
            val message = when (val result = backupRepository.startBackup(BackupTrigger.MANUAL)) {
                is AppResult.Success ->
                    if (result.value == null) {
                        UiText.Resource(Res.string.home_nothing_new_to_back_up)
                    } else {
                        UiText.Resource(Res.string.home_backing_up_new_files)
                    }

                is AppResult.Failure -> result.error.toUiText()
            }
            _scanning.value = false
            _messages.tryEmit(message)
        }
    }

    fun pauseBackup(sessionId: String) {
        viewModelScope.launch { backupRepository.pauseBackup(sessionId) }
    }

    fun resumeBackup(sessionId: String) {
        viewModelScope.launch { backupRepository.resumeBackup(sessionId) }
    }

    fun cancelBackup(sessionId: String) {
        viewModelScope.launch { backupRepository.cancelBackup(sessionId) }
    }

    fun dismissFirstBackupCelebration() {
        viewModelScope.launch {
            settingsRepository.update { it.copy(firstBackupCelebrated = true) }
        }
    }

    /** The shared folder that carries hand-picked files between a person's signed-in devices. */
    val dropFolderId: StateFlow<String?> = activeChannel.observe()
        .flatMapLatest {
            fileRepository.observeFolders(parentId = null, showHidden = true, showArchived = true)
                .map { folders ->
                    folders.firstOrNull { it.name.equals(DROP_FOLDER_NAME, ignoreCase = true) }?.id
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Imports hand-picked files into the Tuloka Drop folder and queues them for upload, so every
     * other device signed in to the same Telegram account can open and download them.
     */
    fun sendToDevices(references: List<String>) {
        if (references.isEmpty() || !dropSending.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                _messages.tryEmit(UiText.Resource(Res.string.home_send_to_device_sending))
                val (added, failed) = withContext(Dispatchers.IO) {
                    val folderId = ensureDropFolderId()
                        ?: return@withContext 0 to references.size
                    var added = 0
                    var failed = 0
                    for (reference in references) {
                        for (source in fileImporter.expand(reference)) {
                            val imported = fileImporter.import(source.reference)
                            if (imported == null) {
                                failed++
                                continue
                            }
                            if (addToDrop(imported, folderId)) added++ else failed++
                        }
                    }
                    added to failed
                }
                if (added > 0) {
                    publishScheduler.kick()
                    _messages.tryEmit(UiText.Resource(Res.string.home_send_to_device_added))
                } else if (failed > 0) {
                    _messages.tryEmit(UiText.Resource(Res.string.home_send_to_device_failed))
                }
            } finally {
                dropSending.set(false)
            }
        }
    }

    private suspend fun ensureDropFolderId(): String? {
        fileRepository.observeFolders(parentId = null, showHidden = true, showArchived = true)
            .first()
            .firstOrNull { it.name.equals(DROP_FOLDER_NAME, ignoreCase = true) }
            ?.let { return it.id }
        return when (val created = fileRepository.createFolder(null, DROP_FOLDER_NAME)) {
            is AppResult.Success -> created.value.id
            is AppResult.Failure -> fileRepository
                .observeFolders(parentId = null, showHidden = true, showArchived = true)
                .first()
                .firstOrNull { it.name.equals(DROP_FOLDER_NAME, ignoreCase = true) }
                ?.id
        }
    }

    private suspend fun addToDrop(imported: ImportedFile, folderId: String): Boolean = try {
        val existing = fileRepository.findDuplicate(imported.path)
        if (existing != null) {
            fileImporter.discard(imported)
            if (existing.folderId == folderId) {
                true
            } else {
                when (val copied = fileRepository.copyFiles(listOf(existing.id), folderId)) {
                    is AppResult.Success -> copied.value > 0
                    is AppResult.Failure -> false
                }
            }
        } else {
            when (val result = fileRepository.importLocalFile(imported.path, folderId, imported.name)) {
                is AppResult.Success -> {
                    val file = result.value
                    if (file.folderId == folderId) {
                        if (!file.hasRemoteCopy) {
                            when (transferRepository.enqueueUpload(file.id)) {
                                is AppResult.Success -> true
                                is AppResult.Failure -> false
                            }
                        } else true
                    } else {
                        // The same local path lives in another folder; copy it into the drop and
                        // let the pending uploader pick the fresh local copy up.
                        when (val copied = fileRepository.copyFiles(listOf(file.id), folderId)) {
                            is AppResult.Success -> if (copied.value > 0) {
                                transferRepository.enqueuePendingUploads()
                                true
                            } else false

                            is AppResult.Failure -> false
                        }
                    }
                }

                is AppResult.Failure -> {
                    fileImporter.discard(imported)
                    false
                }
            }
        }
    } catch (e: Exception) {
        fileImporter.discard(imported)
        false
    }

    fun lockNow() = appLockManager.lockNow()

    fun refreshPermissions() {
        missingPermissions.value = permissionChecker.missingCritical()
    }

    private companion object {
        const val COUNTS_DEBOUNCE_MS = 300L
        const val DROP_FOLDER_NAME = "Tuloka Drop"
        val firstConnectClaimed = AtomicBoolean(false)
        val dropSending = AtomicBoolean(false)
    }
}
