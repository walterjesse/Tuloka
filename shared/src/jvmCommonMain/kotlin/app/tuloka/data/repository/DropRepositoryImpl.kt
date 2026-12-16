package app.tuloka.data.repository

import app.tuloka.core.common.AppError
import app.tuloka.core.common.AppResult
import app.tuloka.core.files.AppStoragePaths
import app.tuloka.core.files.FileImporter
import app.tuloka.core.files.FileNameUtils
import app.tuloka.core.files.ImportedFile
import app.tuloka.core.files.ImportSource
import app.tuloka.core.network.NetworkMonitor
import app.tuloka.core.network.NetworkStatus
import app.tuloka.core.publish.PublishScheduler
import app.tuloka.domain.model.DriveFile
import app.tuloka.domain.model.DriveFolder
import app.tuloka.domain.model.FileQuerySpec
import app.tuloka.domain.model.FileSortField
import app.tuloka.domain.model.SortDirection
import app.tuloka.domain.repository.DropDownloadReport
import app.tuloka.domain.repository.DropRepository
import app.tuloka.domain.repository.DropSendReport
import app.tuloka.domain.repository.FileRepository
import app.tuloka.domain.repository.SettingsRepository
import app.tuloka.domain.repository.TransferRepository
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(ExperimentalCoroutinesApi::class)
class DropRepositoryImpl(
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val settingsRepository: SettingsRepository,
    private val fileImporter: FileImporter,
    private val publishScheduler: PublishScheduler,
    private val networkMonitor: NetworkMonitor,
    private val storagePaths: AppStoragePaths
) : DropRepository {

    private val sending = Mutex()

    private fun folderFlow(): Flow<DriveFolder?> =
        fileRepository.observeFolders(parentId = null, showHidden = true, showArchived = true)
            .map { folders -> folders.firstOrNull { it.isDrop() } }

    override fun observeFolder(): Flow<DriveFolder?> = folderFlow()

    override fun observeArrivals(): Flow<List<DriveFile>> =
        folderFlow().flatMapLatest { folder ->
            if (folder == null) {
                flowOf(emptyList())
            } else {
                combine(
                    fileRepository.observeFiles(arrivalsSpec(folder.id)),
                    settingsRepository.preferences.map { it.dropLastSeenAt }
                ) { files, seen ->
                    files.filter { file ->
                        file.hasRemoteCopy && file.localPath == null && file.addedAt > seen
                    }
                }
            }
        }

    override suspend fun folderId(): String? = folderFlow().first()?.id

    override suspend fun send(references: List<String>): DropSendReport = sending.withLock {
        if (references.isEmpty()) return@withLock DropSendReport(0, 0, 0)
        val folderId = ensureFolderId() ?: return@withLock DropSendReport(0, 0, references.size)
        var added = 0
        var copied = 0
        var failed = 0
        for (reference in references) {
            val sources = runCatching { fileImporter.expand(reference) }
                .getOrElse { listOf(ImportSource(reference, "")) }
            for (source in sources) {
                val imported = runCatching { fileImporter.import(source.reference) }.getOrNull()
                if (imported == null) {
                    failed++
                    continue
                }
                // A picked folder keeps its tree inside the Drop.
                val target = if (source.relativeFolder.isBlank()) {
                    folderId
                } else {
                    runCatching {
                        fileRepository.resolveImportFolder(source.relativeFolder, folderId)
                    }.getOrNull() ?: folderId
                }
                when (placeInDrop(imported, target)) {
                    Placement.ADDED -> added++
                    Placement.COPIED -> copied++
                    Placement.FAILED -> failed++
                }
            }
        }
        if (added + copied > 0) publishScheduler.kick()
        DropSendReport(added, copied, failed)
    }

    override suspend fun addExisting(fileIds: List<String>): AppResult<Int> = sending.withLock {
        if (fileIds.isEmpty()) return@withLock AppResult.Success(0)
        val folderId = ensureFolderId() ?: return@withLock AppResult.Failure(AppError.NotFound)
        val alreadyThere = fileIds.count { id ->
            fileRepository.getFile(id)?.folderId == folderId
        }
        val toCopy = fileIds.filterNot { id ->
            fileRepository.getFile(id)?.folderId == folderId
        }
        if (toCopy.isEmpty()) return@withLock AppResult.Success(alreadyThere)
        when (val copied = fileRepository.copyFiles(toCopy, folderId)) {
            is AppResult.Success -> {
                if (copied.value > 0) publishScheduler.kick()
                AppResult.Success(alreadyThere + copied.value)
            }

            is AppResult.Failure -> AppResult.Failure(copied.error)
        }
    }

    override suspend fun sendText(text: String, title: String?): AppResult<String> {
        val body = text.trim()
        if (body.isEmpty()) return AppResult.Failure(AppError.Unknown("Empty text"))
        val folderId = ensureFolderId() ?: return AppResult.Failure(AppError.NotFound)
        val directory = File(storagePaths.filesDir, OUTBOX_DIR).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val base = title?.trim()?.takeIf { it.isNotEmpty() } ?: "Note"
        val existing = directory.list()?.toSet().orEmpty()
        val name = FileNameUtils.uniqueName("$base $stamp.txt") { it in existing }
        val file = File(directory, name)
        return try {
            file.writeText(body)
            when (val result = fileRepository.importLocalFile(file.absolutePath, folderId, name)) {
                is AppResult.Success -> {
                    transferRepository.enqueueUpload(result.value.id)
                    publishScheduler.kick()
                    AppResult.Success(result.value.id)
                }

                is AppResult.Failure -> {
                    file.delete()
                    AppResult.Failure(result.error)
                }
            }
        } catch (e: Exception) {
            file.delete()
            AppResult.Failure(AppError.Unknown(e.message))
        }
    }

    override suspend fun downloadArrivals(): DropDownloadReport {
        val prefs = settingsRepository.preferences.first()
        if (prefs.dropWifiOnly && networkMonitor.currentStatus() != NetworkStatus.UNMETERED) {
            return DropDownloadReport(queued = 0, waitingForWifi = true)
        }
        val arrivals = observeArrivals().first()
        var queued = 0
        for (file in arrivals) {
            if (transferRepository.enqueueDownload(file.id) is AppResult.Success) queued++
        }
        return DropDownloadReport(queued = queued, waitingForWifi = false)
    }

    override suspend fun autoDownloadArrivals(): DropDownloadReport {
        if (!settingsRepository.preferences.first().dropAutoDownload) return DropDownloadReport.NONE
        return downloadArrivals()
    }

    override suspend fun markArrivalsSeen() {
        val now = System.currentTimeMillis()
        settingsRepository.update { prefs ->
            if (prefs.dropLastSeenAt >= now) prefs else prefs.copy(dropLastSeenAt = now)
        }
    }

    private suspend fun ensureFolderId(): String? {
        folderFlow().first()?.let { return it.id }
        return when (val created = fileRepository.createFolder(null, DropRepository.FOLDER_NAME)) {
            is AppResult.Success -> created.value.id
            is AppResult.Failure -> folderFlow().first()?.id
        }
    }

    private suspend fun placeInDrop(imported: ImportedFile, folderId: String): Placement {
        val existing = runCatching { fileRepository.findDuplicate(imported.path) }.getOrNull()
        if (existing != null) {
            fileImporter.discard(imported)
            if (existing.folderId == folderId) return Placement.COPIED
            return when (val copied = fileRepository.copyFiles(listOf(existing.id), folderId)) {
                is AppResult.Success -> if (copied.value > 0) Placement.COPIED else Placement.FAILED
                is AppResult.Failure -> Placement.FAILED
            }
        }
        return try {
            when (val result = fileRepository.importLocalFile(imported.path, folderId, imported.name)) {
                is AppResult.Success -> {
                    val file = result.value
                    if (file.folderId == folderId) {
                        if (!file.hasRemoteCopy) {
                            when (transferRepository.enqueueUpload(file.id)) {
                                is AppResult.Success -> Placement.ADDED
                                is AppResult.Failure -> Placement.FAILED
                            }
                        } else {
                            Placement.ADDED
                        }
                    } else {
                        // The same local path is already indexed in another folder; copy the
                        // backed-up row into the Drop instead of uploading the bytes again.
                        when (val copied = fileRepository.copyFiles(listOf(file.id), folderId)) {
                            is AppResult.Success -> if (copied.value > 0) {
                                transferRepository.enqueuePendingUploads()
                                Placement.COPIED
                            } else {
                                Placement.FAILED
                            }

                            is AppResult.Failure -> Placement.FAILED
                        }
                    }
                }

                is AppResult.Failure -> {
                    fileImporter.discard(imported)
                    Placement.FAILED
                }
            }
        } catch (e: Exception) {
            fileImporter.discard(imported)
            Placement.FAILED
        }
    }

    private fun DriveFolder.isDrop(): Boolean =
        name.equals(DropRepository.FOLDER_NAME, ignoreCase = true)

    private fun arrivalsSpec(folderId: String) = FileQuerySpec(
        folderId = folderId,
        filterByFolder = true,
        showHidden = true,
        showArchived = true,
        sortField = FileSortField.DATE_ADDED,
        sortDirection = SortDirection.DESCENDING
    )

    private enum class Placement { ADDED, COPIED, FAILED }

    private companion object {
        const val OUTBOX_DIR = "drop-outbox"
    }
}
