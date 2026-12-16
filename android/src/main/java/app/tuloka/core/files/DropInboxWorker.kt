package app.tuloka.core.files

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.tuloka.core.common.AppNotifications
import app.tuloka.domain.repository.DropRepository
import app.tuloka.domain.repository.SettingsRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/**
 * Watches Tuloka Drop in the background so files sent from another device raise a notification
 * and, when allowed, start downloading without the app being opened.
 */
class DropInboxWorker(
    appContext: Context,
    params: WorkerParameters,
    private val dropRepository: DropRepository,
    private val settingsRepository: SettingsRepository,
    private val appNotifications: AppNotifications
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = settingsRepository.preferences.first()
        if (!prefs.dropNotifications && !prefs.dropAutoDownload) return Result.success()
        val arrivals = runCatching { dropRepository.observeArrivals().first() }
            .getOrDefault(emptyList())
        if (arrivals.isEmpty()) return Result.success()
        val signature = arrivals.map { it.id }.sorted().joinToString(",")
        val alreadyAnnounced = prefs.dropNotified == signature
        if (prefs.dropAutoDownload) {
            // Arrivals are retried every run until they reach the device.
            runCatching { dropRepository.autoDownloadArrivals() }
        }
        if (prefs.dropNotifications && !alreadyAnnounced) {
            appNotifications.notifyDropArrivals(arrivals.size)
            runCatching {
                settingsRepository.update { it.copy(dropNotified = signature) }
            }
        }
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "drop-inbox"
        private const val INTERVAL_MINUTES = 15L

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<DropInboxWorker>(
                    INTERVAL_MINUTES,
                    TimeUnit.MINUTES
                )
                    .setConstraints(
                        Constraints.Builder()
                            .setRequiredNetworkType(NetworkType.CONNECTED)
                            .build()
                    )
                    .build()
            )
        }
    }
}
