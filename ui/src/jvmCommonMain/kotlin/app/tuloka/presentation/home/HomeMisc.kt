package app.tuloka.presentation.home

import app.tuloka.core.network.NetworkStatus
import app.tuloka.core.permissions.AppPermission
import app.tuloka.core.telegram.TelegramConnectionState
import app.tuloka.domain.model.BackupHold
import app.tuloka.domain.model.BackupSession
import app.tuloka.domain.model.DriveChannel
import app.tuloka.domain.model.UserPreferences

internal data class HomeMisc(
    val syncing: Boolean,
    val session: BackupSession?,
    val connection: TelegramConnectionState,
    val network: NetworkStatus,
    val missing: List<AppPermission>,
    val activeDrive: DriveChannel?,
    val autoBackupEnabled: Boolean,
    val appLockEnabled: Boolean,
    val showArchivedSection: Boolean,
    val showHiddenSection: Boolean,
    val showRecentSection: Boolean,
    val backupHold: BackupHold?,
    val prefs: UserPreferences
)
