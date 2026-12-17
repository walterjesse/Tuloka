package app.tuloka.presentation.lan

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LanLaunch(val tab: LanTab, val paths: List<String> = emptyList())

/**
 * Lets the desktop tray, drag-and-drop, Explorer menu and the Home card ask for the nearby
 * transfer dialog to open, optionally with files already chosen.
 */
class LanLaunchRequests {
    private val _request = MutableStateFlow<LanLaunch?>(null)
    val request: StateFlow<LanLaunch?> = _request.asStateFlow()

    fun open(tab: LanTab, paths: List<String> = emptyList()) {
        _request.value = LanLaunch(tab, paths)
    }

    fun consume() {
        _request.value = null
    }
}
