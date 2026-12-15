package app.tuloka.presentation.home

import app.tuloka.domain.model.UserPreferences

data class HomeSections(
    val showRecent: Boolean,
    val showArchived: Boolean,
    val showHidden: Boolean
) {
    companion object {
        fun of(preferences: UserPreferences) = HomeSections(
            showRecent = preferences.showRecentFiles,
            showArchived = preferences.showArchivedFiles,
            showHidden = preferences.showHiddenFiles
        )
    }
}
