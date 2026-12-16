package app.tuloka.presentation.platform

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Adds a "Send with Tuloka" entry to the operating system's file context menu. Only Windows
 * implements it today; elsewhere [isSupported] is false and the setting hides itself.
 */
interface ExplorerMenu {

    val isSupported: Boolean

    fun setEnabled(enabled: Boolean)
}

private object UnsupportedExplorerMenu : ExplorerMenu {
    override val isSupported: Boolean = false

    override fun setEnabled(enabled: Boolean) = Unit
}

val LocalExplorerMenu = staticCompositionLocalOf<ExplorerMenu> { UnsupportedExplorerMenu }
