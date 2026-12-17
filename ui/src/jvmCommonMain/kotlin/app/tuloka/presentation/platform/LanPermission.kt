package app.tuloka.presentation.platform

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Asks for whatever the platform needs before local-network sockets may be used. Desktop and older
 * Android versions grant immediately; Android 17+ shows the local-network runtime prompt.
 */
fun interface LanPermissionRequester {
    fun ensureGranted(onResult: (Boolean) -> Unit)
}

val LocalLanPermissionRequester = staticCompositionLocalOf<LanPermissionRequester> {
    LanPermissionRequester { onResult -> onResult(true) }
}