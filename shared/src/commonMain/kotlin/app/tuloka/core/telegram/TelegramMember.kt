package app.tuloka.core.telegram

/** Where a person stands in the Loka's Telegram group, before Tuloka's own roles. */
enum class TelegramMemberStatus {
    OWNER,
    ADMINISTRATOR,
    MEMBER,
    RESTRICTED,
    LEFT,
    BANNED,
    UNKNOWN
}

/** How many people one page of the member list returns. */
const val TELEGRAM_MEMBER_PAGE_LIMIT = 200

data class TelegramMember(
    val userId: Long,
    val displayName: String,
    val username: String?,
    val status: TelegramMemberStatus,
    val joinedAt: Long
)

/**
 * TDLib stores an invite link's expiry date in a signed 32-bit field. Days past 2038 would wrap
 * into the past (or a negative value), so clamp them while keeping 0 for "never expires".
 */
fun inviteExpirationDate(
    expiryDays: Int?,
    nowSeconds: Long = System.currentTimeMillis() / 1000L
): Int {
    if (expiryDays == null || expiryDays <= 0) return 0
    val maxDays = ((Int.MAX_VALUE.toLong() - nowSeconds) / SECONDS_PER_DAY).coerceAtLeast(0L)
    val seconds = nowSeconds + minOf(expiryDays.toLong(), maxDays) * SECONDS_PER_DAY
    return seconds.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
}

private const val SECONDS_PER_DAY = 86_400L
