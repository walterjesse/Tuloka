package app.tuloka.presentation.onboarding

import app.tuloka.core.common.AppError
import app.tuloka.core.common.AppResult
import app.tuloka.core.telegram.BundledTelegramKeys
import app.tuloka.core.telegram.TelegramAuthState
import app.tuloka.core.telegram.TelegramCredentials
import app.tuloka.domain.model.DriveChannel
import app.tuloka.domain.repository.ChannelRepository
import app.tuloka.domain.repository.TelegramAuthRepository
import app.tuloka.presentation.platform.PlatformCapabilities
import app.tuloka.testing.unused
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a failed drive refresh is shown instead of creating a duplicate drive`() = runTest(dispatcher) {
        val auth = FakeAuth()
        val channels = FakeChannels(
            refreshResult = AppResult.Failure(
                AppError.TelegramError(408, "Telegram did not respond")
            )
        )
        val viewModel = OnboardingViewModel(
            telegramAuthRepository = auth,
            settingsRepository = unused(),
            syncRepository = unused(),
            maintenanceScheduler = unused(),
            channelRepository = channels,
            backupRepository = unused(),
            standardFolderPaths = unused(),
            platformCapabilities = FakeCapabilities
        )

        auth.state.value = TelegramAuthState.Ready
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(OnboardingStep.CHANNEL_SELECT, state.step)
        assertNotNull(state.error)
        assertEquals(0, channels.createCalls)
    }

    @Test
    fun `bundled credentials sign in without the API credentials step`() = runTest(dispatcher) {
        assumeTrue(BundledTelegramKeys.all.isNotEmpty())
        val auth = RecordingAuth()
        val viewModel = OnboardingViewModel(
            telegramAuthRepository = auth,
            settingsRepository = unused(),
            syncRepository = unused(),
            maintenanceScheduler = unused(),
            channelRepository = unused(),
            backupRepository = unused(),
            standardFolderPaths = unused(),
            platformCapabilities = FakeCapabilities
        )

        viewModel.start()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(BundledTelegramKeys.primary), auth.configured)
        assertEquals(OnboardingStep.PHONE, state.step)
        assertTrue(!state.manualCredentials)
    }

    private class RecordingAuth : TelegramAuthRepository by unused() {
        val state = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Initializing)
        override val authState: StateFlow<TelegramAuthState> = state
        val configured = mutableListOf<TelegramCredentials>()

        override suspend fun configure(credentials: TelegramCredentials): AppResult<Unit> {
            configured += credentials
            state.value = TelegramAuthState.WaitingForPhoneNumber
            return AppResult.Success(Unit)
        }
    }

    private class FakeAuth : TelegramAuthRepository by unused() {
        val state = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Initializing)
        override val authState: StateFlow<TelegramAuthState> = state
    }

    private class FakeChannels(
        private val refreshResult: AppResult<List<DriveChannel>>
    ) : ChannelRepository by unused() {
        var createCalls = 0

        override suspend fun refresh(): AppResult<List<DriveChannel>> = refreshResult

        override suspend fun create(label: String): AppResult<DriveChannel> {
            createCalls++
            return AppResult.Failure(AppError.LastDriveRemaining)
        }
    }

    private object FakeCapabilities : PlatformCapabilities {
        override val supportsAutoBackup = false
        override val supportsBackupConditions = false
        override val supportsNotificationSettings = false
        override val detectsMeteredNetworks = false
        override val supportsBackgroundPlayback = false
        override val supportsStartWithComputer = false
        override val requiresPermissions = false
        override val supportsPullToRefresh = false
        override val supportsAppLock = false
        override val usesRemoteControl = false
        override val supportsScreenCaptureBlocking = false
        override val supportsDynamicColor = false
        override val usesPointerSelection = false

        override val supportsSyncedFolder = false
        override val supportsSharedLoka = false
    }
}
