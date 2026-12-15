package app.tuloka.data.repository

import app.tuloka.core.files.AppStoragePaths
import app.tuloka.testing.unused
import java.io.File

internal class FakeStoragePaths : AppStoragePaths by unused() {
    private val root = File.createTempFile("tuloka-paths", "").also {
        it.delete()
        it.mkdirs()
    }
    override val cacheDir: File = File(root, "cache").also { it.mkdirs() }
    override val filesDir: File = File(root, "files").also { it.mkdirs() }
}
