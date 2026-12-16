package app.tuloka.domain.model

/** Files whose contents are identical, so all but one copy can go. */
data class DuplicateGroup(
    val hash: String,
    val copies: List<DriveFile>
) {
    /** The copy that stays: the one added first, so any links to it keep working. */
    val keep: DriveFile get() = copies.first()

    val duplicates: List<DriveFile> get() = copies.drop(1)

    val sizeBytes: Long get() = keep.sizeBytes

    val wastedBytes: Long get() = copies.sumOf { it.sizeBytes } - sizeBytes
}

fun duplicateGroupsOf(files: List<DriveFile>): List<DuplicateGroup> =
    files.filter { it.contentHash != null }
        .groupBy { it.contentHash.orEmpty() }
        .mapNotNull { (hash, copies) ->
            if (copies.size < 2) {
                null
            } else {
                DuplicateGroup(hash, copies.sortedWith(compareBy({ it.addedAt }, { it.id })))
            }
        }
        .sortedWith(compareByDescending<DuplicateGroup> { it.wastedBytes }.thenBy { it.keep.name })