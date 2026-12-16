package app.tuloka.core.transfer

import app.tuloka.core.telegram.TelegramPacer

/**
 * How long the queue still needs, in seconds. Telegram paces message-creating calls per account,
 * so a queue is never faster than one file per [TelegramPacer.MESSAGES_PER_MINUTE] however wide
 * the pipe is; this reports whichever limit binds.
 */
object QueueEstimate {

    /** Lowest realistic spacing between two file messages, from the account-wide pacer. */
    val messageSpacingMillis: Long = 60_000L / TelegramPacer.MESSAGES_PER_MINUTE

    fun secondsRemaining(filesLeft: Int, bytesLeft: Long, bytesPerSecond: Long): Long? {
        if (filesLeft <= 0) return null
        val paced = filesLeft.toLong() * messageSpacingMillis / 1000L
        val bandwidth = if (bytesPerSecond > 0 && bytesLeft > 0) {
            bytesLeft / bytesPerSecond
        } else {
            0L
        }
        return maxOf(paced, bandwidth)
    }
}