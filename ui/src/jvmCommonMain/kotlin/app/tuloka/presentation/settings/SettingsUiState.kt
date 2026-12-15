package app.tuloka.presentation.settings

import app.tuloka.core.telegram.TelegramConnectionState
import app.tuloka.core.telegram.TelegramUser
import app.tuloka.domain.model.UserPreferences
import app.tuloka.domain.repository.CacheStats

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val user: TelegramUser? = null,
    val connection: TelegramConnectionState = TelegramConnectionState.CONNECTING,
    val cacheStats: CacheStats = CacheStats(0, 0, 0, 0, 0),
    val syncing: Boolean = false,
    val loading: Boolean = true
)
