package app.tuloka.core.transfer

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.tuloka.domain.repository.SettingsRepository
import app.tuloka.domain.repository.SyncFolderRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/**
 * Keeps a synced folder current in the background. The engine itself never deletes, so a pass
 * here can only add files, never remove them.
 */
class SyncFolderWorker(
    appContext: Context,
    params: WorkerParameters,
    private val syncFolderRepository: SyncFolderRepository,
    private val settingsRepository: SettingsRepository
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = settingsRepository.preferences.first()
        if (!prefs.syncFolderEnabled || prefs.syncFolderPath.isBlank()) return Result.success()
        runCatching { syncFolderRepository.runOnce() }
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "sync-folder"

        /** WorkManager will not run periodic work more often than this. */
        private const val INTERVAL_MINUTES = 15L

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SyncFolderWorker>(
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
