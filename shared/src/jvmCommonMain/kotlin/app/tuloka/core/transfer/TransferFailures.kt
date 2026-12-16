package app.tuloka.core.transfer

/** Why a transfer failed, so a long list of red rows can be answered group by group. */
enum class TransferFailureKind {
    RATE_LIMIT,
    MISSING_SOURCE,
    DAMAGED,
    NO_SPACE,
    OTHER
}

/**
 * Errors are stored as the sentence the user sees, in their language, so a group is recognised by
 * matching the same sentences the executor produced rather than by parsing them.
 */
object TransferFailures {

    fun classify(error: String?, messages: TransferErrorMessages): TransferFailureKind {
        if (error.isNullOrBlank()) return TransferFailureKind.OTHER
        val lower = error.lowercase()
        if (error == messages.rateLimited ||
            sameShape(error, messages.rateLimitedFor(1)) ||
            RATE_LIMIT_MARKERS.any { it in lower }
        ) {
            return TransferFailureKind.RATE_LIMIT
        }
        if (error == messages.localFileGone ||
            error == messages.noLocalCopy ||
            error == messages.fileRecordMissing ||
            error == messages.noFileReference ||
            error == messages.downloadedMissing ||
            error == messages.noRemoteCopy
        ) {
            return TransferFailureKind.MISSING_SOURCE
        }
        if (error == messages.uploadDamaged ||
            error == messages.verifyFailed ||
            error == messages.decryptionFailed
        ) {
            return TransferFailureKind.DAMAGED
        }
        if (sameShape(error, messages.destinationFull(1)) || sameShape(error, messages.cacheFull(1))) {
            return TransferFailureKind.NO_SPACE
        }
        return TransferFailureKind.OTHER
    }

    /** "Not enough space: 120 MB needed" matches the template however large the number is. */
    private fun sameShape(error: String, template: String): Boolean {
        val shape = digitsOnly(error)
        return shape.isNotEmpty() && shape == digitsOnly(template)
    }

    private fun digitsOnly(text: String): String {
        val shape = StringBuilder(text.length)
        var inNumber = false
        for (char in text) {
            if (char.isDigit()) {
                if (!inNumber) {
                    shape.append('#')
                    inNumber = true
                }
            } else {
                inNumber = false
                shape.append(char)
            }
        }
        return shape.toString()
    }

    private val RATE_LIMIT_MARKERS = listOf(
        "flood",
        "retry after",
        "too many requests",
        "rate limit",
        "slow down"
    )
}