package app.tuloka.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tuloka.core.common.AppResult
import app.tuloka.core.network.NetworkMonitor
import app.tuloka.core.network.NetworkStatus
import app.tuloka.core.permissions.PermissionChecker
import app.tuloka.core.power.PowerMonitor
import app.tuloka.core.publish.PublishScheduler
import app.tuloka.core.security.AppLockManager
import app.tuloka.core.transfer.BackupGate
import app.tuloka.core.transfer.QueueEstimate
import app.tuloka.data.local.dao.FileDao
import app.tuloka.data.local.dao.FolderDao
import app.tuloka.data.repository.ActiveChannel
import app.tuloka.domain.model.BackupTrigger
import app.tuloka.domain.model.DriveChannel
import app.tuloka.domain.model.DriveFile
import app.tuloka.domain.model.StorageSlice
import app.tuloka.domain.model.TransferProgress
import app.tuloka.domain.model.TransferSection
import app.tuloka.domain.model.UserPreferences
import app.tuloka.domain.repository.BackupRepository
import app.tuloka.domain.repository.ChannelRepository
import app.tuloka.domain.repository.DropRepository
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
import app.tuloka.resources.home_send_text_failed
import app.tuloka.resources.home_send_text_sent
import app.tuloka.resources.home_drop_download_started
import app.tuloka.resources.home_drop_nothing_new
import app.tuloka.resources.home_drop_waiting_wifi
import app.tuloka.resources.home_queued_files
import app.tuloka.resources.home_switched_drive
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds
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
    private val dropRepository: DropRepository
) : ViewModel() {

    private val missingPermissions = MutableStateFlow(permissionChecker.missingCritical())
    private val _scanning = MutableStateFlow(false)
    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)
    private val _dropSending = MutableStateFlow(false)

    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()
    val dropSending: StateFlow<Boolean> = _dropSending.asStateFlow()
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

    private val transfers: Flow<Triple<TransferProgress, Int, Long>> = activeChannel.observe()
        .flatMapLatest { chatId ->
            combine(
                transferRepository.observeActiveProgress(chatId),
                transferRepository.observeSectionCount(TransferSection.FAILED, chatId),
                transferRepository.observeActiveSpeed(chatId)
            ) { progress, failed, speed -> Triple(progress, failed, speed) }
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
        val (progress, failedTransfers, activeSpeed) = transferState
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
            transferEtaSeconds = QueueEstimate.secondsRemaining(
                filesLeft = progress.count,
                bytesLeft = (progress.totalBytes - progress.doneBytes).coerceAtLeast(0L),
                bytesPerSecond = activeSpeed
            ),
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
    val dropFolderId: StateFlow<String?> = dropRepository.observeFolder()
        .map { folder -> folder?.id }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Files other devices dropped that have not been downloaded here yet. */
    val dropArrivals: StateFlow<List<DriveFile>> = dropRepository.observeArrivals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Imports hand-picked files into the Tuloka Drop folder and queues them for upload, so every
     * other device signed in to the same Telegram account can open and download them.
     */
    fun sendToDevices(references: List<String>) {
        if (references.isEmpty() || _dropSending.value) return
        viewModelScope.launch {
            _dropSending.value = true
            try {
                _messages.tryEmit(UiText.Resource(Res.string.home_send_to_device_sending))
                val report = dropRepository.send(references)
                when {
                    report.total > 0 -> _messages.tryEmit(
                        UiText.Resource(Res.string.home_send_to_device_added)
                    )

                    report.isFailure -> _messages.tryEmit(
                        UiText.Resource(Res.string.home_send_to_device_failed)
                    )
                }
            } finally {
                _dropSending.value = false
            }
        }
    }

    /** Shares a link, code or short note with the person's other devices through the Drop. */
    fun sendText(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val result = dropRepository.sendText(text)
            _messages.tryEmit(
                if (result is AppResult.Success) {
                    UiText.Resource(Res.string.home_send_text_sent)
                } else {
                    UiText.Resource(Res.string.home_send_text_failed)
                }
            )
        }
    }

    /** Pulls every waiting Drop file onto this device, honouring the Wi-Fi-only preference. */
    fun downloadDropArrivals() {
        viewModelScope.launch {
            val report = dropRepository.downloadArrivals()
            when {
                report.queued > 0 -> _messages.tryEmit(
                    UiText.Resource(Res.string.home_drop_download_started, report.queued)
                )

                report.waitingForWifi -> _messages.tryEmit(
                    UiText.Resource(Res.string.home_drop_waiting_wifi)
                )

                else -> _messages.tryEmit(UiText.Resource(Res.string.home_drop_nothing_new))
            }
        }
    }

    /** Opening the Drop counts as reading it, so the Home badge clears. */
    fun markDropSeen() {
        viewModelScope.launch { dropRepository.markArrivalsSeen() }
    }

    fun lockNow() = appLockManager.lockNow()

    fun refreshPermissions() {
        missingPermissions.value = permissionChecker.missingCritical()
    }

    private companion object {
        const val COUNTS_DEBOUNCE_MS = 300L
        val firstConnectClaimed = AtomicBoolean(false)
    }
}
