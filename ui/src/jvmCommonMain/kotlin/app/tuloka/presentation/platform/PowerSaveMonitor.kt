package app.tuloka.presentation.platform

import kotlinx.coroutines.flow.Flow

interface PowerSaveMonitor {

    val powerSaving: Flow<Boolean>
}
