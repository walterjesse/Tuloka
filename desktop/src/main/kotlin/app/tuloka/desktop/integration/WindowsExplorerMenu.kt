package app.tuloka.desktop.integration

import app.tuloka.presentation.platform.ExplorerMenu
import java.io.File

/**
 * Writes the per-user Explorer context menu entries that open Tuloka's nearby transfer with a file. Nothing here
 * needs elevation: everything lives under HKCU.
 */
class WindowsExplorerMenu : ExplorerMenu {

    override val isSupported: Boolean
        get() = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)

    override fun setEnabled(enabled: Boolean) {
        if (!isSupported) return
        if (enabled) install() else uninstall()
    }

    private fun install() {
        val exe = executablePath() ?: return
        for (cls in KEY_CLASSES) {
            val key = "HKCU\\Software\\Classes\\$cls\\shell\\TulokaSend"
            reg("add", key, "/ve", "/d", MENU_LABEL, "/f")
            reg("add", key, "/v", "Icon", "/d", exe, "/f")
            reg("add", "$key\\command", "/ve", "/d", "\"$exe\" --send \"%1\"", "/f")
        }
    }

    private fun uninstall() {
        for (cls in KEY_CLASSES) {
            reg("delete", "HKCU\\Software\\Classes\\$cls\\shell\\TulokaSend", "/f")
        }
    }

    private fun reg(vararg args: String) {
        runCatching {
            ProcessBuilder(listOf(REG_EXE) + args)
                .redirectErrorStream(true)
                .start()
                .waitFor()
        }
    }

    private fun executablePath(): String? {
        System.getProperty("jpackage.app-path")?.takeIf { it.isNotBlank() }?.let { return it }
        return ProcessHandle.current().info().command().orElse(null)
            ?.takeIf { File(it).name.endsWith(".exe", ignoreCase = true) }
    }

    private companion object {
        const val MENU_LABEL = "Send with Tuloka"
        const val REG_EXE = "reg"
        val KEY_CLASSES = listOf("*", "Directory")
    }
}
