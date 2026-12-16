package app.tuloka.domain.model

data class FileQuerySpec(
    val chatId: Long? = null,
    val folderId: String? = null,
    val filterByFolder: Boolean = false,
    val underFolderId: String? = null,
    val categories: List<FileCategory> = emptyList(),
    val nameQuery: String? = null,
    val extension: String? = null,
    val minSizeBytes: Long? = null,
    val maxSizeBytes: Long? = null,
    val modifiedAfter: Long? = null,
    val modifiedBefore: Long? = null,
    val backedUpOnly: Boolean = false,
    val notBackedUpOnly: Boolean = false,
    val favoritesOnly: Boolean = false,
    val availableOfflineOnly: Boolean = false,
    val hiddenOnly: Boolean = false,
    val archivedOnly: Boolean = false,
    val showHidden: Boolean = false,
    val showArchived: Boolean = false,
    /** Folders the shared-Loka rules hide from this person; their files never reach a query. */
    val excludedFolderIds: Set<String> = emptySet(),
    /** Set when the person lost the see-files right, so no row may match. */
    val viewDenied: Boolean = false,
    val sortField: FileSortField = FileSortField.NAME,
    val sortDirection: SortDirection = SortDirection.ASCENDING
)
