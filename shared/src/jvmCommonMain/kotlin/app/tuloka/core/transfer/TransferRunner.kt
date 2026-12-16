package app.tuloka.core.transfer

import app.tuloka.data.local.entity.TransferEntity

/**
 * What draining the queue needs from a single transfer; [TransferExecutor] does the real work,
 * and tests can watch how many rows run at once without a network.
 */
fun interface TransferRunner {
    suspend fun execute(transfer: TransferEntity): TransferOutcome
}