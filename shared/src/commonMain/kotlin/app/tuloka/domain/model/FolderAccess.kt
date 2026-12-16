package app.tuloka.domain.model

/** A folder exception. No row means the person's role decides. */
data class FolderAccess(
    val folderId: String,
    val userId: Long,
    val level: FolderAccessLevel
) {

    companion object {

        /** What a read-only folder keeps, whatever the role says. */
        val viewOnly: Set<LokaPermission> = setOf(
            LokaPermission.VIEW_FILES,
            LokaPermission.DOWNLOAD
        )
    }
}

/** Applies the folder exception on top of the role, so every screen asks the same question. */
fun effectivePermissions(
    role: LokaRole?,
    policy: LokaPolicy,
    override: FolderAccess?
): Set<LokaPermission> {
    val base = policy.permissionsOf(role)
    return when (override?.level) {
        null, FolderAccessLevel.FULL -> base
        FolderAccessLevel.VIEW -> base.filter { it in FolderAccess.viewOnly }.toSet()
        FolderAccessLevel.NONE -> emptySet()
    }
}
