package app.tuloka.presentation.health

import app.tuloka.core.diagnostics.RecentErrorLog
import app.tuloka.presentation.common.Formatters
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Builds the plain-text report copied by "Copy diagnostic info".
 * Labels stay English on purpose: the report is read by support, in any locale.
 * It contains no tokens, keys, file contents or paths — only counts, versions and error summaries.
 */
object DiagnosticsText {

    fun build(
        appVersion: String,
        platform: String,
        connection: String,
        state: HealthUiState,
        now: Long = System.currentTimeMillis(),
        maxRecentErrors: Int = 20
    ): String {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(Date(now))
        val lines = mutableListOf<String>()
        lines += "Tuloka diagnostics"
        lines += "Generated: $time"
        lines += "App version: $appVersion"
        lines += "Platform: $platform"
        lines += "Telegram: $connection"
        lines += "Files in Loka: ${state.totalFiles} (backed up ${state.backedUpFiles}, waiting ${state.queuedFiles}, only on device ${state.localOnlyFiles}, failed ${state.failedFiles})"
        lines += "Stored in Telegram: ${Formatters.bytes(state.remoteBytes)}"
        lines += "Transfers: ${state.activeTransfers} running, ${state.failedTransfers} failed"
        lines += "Duplicates: ${state.duplicateGroups} groups, ${Formatters.bytes(state.duplicateBytes)} can be freed"
        lines += "Last backup: " + (state.lastBackupAt?.let { SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(Date(it)) } ?: "never")
        val errors = RecentErrorLog.snapshot().take(maxRecentErrors)
        if (errors.isEmpty()) {
            lines += "Recent errors (this session): none"
        } else {
            lines += "Recent errors (this session):"
            errors.forEach { lines += "  $it" }
        }
        return lines.joinToString("\n")
    }

    fun platformName(): String {
        val os = System.getProperty("os.name") ?: "unknown"
        val version = System.getProperty("os.version").orEmpty()
        val arch = System.getProperty("os.arch").orEmpty()
        return listOf(os, version, if (arch.isEmpty()) null else "($arch)")
            .filter { !it.isNullOrBlank() }
            .joinToString(" ")
    }
}
