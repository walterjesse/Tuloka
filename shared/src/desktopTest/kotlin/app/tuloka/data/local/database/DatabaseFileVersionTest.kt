package app.tuloka.data.local.database

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DatabaseFileVersionTest {

    private lateinit var dir: File

    @Before
    fun setUp() {
        dir = Files.createTempDirectory("tuloka-dbversion").toFile()
    }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun execute(file: File, sql: String) {
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            val statement = connection.prepare(sql)
            try {
                statement.step()
            } finally {
                statement.close()
            }
        } finally {
            connection.close()
        }
    }

    @Test
    fun `missing database reads as null`() {
        assertNull(DatabaseFileVersion.read(File(dir, "tuloka.db")))
    }

    @Test
    fun `reads pragma user version written by another connection`() {
        val file = File(dir, "tuloka.db")
        execute(file, "CREATE TABLE t (id INTEGER)")
        execute(file, "PRAGMA user_version = 77")
        assertEquals(77, DatabaseFileVersion.read(file))
    }

    @Test
    fun `a fresh sqlite file reads as version zero`() {
        val file = File(dir, "tuloka.db")
        execute(file, "CREATE TABLE t (id INTEGER)")
        assertEquals(0, DatabaseFileVersion.read(file))
    }

    @Test
    fun `version still in the write ahead log is visible`() {
        val file = File(dir, "tuloka.db")
        val writer = BundledSQLiteDriver().open(file.absolutePath)
        try {
            val mode = writer.prepare("PRAGMA journal_mode = WAL")
            try { mode.step() } finally { mode.close() }
            val create = writer.prepare("CREATE TABLE t (id INTEGER)")
            try { create.step() } finally { create.close() }
            val version = writer.prepare("PRAGMA user_version = 88")
            try { version.step() } finally { version.close() }
            // Read while the writer still holds the database open, so the change lives in the WAL.
            assertEquals(88, DatabaseFileVersion.read(file))
        } finally {
            writer.close()
        }
    }

    @Test
    fun `only versions newer than this build are rejected`() {
        assertTrue(DatabaseFileVersion.isNewerThanApp(TULOKA_DATABASE_VERSION + 1))
        assertFalse(DatabaseFileVersion.isNewerThanApp(TULOKA_DATABASE_VERSION))
        assertFalse(DatabaseFileVersion.isNewerThanApp(TULOKA_DATABASE_VERSION - 1))
        assertFalse(DatabaseFileVersion.isNewerThanApp(null))
    }
}
