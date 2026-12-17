package app.tuloka.desktop.di

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CoroutineScope
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.test.verify.verify

class DesktopModulesTest {

    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun everyConstructorDependencyResolves() {
        // LanTransferManager receives its CoroutineScope inside its factory, not from Koin.
        desktopModule.verify(extraTypes = listOf(SavedStateHandle::class, CoroutineScope::class))
    }
}
