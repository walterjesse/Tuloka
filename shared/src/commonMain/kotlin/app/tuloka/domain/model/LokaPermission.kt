package app.tuloka.domain.model

/** The rights an admin hands out, checked wherever the action happens. */
enum class LokaPermission {
    VIEW_FILES,
    UPLOAD,
    DOWNLOAD,
    DELETE,
    INVITE,
    MANAGE_ROLES,
    VIEW_HIDDEN
}
