package app.tuloka.domain.model

/** What a person counts as in a shared Loka. The owner keeps every right, so nobody can be locked out. */
enum class LokaRole {
    OWNER,
    ADMIN,
    MEMBER,
    VIEWER;

    /** Who may change someone's role: owners everyone, admins only the two lower ones. */
    fun canChangeRole(target: LokaRole): Boolean = when (this) {
        OWNER -> true
        ADMIN -> target == MEMBER || target == VIEWER
        MEMBER, VIEWER -> false
    }
}
