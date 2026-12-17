package app.tuloka.desktop.files

import app.tuloka.core.files.AppStoragePaths
import java.io.File

class DesktopStoragePaths : AppStoragePaths {

    private val root: File = run {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val home = System.getProperty("user.home").orEmpty()
        val base = when {
            os.contains("win") -> System.getenv("APPDATA")?.let(::File)
                ?: File(home, "AppData/Roaming")

            os.contains("mac") -> File(home, "Library/Application Support")
            else -> System.getenv("XDG_DATA_HOME")?.let(::File)
                ?: File(home, ".local/share")
        }
        System.getenv(DATA_DIR_ENV)?.takeIf { it.isNotBlank() }?.let(::File)
            ?: File(base, dataDirectoryName(System.getProperty("jpackage.app-path")))
    }.apply { mkdirs() }

    override val filesDir: File
        get() = File(root, "files").apply { mkdirs() }

    override val cacheDir: File
        get() = File(root, "cache").apply { mkdirs() }

    override val externalCacheDir: File? = null

    override val externalStorageRoot: File? =
        System.getProperty("user.home")?.takeIf { it.isNotBlank() }?.let(::File)

    companion object {
        /** Optional explicit root, mainly for probes and tests against a non-default data dir. */
        const val DATA_DIR_ENV = "TULOKA_DATA_DIR"

        const val PRODUCTION_DIR_NAME = "Tuloka"

        /**
         * A development build may carry a newer database schema than the installed release. It
         * must not migrate the installed app's live database, so it gets its own directory.
         */
        const val DEVELOPMENT_DIR_NAME = "Tuloka-dev"

        private const val GRADLE_BUILD_MARKER = "/build/compose/binaries/"

        /**
         * True when running from Gradle (no jpackage launcher) or from an unpacked build output
         * (gradle createDistributable / packageMsi run in place). Installed builds and release
         * packages (MSI, DMG, deb/rpm, AppImage) have their own launcher paths and return false.
         */
        internal fun isDevelopmentRun(appPath: String? = System.getProperty("jpackage.app-path")): Boolean {
            if (appPath.isNullOrBlank()) return true
            val normalized = appPath.replace('\\', '/').lowercase()
            return GRADLE_BUILD_MARKER in normalized
        }

        internal fun dataDirectoryName(appPath: String? = System.getProperty("jpackage.app-path")): String =
            if (isDevelopmentRun(appPath)) DEVELOPMENT_DIR_NAME else PRODUCTION_DIR_NAME
    }
}
