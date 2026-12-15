package app.tuloka.presentation.home

import app.tuloka.domain.model.DriveChannel
import app.tuloka.domain.model.UserPreferences

internal data class HomeSettings(
    val prefs: UserPreferences,
    val syncing: Boolean,
    val activeDrive: DriveChannel?,
    val charging: Boolean
)
