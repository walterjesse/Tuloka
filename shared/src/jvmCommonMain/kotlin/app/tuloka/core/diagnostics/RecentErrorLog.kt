package app.tuloka.core.diagnostics

import java.text.SimpleDateFormat
import java.util.Date

/**
 * In-memory ring of recent failure descriptions for the diagnostics export.
 * Never persisted, never leaves the device, and cleared when the app restarts.
 */
object RecentErrorLog {

    private const val CAPACITY = 50

    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss")

    private val entries = ArrayDeque<String>()

    @Synchronized
    fun record(source: String, message: String) {
        val at = timeFormat.format(Date())
        entries.addLast("$at  $source: $message")
        while (entries.size > CAPACITY) entries.removeFirst()
    }

    /** Most recent first. */
    @Synchronized
    fun snapshot(): List<String> = entries.asReversed().toList()

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
