package app.tuloka.domain.repository

import androidx.paging.PagingData
import app.tuloka.core.common.AppResult
import app.tuloka.core.files.LocalCleanup
import app.tuloka.domain.model.DriveFile
import app.tuloka.domain.model.DriveFolder
import app.tuloka.domain.model.FileQuerySpec
import app.tuloka.domain.model.FileSortField
import app.tuloka.domain.model.GalleryDay
import app.tuloka.domain.model.GalleryEntry
import app.tuloka.domain.model.LinkMetadata
import app.tuloka.domain.model.MediaAlbum
import app.tuloka.domain.model.SortDirection
import app.tuloka.domain.model.StorageSlice
import kotlinx.coroutines.flow.Flow

interface FileRepository {

    fun pagedFiles(spec: FileQuerySpec): Flow<PagingData<DriveFile>>

    fun pagedGallery(spec: FileQuerySpec): Flow<PagingData<GalleryEntry>>

    fun observeHiddenAlbums(sortField: FileSortField, direction: SortDirection): Flow<List<MediaAlbum>>

    fun observeArchivedAlbums(sortField: FileSortField, direction: SortDirection): Flow<List<MediaAlbum>>

    fun observeFavoritesAlbum(sortField: FileSortField): Flow<MediaAlbum?>

    fun galleryDays(spec: FileQuerySpec): Flow<List<GalleryDay>>

    fun observeFiles(spec: FileQuerySpec): Flow<List<DriveFile>>

    suspend fun fileIdsInTree(folderId: String): List<String>

    /** Ids of every file matching [spec], including pages not loaded yet. */
    suspend fun fileIds(spec: FileQuerySpec): List<String>

    fun observeFile(id: String): Flow<DriveFile?>

    suspend fun getFile(id: String): DriveFile?

    suspend fun getFiles(ids: List<String>): List<DriveFile>

    fun observeRecent(limit: Int): Flow<List<DriveFile>>

    /** Live files that share a content hash with another live file in the drive. */
    fun observeDuplicateFiles(chatId: Long? = null): Flow<List<DriveFile>>

    fun observeAlbums(sortField: FileSortField, direction: SortDirection): Flow<List<MediaAlbum>>

    fun observeFolders(
        parentId: String?,
        showHidden: Boolean,
        showArchived: Boolean,
        sortField: FileSortField = FileSortField.NAME,
        sortDirection: SortDirection = SortDirection.ASCENDING
    ): Flow<List<DriveFolder>>

    fun searchFolders(
        nameQuery: String,
        showHidden: Boolean = false,
        showArchived: Boolean = false,
        underFolderId: String? = null
    ): Flow<List<DriveFolder>>

    fun observeStorageByCategory(): Flow<List<StorageSlice>>

    fun observeFolder(id: String): Flow<DriveFolder?>

    fun observeFolderPath(id: String): Flow<List<DriveFolder>>

    suspend fun getFolder(id: String): DriveFolder?

    fun observeFavoriteFolders(): Flow<List<DriveFolder>>

    fun observeAvailableOfflineFolders(): Flow<List<DriveFolder>>

    /** Files available offline, directly or through a folder, with no copy on this device. */
    fun observeAvailableOfflineMissingIds(): Flow<List<String>>

    fun observeArchivedFolders(): Flow<List<DriveFolder>>

    fun observeHiddenFolders(): Flow<List<DriveFolder>>

    suspend fun createFolder(parentId: String?, name: String): AppResult<DriveFolder>

    suspend fun folderNamesIn(parentId: String?): List<String>

    suspend fun fileIdsNamed(folderId: String?, name: String): List<String>

    suspend fun renameFile(id: String, newName: String): AppResult<Unit>

    suspend fun renameFolder(id: String, newName: String): AppResult<Unit>

    suspend fun moveFiles(ids: List<String>, targetFolderId: String?): AppResult<Unit>

    /**
     * Backed-up files are copied server side without uploading again; returns how many copies were
     * made.
     */
    suspend fun copyFiles(ids: List<String>, targetFolderId: String?): AppResult<Int>

    suspend fun moveFolder(id: String, targetParentId: String?): AppResult<Unit>

    suspend fun setFilesFavorite(ids: List<String>, favorite: Boolean)

    suspend fun setFilesAvailableOffline(ids: List<String>, available: Boolean)

    suspend fun setFilesHidden(ids: List<String>, hidden: Boolean)

    suspend fun setFilesArchived(ids: List<String>, archived: Boolean)

    suspend fun setFolderFavorite(id: String, favorite: Boolean)

    suspend fun setFolderHidden(id: String, hidden: Boolean)

    suspend fun setFolderArchived(id: String, archived: Boolean)

    suspend fun setFolderIcon(id: String, icon: String?)

    suspend fun setFolderAvailableOffline(id: String, available: Boolean)

    suspend fun importLocalFile(
        localPath: String,
        folderId: String?,
        displayName: String? = null
    ): AppResult<DriveFile>

    fun observeFilesByIds(ids: List<String>): Flow<List<DriveFile>>

    suspend fun filesByIds(ids: List<String>): List<DriveFile>

    /** So a copy deleted outside the app stops looking downloaded. */
    suspend fun reconcileLocalCopies(ids: List<String>)

    /**
     * Editing replaces the stored copy and its message, so the upload path keeps owning encryption
     * and manifests.
     */
    suspend fun saveNote(
        fileId: String?,
        folderId: String?,
        title: String,
        body: String
    ): AppResult<String>

    suspend fun readNote(fileId: String): AppResult<String>

    suspend fun linkPreview(url: String): LinkMetadata?

    suspend fun findDuplicate(localPath: String): DriveFile?

    suspend fun sweepImportOrphans()

    suspend fun resolveImportFolder(relativePath: String, parentId: String?): String?

    suspend fun reviveTrashedCopy(localPath: String, folderId: suspend () -> String?): DriveFile?

    /** Removes only the local copy; remote copy must be verified first. */
    suspend fun deleteLocalCopy(ids: List<String>): AppResult<LocalCleanup>

    fun observeReclaimableBytes(): Flow<Long>

    suspend fun freeUpSpace(): AppResult<LocalCleanup>

    fun needsLocalCopyConsent(): Boolean
}
