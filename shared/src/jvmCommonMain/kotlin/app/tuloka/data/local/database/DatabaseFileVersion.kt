package app.tuloka.data.local.database

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File

/**
 * Reads the schema version stored in a Tuloka database file without opening it through Room, so
 * startup can refuse a database written by a newer version instead of failing inside a worker
 * coroutine with an opaque IllegalStateException.
 */
object DatabaseFileVersion {

    /**
     * PRAGMA user_version of [databaseFile], including changes still in its write-ahead log, or
     * null when the file does not exist or cannot be read.
     */
    fun read(databaseFile: File): Int? {
        if (!databaseFile.isFile) return null
        return runCatching {
            val connection = BundledSQLiteDriver().open(databaseFile.absolutePath)
            try {
                val statement = connection.prepare("PRAGMA user_version")
                try {
                    if (statement.step()) statement.getInt(0) else null
                } finally {
                    statement.close()
                }
            } finally {
                connection.close()
            }
        }.getOrNull()
    }

    /** True when [databaseVersion] is newer than this build can open. */
    fun isNewerThanApp(
        databaseVersion: Int?,
        appVersion: Int = TULOKA_DATABASE_VERSION
    ): Boolean = databaseVersion != null && databaseVersion > appVersion
}
