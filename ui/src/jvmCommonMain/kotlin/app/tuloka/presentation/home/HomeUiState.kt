package app.tuloka.presentation.home

import app.tuloka.core.permissions.AppPermission
import app.tuloka.core.telegram.TelegramConnectionState
import app.tuloka.domain.model.BackupHold
import app.tuloka.domain.model.BackupSession
import app.tuloka.domain.model.DriveChannel
import app.tuloka.domain.model.DriveFile
import app.tuloka.domain.model.DriveFolder
import app.tuloka.domain.model.StorageSlice
import app.tuloka.domain.model.TransferProgress

data class HomeUiState(
    val loading: Boolean = true,
    val connection: TelegramConnectionState = TelegramConnectionState.CONNECTING,
    val offline: Boolean = false,
    val totalFiles: Int = 0,
    val remoteBytes: Long = 0,
    val backedUpCount: Int = 0,
    val pendingCount: Int = 0,
    val localOnlyCount: Int = 0,
    val failedCount: Int = 0,
    val recentFiles: List<DriveFile> = emptyList(),
    val favoriteFolders: List<DriveFolder> = emptyList(),
    val activeBackup: BackupSession? = null,
    val missingPermissions: List<AppPermission> = emptyList(),
    val backupFoldersSelected: Boolean = true,
    val showArchivedSection: Boolean = false,
    val showHiddenSection: Boolean = false,
    val showRecentSection: Boolean = true,
    val rebuilding: Boolean = false,
    val appLockEnabled: Boolean = false,
    val activeTransferCount: Int = 0,
    val transferProgress: TransferProgress = TransferProgress(),
    val transferEtaSeconds: Long? = null,
    val failedTransferCount: Int = 0,
    val offlineBytes: Long = 0,
    val backupHold: BackupHold? = null,
    val activeChannel: DriveChannel? = null,
    val storage: List<StorageSlice> = emptyList(),
    val autoBackupEnabled: Boolean = false,
    val lastBackupAt: Long? = null,
    val showFirstBackupCelebration: Boolean = false,
    val firstBackupBytes: Long = 0,
    val firstBackupFiles: Int = 0
)
