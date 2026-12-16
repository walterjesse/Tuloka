package app.tuloka.presentation.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

class AndroidTextClipboard(private val context: Context) : TextClipboard {

    override fun copy(text: String): Boolean = runCatching {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("Tuloka", text))
        true
    }.getOrDefault(false)
}
