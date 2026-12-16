package app.tuloka.domain.model

/** Which rights each role carries. An admin tunes the roles; the owner is fixed. */
data class LokaPolicy(
    val allowed: Map<LokaRole, Set<LokaPermission>> = LokaPolicy.defaults()
) {

    fun allows(role: LokaRole?, permission: LokaPermission): Boolean {
        if (role == null) return false
        if (role == LokaRole.OWNER) return true
        return allowed[role].orEmpty().contains(permission)
    }

    fun permissionsOf(role: LokaRole?): Set<LokaPermission> =
        if (role == LokaRole.OWNER) {
            LokaPermission.entries.toSet()
        } else {
            allowed[role].orEmpty()
        }

    companion object {
        fun defaults(): Map<LokaRole, Set<LokaPermission>> = mapOf(
            LokaRole.OWNER to LokaPermission.entries.toSet(),
            LokaRole.ADMIN to setOf(
                LokaPermission.VIEW_FILES,
                LokaPermission.UPLOAD,
                LokaPermission.DOWNLOAD,
                LokaPermission.DELETE,
                LokaPermission.INVITE,
                LokaPermission.MANAGE_ROLES,
                LokaPermission.VIEW_HIDDEN
            ),
            LokaRole.MEMBER to setOf(
                LokaPermission.VIEW_FILES,
                LokaPermission.UPLOAD,
                LokaPermission.DOWNLOAD
            ),
            LokaRole.VIEWER to setOf(LokaPermission.VIEW_FILES)
        )
    }
}
