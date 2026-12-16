package app.tuloka.data.repository

import app.tuloka.core.common.AppResult
import app.tuloka.core.network.NetworkMonitor
import app.tuloka.core.network.NetworkStatus
import app.tuloka.core.publish.PublishScheduler
import app.tuloka.domain.model.DriveFile
import app.tuloka.domain.model.FileQuerySpec
import app.tuloka.domain.repository.FileRepository
import app.tuloka.domain.repository.SettingsRepository
import app.tuloka.domain.repository.SyncFolderConfig
import app.tuloka.domain.repository.SyncFolderError
import app.tuloka.domain.repository.SyncFolderReport
import app.tuloka.domain.repository.SyncFolderRepository
import app.tuloka.domain.repository.TransferRepository
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SyncFolderRepositoryImpl(
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val settingsRepository: SettingsRepository,
    private val publishScheduler: PublishScheduler,
    private val networkMonitor: NetworkMonitor
) : SyncFolderRepository {

    private val runLock = Mutex()
    private val _report = MutableStateFlow(SyncFolderReport())
    private val _syncing = MutableStateFlow(false)

    override val report: StateFlow<SyncFolderReport> = _report.asStateFlow()

    override val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    override val config: Flow<SyncFolderConfig> = settingsRepository.preferences.map { prefs ->
        SyncFolderConfig(
            enabled = prefs.syncFolderEnabled,
            localPath = prefs.syncFolderPath,
            remoteFolderId = prefs.syncFolderRemoteId.takeIf { it.isNotBlank() },
            lastSyncAt = prefs.syncFolderLastSyncAt
        )
    }

    override suspend fun setEnabled(enabled: Boolean) {
        settingsRepository.update { it.copy(syncFolderEnabled = enabled) }
    }

    override suspend fun setLocalPath(path: String) {
        settingsRepository.update { prefs ->
            val normalized = path.trim()
            if (prefs.syncFolderPath == normalized) {
                prefs
            } else {
                prefs.copy(
                    syncFolderPath = normalized,
                    syncFolderRemoteId = "",
                    syncFolderLastSyncAt = 0L
                )
            }
        }
    }

    override suspend fun runOnce(): SyncFolderReport = runLock.withLock {
        if (!settingsRepository.preferences.first().syncFolderEnabled) {
            return@withLock SyncFolderReport()
        }
        _syncing.value = true
        try {
            val result = runCatching { sync() }
                .getOrElse { SyncFolderReport(finishedAt = System.currentTimeMillis(), failed = 1) }
            _report.value = result
            settingsRepository.update { it.copy(syncFolderLastSyncAt = result.finishedAt) }
            return@withLock result
        } finally {
            _syncing.value = false
        }
    }

    private suspend fun sync(): SyncFolderReport {
        val prefs = settingsRepository.preferences.first()
        val localRoot = File(prefs.syncFolderPath)
        if (prefs.syncFolderPath.isBlank() || !localRoot.isDirectory) {
            return failure(SyncFolderError.FOLDER_MISSING)
        }
        if (networkMonitor.currentStatus() == NetworkStatus.UNAVAILABLE) {
            return failure(SyncFolderError.OFFLINE)
        }
        val remoteRootId = ensureRemoteFolder(prefs.syncFolderRemoteId, localRoot.name)
            ?: return failure(SyncFolderError.REMOTE_FOLDER)

        var uploaded = 0
        var downloaded = 0
        var skipped = 0
        var failed = 0

        for (file in localFiles(localRoot)) {
            when (upload(file, localRoot, remoteRootId)) {
                Outcome.DONE -> uploaded++
                Outcome.SKIPPED -> skipped++
                Outcome.FAILED -> failed++
            }
        }
        if (uploaded > 0) publishScheduler.kick()

        val remote = mutableListOf<RemoteEntry>()
        collectRemote(remoteRootId, "", remote, 0)
        for (entry in remote.sortedBy { it.file.sizeBytes }) {
            when (download(entry, localRoot)) {
                Outcome.DONE -> downloaded++
                Outcome.SKIPPED -> skipped++
                Outcome.FAILED -> failed++
            }
        }

        return SyncFolderReport(
            uploaded = uploaded,
            downloaded = downloaded,
            skipped = skipped,
            failed = failed,
            finishedAt = System.currentTimeMillis()
        )
    }

    private suspend fun upload(file: File, localRoot: File, remoteRootId: String): Outcome {
        val relativeParent = file.parentFile
            ?.relativeToOrNull(localRoot)
            ?.invariantSeparatorsPath
            ?.takeIf { it.isNotEmpty() && it != "." }
            .orEmpty()
        val folderId = if (relativeParent.isEmpty()) {
            remoteRootId
        } else {
            runCatching { fileRepository.resolveImportFolder(relativeParent, remoteRootId) }
                .getOrNull() ?: return Outcome.FAILED
        }
        // Same name and size means the Loka already holds this exact file.
        val sameSize = fileRepository.fileIdsNamed(folderId, file.name)
            .mapNotNull { id -> runCatching { fileRepository.getFile(id) }.getOrNull() }
            .any { it.sizeBytes == file.length() }
        if (sameSize) return Outcome.SKIPPED

        return when (val imported = fileRepository.importLocalFile(file.absolutePath, folderId, file.name)) {
            is AppResult.Success -> {
                val driveFile = imported.value
                when {
                    driveFile.hasRemoteCopy && driveFile.folderId == folderId -> Outcome.SKIPPED
                    transferRepository.enqueueUpload(driveFile.id) is AppResult.Success -> Outcome.DONE
                    else -> Outcome.FAILED
                }
            }

            is AppResult.Failure -> Outcome.FAILED
        }
    }

    private suspend fun download(entry: RemoteEntry, localRoot: File): Outcome {
        val target = File(localRoot, entry.relativePath)
        if (target.exists() && target.length() == entry.file.sizeBytes) return Outcome.SKIPPED

        val localCopy = entry.file.localPath
            ?.let(::File)
            ?.takeIf { it.exists() && it.length() == entry.file.sizeBytes }
        if (localCopy == null) {
            if (transferRepository.enqueueDownload(entry.file.id) is AppResult.Failure) {
                return Outcome.FAILED
            }
            // Give small files a chance to land in this pass; large ones finish later.
            val fetched = awaitLocalCopy(entry.file.id, entry.file.sizeBytes)
                ?: return Outcome.SKIPPED
            return if (copyOut(fetched, target, entry.file)) Outcome.DONE else Outcome.FAILED
        }
        return if (copyOut(localCopy, target, entry.file)) Outcome.DONE else Outcome.FAILED
    }

    private suspend fun awaitLocalCopy(fileId: String, sizeBytes: Long): File? {
        val deadline = System.currentTimeMillis() + if (sizeBytes > LARGE_FILE_BYTES) {
            LARGE_FILE_WAIT_MS
        } else {
            SMALL_FILE_WAIT_MS
        }
        while (System.currentTimeMillis() < deadline) {
            val path = runCatching { fileRepository.getFile(fileId) }.getOrNull()?.localPath
            if (path != null && File(path).exists()) return File(path)
            delay(WAIT_POLL_MS)
        }
        return null
    }

    private fun copyOut(source: File, target: File, file: DriveFile): Boolean {
        val destination = if (target.exists() && target.length() != source.length()) {
            // Both sides changed: keep both instead of picking a winner.
            val suffix = " (Loka)"
            val base = target.nameWithoutExtension
            val extension = target.extension.takeIf { it.isNotEmpty() }?.let { ".$it" }.orEmpty()
            File(target.parentFile, "$base$suffix$extension")
        } else {
            target
        }
        return runCatching {
            destination.parentFile?.mkdirs()
            source.copyTo(destination, overwrite = false)
            if (file.modifiedAt > 0) destination.setLastModified(file.modifiedAt)
            true
        }.getOrDefault(false)
    }

    private suspend fun collectRemote(
        folderId: String,
        prefix: String,
        out: MutableList<RemoteEntry>,
        depth: Int
    ) {
        if (depth > MAX_DEPTH || out.size >= MAX_FILES) return
        val files = runCatching { fileRepository.observeFiles(filesSpec(folderId)).first() }
            .getOrDefault(emptyList())
        for (file in files) {
            if (!file.hasRemoteCopy || file.isTrashed) continue
            out += RemoteEntry(file, prefix + file.name)
        }
        val folders = runCatching {
            fileRepository.observeFolders(
                parentId = folderId,
                showHidden = false,
                showArchived = false
            ).first()
        }.getOrDefault(emptyList())
        for (folder in folders) {
            collectRemote(folderId = folder.id, prefix = prefix + folder.name + "/", out, depth + 1)
        }
    }

    private suspend fun ensureRemoteFolder(savedId: String, localName: String): String? {
        if (savedId.isNotBlank() && fileRepository.getFolder(savedId) != null) return savedId
        val wanted = localName.trim().ifBlank { SyncFolderRepository.DEFAULT_REMOTE_FOLDER }
        val existing = runCatching {
            fileRepository.observeFolders(parentId = null, showHidden = true, showArchived = true)
                .first()
        }.getOrDefault(emptyList())
            .firstOrNull { it.name.equals(wanted, ignoreCase = true) }
        val id = existing?.id ?: when (val created = fileRepository.createFolder(null, wanted)) {
            is AppResult.Success -> created.value.id
            is AppResult.Failure -> null
        }
        id ?: return null
        settingsRepository.update { it.copy(syncFolderRemoteId = id) }
        return id
    }

    private fun localFiles(root: File): List<File> = root.walkTopDown()
        .onEnter { dir -> dir == root || !isIgnored(dir.name) }
        .filter { it.isFile && !isIgnored(it.name) }
        .take(MAX_FILES)
        .toList()

    private fun isIgnored(name: String): Boolean =
        name.startsWith(".") || name.startsWith("~$") || name.lowercase() in IGNORED_NAMES

    private fun filesSpec(folderId: String) = FileQuerySpec(
        folderId = folderId,
        filterByFolder = true,
        showHidden = false,
        showArchived = false
    )

    private fun failure(error: SyncFolderError) =
        SyncFolderReport(finishedAt = System.currentTimeMillis(), error = error)

    private enum class Outcome { DONE, SKIPPED, FAILED }

    private data class RemoteEntry(val file: DriveFile, val relativePath: String)

    private companion object {
        const val MAX_FILES = 5_000
        const val MAX_DEPTH = 12
        const val LARGE_FILE_BYTES = 20L * 1024 * 1024
        const val WAIT_POLL_MS = 700L
        const val SMALL_FILE_WAIT_MS = 15_000L
        const val LARGE_FILE_WAIT_MS = 45_000L
        val IGNORED_NAMES = setOf(
            "thumbs.db",
            "desktop.ini",
            "node_modules",
            "system volume information",
            "recycle.bin"
        )
    }
}
