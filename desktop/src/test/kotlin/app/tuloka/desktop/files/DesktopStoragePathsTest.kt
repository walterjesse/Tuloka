package app.tuloka.desktop.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopStoragePathsTest {

    @Test
    fun `gradle run without a jpackage launcher is a development run`() {
        assertTrue(DesktopStoragePaths.isDevelopmentRun(null))
        assertTrue(DesktopStoragePaths.isDevelopmentRun(""))
        assertEquals(DesktopStoragePaths.DEVELOPMENT_DIR_NAME, DesktopStoragePaths.dataDirectoryName(null))
    }

    @Test
    fun `unpacked build output is a development run`() {
        val path = "C:\\Users\\dev\\Documents\\Tuloka\\desktop\\build\\compose\\binaries\\main\\app\\Tuloka\\Tuloka.exe"
        assertTrue(DesktopStoragePaths.isDevelopmentRun(path))
        assertEquals(DesktopStoragePaths.DEVELOPMENT_DIR_NAME, DesktopStoragePaths.dataDirectoryName(path))
    }

    @Test
    fun `installed builds use the production directory`() {
        val installed = listOf(
            "C:\\Users\\dev\\AppData\\Local\\Tuloka\\Tuloka.exe",
            "/Applications/Tuloka.app/Contents/MacOS/Tuloka",
            "/opt/tuloka/bin/Tuloka"
        )
        for (path in installed) {
            assertFalse(path, DesktopStoragePaths.isDevelopmentRun(path))
            assertEquals(DesktopStoragePaths.PRODUCTION_DIR_NAME, DesktopStoragePaths.dataDirectoryName(path))
        }
    }
}
