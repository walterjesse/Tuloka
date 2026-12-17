package app.tuloka.desktop

import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

class InstanceSignal(directory: File) {

    private val request = File(directory, REQUEST_FILE)
    private val sendRequest = File(directory, SEND_FILE)
    private val rateTestRequest = File(directory, RATE_TEST_FILE)

    fun requestShow(): Boolean {
        runCatching { request.writeText(System.currentTimeMillis().toString()) }
            .onFailure { return false }
        val deadline = System.currentTimeMillis() + ANSWER_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            if (!request.exists()) return true
            Thread.sleep(POLL_MS)
        }
        request.delete()
        return false
    }

    /**
     * Hands file paths to the running instance, used by the Explorer menu. Returns false when no
     * other instance picked the request up.
     */
    /**
     * Asks the running instance to run the Telegram rate probe. Fire and forget: the probe
     * takes minutes, so there is nothing to wait for; the result is written to a file.
     */
    fun requestRateTest(): Boolean {
        runCatching { rateTestRequest.writeText(System.currentTimeMillis().toString()) }
            .onFailure { return false }
        return true
    }

    fun requestSend(paths: List<String>): Boolean {
        if (paths.isEmpty()) return false
        runCatching { sendRequest.writeText(paths.joinToString("\n")) }
            .onFailure { return false }
        val deadline = System.currentTimeMillis() + ANSWER_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            if (!sendRequest.exists()) return true
            Thread.sleep(POLL_MS)
        }
        // The running instance is busy; it still reads the file on its next poll.
        return true
    }

    fun sendRequests(): Flow<List<String>> = flow {
        while (true) {
            if (sendRequest.exists()) {
                val text = runCatching { sendRequest.readText() }.getOrDefault("")
                if (runCatching { sendRequest.delete() }.getOrDefault(false)) {
                    val paths = text.lines().filter { it.isNotBlank() }
                    if (paths.isNotEmpty()) emit(paths)
                }
            }
            delay(POLL_MS.milliseconds)
        }
    }.flowOn(Dispatchers.IO)

    fun rateTestRequests(): Flow<Unit> = flow {
        rateTestRequest.delete()
        while (true) {
            if (rateTestRequest.exists() && rateTestRequest.delete()) emit(Unit)
            delay(POLL_MS.milliseconds)
        }
    }.flowOn(Dispatchers.IO)

    fun showRequests(): Flow<Unit> = flow {
        request.delete()
        while (true) {
            if (request.exists() && request.delete()) emit(Unit)
            delay(POLL_MS.milliseconds)
        }
    }.flowOn(Dispatchers.IO)

    private companion object {
        const val REQUEST_FILE = "show.request"
        const val SEND_FILE = "send.request"
        const val RATE_TEST_FILE = "ratetest.request"
        const val POLL_MS = 500L
        const val ANSWER_TIMEOUT_MS = 3_000L
    }
}
