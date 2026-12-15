package app.tuloka.core.transfer

import android.content.Context
import android.text.format.Formatter
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.tuloka.core.common.AppNotifications
import app.tuloka.data.local.dao.BackupDao
import app.tuloka.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first

/**
 * Weekly recap of what left the phone: "147 files backed up this week, 2.1 GB safe".
 * Silence on a week with nothing new is intentional.
 */
class WeeklyDigestWorker(
    appContext: Context,
    params: WorkerParameters,
    private val backupDao: BackupDao,
    private val settingsRepository: SettingsRepository,
    private val appNotifications: AppNotifications
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = settingsRepository.preferences.first()
        if (!prefs.onboardingComplete || !prefs.backupNotifications) return Result.success()
        val now = System.currentTimeMillis()
        val since = now - WINDOW_MS
        val files = backupDao.countBackedUpSince(since)
        if (files <= 0) return Result.success()
        val bytes = backupDao.bytesBackedUpSince(since)
        val size = Formatter.formatShortFileSize(applicationContext, bytes)
        appNotifications.createChannels()
        appNotifications.notifyWeeklyDigest(files, size)
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "weekly_digest"
        private const val WINDOW_MS = 7 * 24 * 60 * 60 * 1000L
    }
}
