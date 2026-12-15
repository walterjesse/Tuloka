package app.tuloka.domain.repository

import app.tuloka.core.common.AppResult
import app.tuloka.domain.model.BackupSession
import app.tuloka.domain.model.BackupTrigger
import kotlinx.coroutines.flow.Flow

interface BackupRepository {

    fun observeActiveSession(): Flow<BackupSession?>

    fun observeLastBackupAt(chatId: Long?): Flow<Long?>

    /** Returns the session id, or null when there is nothing to back up. */
    suspend fun startBackup(trigger: BackupTrigger): AppResult<String?>

    suspend fun pauseBackup(sessionId: String)

    suspend fun resumeBackup(sessionId: String)

    suspend fun cancelBackup(sessionId: String)

    suspend fun syncActiveSessionWithSelection()

    /** Called at startup so a session whose transfers finished while the app was dead settles. */
    suspend fun refreshActiveSession()
}
