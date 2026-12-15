package app.tuloka.core.transfer

import android.content.Context
import android.text.format.DateUtils
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.tuloka.core.common.AppNotifications
import app.tuloka.data.local.dao.BackupDao
import app.tuloka.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first

/**
 * Alerts when automatic backup has silently stopped: nothing is running and no file has
 * reached the Loka for longer than the schedule allows. The usual causes are a revoked
 * Telegram session or a channel that went away.
 */
class BackupHealthWorker(
    appContext: Context,
    params: WorkerParameters,
    private val backupDao: BackupDao,
    private val settingsRepository: SettingsRepository,
    private val appNotifications: AppNotifications
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = settingsRepository.preferences.first()
        if (!prefs.onboardingComplete || !prefs.autoBackupEnabled || !prefs.failureNotifications) {
            appNotifications.cancelBackupStopped()
            return Result.success()
        }
        if (backupDao.activeSession() != null) {
            appNotifications.cancelBackupStopped()
            return Result.success()
        }
        val last = backupDao.lastBackedUpAt()
        if (last == null) {
            // No baseline yet: the first backup owns the message for a new account.
            appNotifications.cancelBackupStopped()
            return Result.success()
        }
        val now = System.currentTimeMillis()
        val intervalMs = prefs.backupIntervalHours.coerceAtLeast(1) * HOUR_MS
        val staleAfter = maxOf(intervalMs * 2, MIN_STALE_MS)
        if (now - last < staleAfter) {
            appNotifications.cancelBackupStopped()
            return Result.success()
        }
        val age = DateUtils.getRelativeTimeSpanString(
            last,
            now,
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE
        ).toString()
        appNotifications.createChannels()
        appNotifications.notifyBackupStopped(age)
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "backup_health"
        private const val HOUR_MS = 60 * 60 * 1000L
        private const val MIN_STALE_MS = 48 * HOUR_MS
    }
}
