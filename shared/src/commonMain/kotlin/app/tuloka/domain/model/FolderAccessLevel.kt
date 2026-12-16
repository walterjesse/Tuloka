package app.tuloka.domain.model

/** One folder's exception for one person: hidden, read-only, or left to the role. */
enum class FolderAccessLevel {
    NONE,
    VIEW,
    FULL
}
