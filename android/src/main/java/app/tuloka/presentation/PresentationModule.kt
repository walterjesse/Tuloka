package app.tuloka.presentation

import app.tuloka.presentation.di.sharedUiModule
import app.tuloka.presentation.platform.AndroidPlatformCapabilities
import app.tuloka.presentation.platform.AndroidPowerSaveMonitor
import app.tuloka.presentation.platform.AndroidStandardFolderPaths
import app.tuloka.presentation.platform.PlatformCapabilities
import app.tuloka.presentation.platform.PowerSaveMonitor
import app.tuloka.presentation.platform.StandardFolderPaths
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

val presentationModule = module {
    singleOf(::AndroidStandardFolderPaths) bind StandardFolderPaths::class
    singleOf(::AndroidPlatformCapabilities) bind PlatformCapabilities::class
    singleOf(::AndroidPowerSaveMonitor) bind PowerSaveMonitor::class
    includes(sharedUiModule)
}
