package app.tuloka.domain.model

/** Where a person stands in Telegram, mirrored so the list survives a failed sync. */
enum class LokaTelegramStatus {
    OWNER,
    ADMINISTRATOR,
    MEMBER,
    RESTRICTED,
    LEFT,
    BANNED,
    UNKNOWN
}

data class LokaMember(
    val userId: Long,
    val displayName: String,
    val username: String?,
    val role: LokaRole,
    val status: LokaTelegramStatus,
    val joinedAt: Long
)
