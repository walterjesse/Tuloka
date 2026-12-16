package app.tuloka.presentation.platform

import androidx.compose.runtime.staticCompositionLocalOf

/** Plain-text clipboard, used for things like an invite link. */
interface TextClipboard {

    fun copy(text: String): Boolean
}

val LocalTextClipboard = staticCompositionLocalOf<TextClipboard> {
    error("TextClipboard is not provided")
}
