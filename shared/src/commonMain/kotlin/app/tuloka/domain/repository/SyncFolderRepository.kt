package app.tuloka.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class SyncFolderConfig(
    val enabled: Boolean = false,
    val localPath: String = "",
    val remoteFolderId: String? = null,
    val lastSyncAt: Long = 0L
) {
    /** True once a local folder has been chosen. */
    val isReady: Boolean get() = localPath.isNotBlank()
}

enum class SyncFolderError {
    FOLDER_MISSING,
    OFFLINE,
    REMOTE_FOLDER
}

/** What one pass of the two-way folder mirror did. */
data class SyncFolderReport(
    val uploaded: Int = 0,
    val downloaded: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val finishedAt: Long = 0L,
    val error: SyncFolderError? = null
) {
    val moved: Int get() = uploaded + downloaded

    val isEmpty: Boolean get() = moved == 0 && failed == 0 && error == null
}

/**
 * Mirrors one desktop folder into a folder of the same name inside the active Loka, both ways.
 *
 * The first release deliberately never propagates deletions: a file removed on one side stays in
 * the other, so a wrong click can never destroy a backup. Identity is folder + name + size.
 */
interface SyncFolderRepository {

    val config: Flow<SyncFolderConfig>

    val report: StateFlow<SyncFolderReport>

    val syncing: StateFlow<Boolean>

    suspend fun setEnabled(enabled: Boolean)

    /** Changing the folder forgets where the previous one pointed. */
    suspend fun setLocalPath(path: String)

    suspend fun runOnce(): SyncFolderReport

    companion object {
        const val DEFAULT_REMOTE_FOLDER = "Tuloka Sync"
    }
}
