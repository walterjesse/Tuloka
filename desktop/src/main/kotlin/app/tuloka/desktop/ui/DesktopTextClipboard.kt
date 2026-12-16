package app.tuloka.desktop.ui

import app.tuloka.presentation.platform.TextClipboard
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

class DesktopTextClipboard : TextClipboard {

    override fun copy(text: String): Boolean = runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        true
    }.getOrDefault(false)
}
