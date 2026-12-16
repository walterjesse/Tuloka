package app.tuloka.domain.model

/** What the signed-in person may do right now, resolved once so screens stay in sync. */
data class LokaAccess(
    val userId: Long?,
    val role: LokaRole?,
    val permissions: Set<LokaPermission>
) {

    /** Nobody in the member list, so nothing is allowed until the sync lands. */
    val unknown: Boolean get() = role == null

    fun allows(permission: LokaPermission): Boolean = permission in permissions

    companion object {
        val NONE = LokaAccess(null, null, emptySet())
    }
}
