package app.tuloka.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tuloka.core.common.AppError
import app.tuloka.core.common.AppResult
import app.tuloka.core.telegram.BundledTelegramKeys
import app.tuloka.core.telegram.CodeDeliveryChannel
import app.tuloka.core.telegram.TelegramAuthState
import app.tuloka.core.telegram.TelegramCredentials
import app.tuloka.core.transfer.MaintenanceScheduler
import app.tuloka.domain.model.BackupTrigger
import app.tuloka.domain.model.Country
import app.tuloka.domain.repository.BackupRepository
import app.tuloka.domain.repository.ChannelRepository
import app.tuloka.domain.repository.SettingsRepository
import app.tuloka.domain.repository.SyncRepository
import app.tuloka.domain.repository.TelegramAuthRepository
import app.tuloka.presentation.common.UiText
import app.tuloka.presentation.common.toUiText
import app.tuloka.presentation.platform.PlatformCapabilities
import app.tuloka.presentation.platform.StandardFolderPaths
import app.tuloka.resources.Res
import app.tuloka.resources.onboarding_api_hash_short
import app.tuloka.resources.onboarding_api_id_number
import app.tuloka.resources.onboarding_enter_phone
import app.tuloka.resources.onboarding_no_account
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

class OnboardingViewModel(
    private val telegramAuthRepository: TelegramAuthRepository,
    private val settingsRepository: SettingsRepository,
    private val syncRepository: SyncRepository,
    private val maintenanceScheduler: MaintenanceScheduler,
    private val channelRepository: ChannelRepository,
    private val backupRepository: BackupRepository,
    private val standardFolderPaths: StandardFolderPaths,
    private val platformCapabilities: PlatformCapabilities
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            manualCredentials = BundledTelegramKeys.all.isEmpty(),
            backupConditionsAvailable = platformCapabilities.supportsBackupConditions
        )
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        telegramAuthRepository.authState
            .onEach(::onAuthStateChanged)
            .launchIn(viewModelScope)
    }

    private fun onAuthStateChanged(state: TelegramAuthState) {
        _uiState.update { current ->
            when (state) {
                // Falling back from a QR wait means the token died, so the cached link is dropped.
                is TelegramAuthState.WaitingForPhoneNumber -> when {
                    current.working && (current.step == OnboardingStep.API_CREDENTIALS ||
                        current.step == OnboardingStep.WELCOME) ->
                        current.copy(
                            step = OnboardingStep.PHONE,
                            working = false,
                            error = null,
                            manualCredentials = false
                        )

                    current.qrLink != null -> current.copy(working = false, qrLink = null)
                    else -> current
                }

                is TelegramAuthState.WaitingForCode -> current.copy(
                    step = OnboardingStep.CODE,
                    working = false,
                    error = null,
                    codePhoneNumber = state.phoneNumber,
                    codeChannel = state.channel,
                    codeLength = state.codeLength
                )
                is TelegramAuthState.WaitingForQrScan -> current.copy(
                    working = false,
                    qrLink = state.link
                )

                is TelegramAuthState.WaitingForEmailAddress -> current.copy(
                    step = OnboardingStep.EMAIL_ADDRESS,
                    working = false,
                    error = null
                )

                is TelegramAuthState.WaitingForEmailCode -> current.copy(
                    step = OnboardingStep.EMAIL_CODE,
                    working = false,
                    error = null,
                    codePhoneNumber = state.emailPattern,
                    codeChannel = CodeDeliveryChannel.EMAIL,
                    codeLength = state.codeLength
                )

                is TelegramAuthState.WaitingForPassword -> current.copy(
                    step = OnboardingStep.PASSWORD,
                    working = false,
                    error = null,
                    passwordHint = state.passwordHint
                )

                is TelegramAuthState.RegistrationRequired -> current.copy(
                    working = false,
                    registrationRequired = true,
                    error = UiText.Resource(Res.string.onboarding_no_account)
                )

                is TelegramAuthState.Failed -> current.copy(
                    working = false,
                    error = UiText.Plain(state.message)
                )

                is TelegramAuthState.Ready ->
                    // A signed-in user reopening the app resumes past sign-in.
                    if (current.step in listOf(
                            OnboardingStep.WELCOME,
                            OnboardingStep.PHONE,
                            OnboardingStep.CODE,
                            OnboardingStep.PASSWORD,
                            OnboardingStep.API_CREDENTIALS
                        )
                    ) {
                        if (!platformCapabilities.requiresPermissions) {
                            viewModelScope.launch { loadOrCreateDrive() }
                            current.copy(working = true, error = null)
                        } else {
                            current.copy(
                                step = OnboardingStep.PERMISSIONS,
                                working = false,
                                error = null
                            )
                        }
                    } else current

                else -> current
            }
        }
    }

    /**
     * Bundled app credentials skip the my.telegram.org detour entirely: tapping Get started
     * signs the client in and lands on the phone step. The keys are tried in fallback order,
     * and if none are bundled (or all are rejected) the manual step still exists.
     */
    fun start() {
        if (_uiState.value.working) return
        val keys = BundledTelegramKeys.all
        if (keys.isEmpty()) {
            _uiState.update {
                it.copy(
                    step = OnboardingStep.API_CREDENTIALS,
                    manualCredentials = true,
                    error = null
                )
            }
            return
        }
        _uiState.update { it.copy(working = true, error = null) }
        viewModelScope.launch {
            var failure: AppError? = null
            for (key in keys) {
                when (val result = telegramAuthRepository.configure(key)) {
                    is AppResult.Success -> {
                        onAuthStateChanged(telegramAuthRepository.authState.value)
                        return@launch
                    }

                    is AppResult.Failure -> {
                        failure = result.error
                        if (result.error != AppError.InvalidApiCredentials) break
                    }
                }
            }
            val error = failure
            _uiState.update { current ->
                if (error == AppError.InvalidApiCredentials) {
                    current.copy(
                        step = OnboardingStep.API_CREDENTIALS,
                        manualCredentials = true,
                        working = false,
                        error = error.toUiText()
                    )
                } else {
                    current.copy(working = false, error = error?.toUiText())
                }
            }
        }
    }

    /** Escape hatch on the welcome screen for people who want their own my.telegram.org keys. */
    fun useOwnKeys() {
        if (_uiState.value.working) return
        _uiState.update {
            it.copy(
                step = OnboardingStep.API_CREDENTIALS,
                manualCredentials = true,
                error = null
            )
        }
    }

    fun submitCredentials(apiIdText: String, apiHash: String) {
        val apiId = apiIdText.trim().toIntOrNull()
        if (apiId == null || apiId <= 0) {
            _uiState.update { it.copy(error = UiText.Resource(Res.string.onboarding_api_id_number)) }
            return
        }
        if (apiHash.trim().length < 16) {
            _uiState.update { it.copy(error = UiText.Resource(Res.string.onboarding_api_hash_short)) }
            return
        }
        runAction {
            val result =
                telegramAuthRepository.configure(TelegramCredentials(apiId, apiHash.trim()))
            if (result is AppResult.Success) {
                onAuthStateChanged(telegramAuthRepository.authState.value)
            }
            result
        }
    }

    /**
     * A failure is not surfaced: the field still takes a full number, and whatever broke this
     * breaks login too.
     */
    fun loadCountries() {
        if (_uiState.value.countries.isNotEmpty()) return
        _uiState.update { it.copy(countryLoadState = CountryLoadState.LOADING) }
        viewModelScope.launch {
            val fetched = withTimeoutOrNull(COUNTRY_LOAD_TIMEOUT_MS.milliseconds) {
                telegramAuthRepository.countries()
            }
            if (fetched == null) {
                _uiState.update { it.copy(countryLoadState = CountryLoadState.FAILED) }
                return@launch
            }
            when (fetched) {
                is AppResult.Success -> _uiState.update { current ->
                    current.copy(
                        countries = fetched.value.countries,
                        selectedCountry = current.selectedCountry ?: fetched.value.detected,
                        countryLoadState = if (fetched.value.countries.isEmpty()) {
                            CountryLoadState.FAILED
                        } else {
                            CountryLoadState.READY
                        }
                    )
                }

                is AppResult.Failure -> _uiState.update {
                    it.copy(countryLoadState = CountryLoadState.FAILED)
                }
            }
        }
    }

    fun selectCountry(country: Country) {
        _uiState.update { it.copy(selectedCountry = country) }
    }

    fun submitPhone(phone: String) {
        if (phone.isBlank()) {
            _uiState.update { it.copy(error = UiText.Resource(Res.string.onboarding_enter_phone)) }
            return
        }
        _uiState.update { it.copy(qrLink = null, qrMode = false) }
        runAction { telegramAuthRepository.submitPhoneNumber(phone.trim()) }
    }

    /**
     * TDLib stays in the QR state and repeating the request there is an error, so a link in hand
     * just reopens the page.
     */
    fun startQrLogin() {
        _uiState.update { it.copy(qrMode = true, error = null) }
        if (_uiState.value.qrLink != null) return
        runAction { telegramAuthRepository.requestQrCodeAuthentication() }
    }

    /**
     * TDLib rejects a phone number while waiting for another device, so the session restarts to
     * reach the phone step.
     */
    fun cancelQrLogin() {
        _uiState.update { it.copy(qrMode = false, qrLink = null, error = null) }
        viewModelScope.launch { telegramAuthRepository.restartAuthentication() }
    }

    fun submitEmailAddress(email: String) {
        if (email.isBlank()) return
        runAction { telegramAuthRepository.submitEmailAddress(email.trim()) }
    }

    fun submitEmailCode(code: String) {
        if (code.isBlank()) return
        runAction { telegramAuthRepository.submitEmailCode(code.trim()) }
    }

    fun submitCode(code: String) {
        if (code.isBlank()) return
        runAction { telegramAuthRepository.submitCode(code.trim()) }
    }

    fun submitPassword(password: String) {
        if (password.isEmpty()) return
        runAction { telegramAuthRepository.submitPassword(password) }
    }

    fun resendCode() {
        runAction { telegramAuthRepository.resendCode() }
    }

    /**
     * The drive is always shown first, so the user sees where files will live; an account with none
     * gets one.
     */
    fun onPermissionsResolved() {
        _uiState.update { it.copy(working = true, error = null) }
        viewModelScope.launch { loadOrCreateDrive() }
    }

    fun retryDriveSetup() {
        if (_uiState.value.working) return
        _uiState.update { it.copy(working = true, error = null) }
        viewModelScope.launch { loadOrCreateDrive() }
    }

    private suspend fun loadOrCreateDrive() {
        val refreshed = channelRepository.refresh()
        refreshed.errorOrNull()?.let { error ->
            showDriveFailure(error)
            return
        }

        var channels = refreshed.getOrNull().orEmpty()
        var created = false
        var failure: UiText? = null
        if (channels.isEmpty()) {
            when (val result = channelRepository.create(DEFAULT_DRIVE_LABEL)) {
                is AppResult.Success -> created = true
                is AppResult.Failure -> failure = result.error.toUiText()
            }
            val afterCreate = channelRepository.refresh()
            afterCreate.errorOrNull()?.let { error ->
                showDriveFailure(error)
                return
            }
            channels = afterCreate.getOrNull().orEmpty()
        }
        _uiState.update {
            it.copy(
                step = OnboardingStep.CHANNEL_SELECT,
                channels = channels,
                channelCreated = created,
                selectedChatId = channels.firstOrNull { channel -> channel.isActive }?.chatId
                    ?: channels.firstOrNull()?.chatId,
                error = failure.takeIf { channels.isEmpty() },
                working = false
            )
        }
    }

    /**
     * A failed lookup must not fall through to drive creation: that is how a
     * slow or offline sign-in used to leave a duplicate Tuloka channel
     * behind. Show the error and let the drive step retry instead.
     */
    private fun showDriveFailure(error: AppError) {
        _uiState.update {
            it.copy(
                step = OnboardingStep.CHANNEL_SELECT,
                channels = emptyList(),
                selectedChatId = null,
                channelCreated = false,
                error = error.toUiText(),
                working = false
            )
        }
    }

    fun selectChannel(chatId: Long) = _uiState.update { it.copy(selectedChatId = chatId) }

    fun confirmChannel() {
        val chatId = _uiState.value.selectedChatId ?: run {
            advancePastChannel()
            return
        }
        _uiState.update { it.copy(working = true) }
        viewModelScope.launch {
            channelRepository.switchTo(chatId, index = false)
            _uiState.update { it.copy(working = false) }
            advancePastChannel()
        }
    }

    private fun advancePastChannel() {
        if (platformCapabilities.supportsAutoBackup) {
            _uiState.update {
                it.copy(
                    step = OnboardingStep.BACKUP_SETUP,
                    cameraFolderAvailable = standardFolderPaths.camera != null
                )
            }
        } else {
            _uiState.update { it.copy(autoBackupEnabled = false) }
            finishSetup()
        }
    }

    fun setBackupDcim(enabled: Boolean) = _uiState.update { it.copy(backupDcim = enabled) }

    fun setBackupPictures(enabled: Boolean) = _uiState.update { it.copy(backupPictures = enabled) }

    fun setBackupMovies(enabled: Boolean) = _uiState.update { it.copy(backupMovies = enabled) }

    fun setAutoBackup(enabled: Boolean) = _uiState.update { it.copy(autoBackupEnabled = enabled) }

    fun setWifiOnly(enabled: Boolean) = _uiState.update { it.copy(wifiOnly = enabled) }

    fun finishSetup() {
        val state = _uiState.value
        _uiState.update { it.copy(finishing = true) }
        viewModelScope.launch {
            val folders = buildSet {
                if (state.backupDcim) standardFolderPaths.camera?.let(::add)
                if (state.backupPictures) standardFolderPaths.pictures?.let(::add)
                if (state.backupMovies) standardFolderPaths.movies?.let(::add)
            }
            settingsRepository.update {
                it.copy(
                    onboardingComplete = true,
                    autoBackupEnabled = state.autoBackupEnabled,
                    backupWifiOnly = state.wifiOnly
                )
            }
            maintenanceScheduler.scheduleAll(
                backupEnabled = state.autoBackupEnabled,
                backupIntervalHours = 24,
                wifiOnly = state.wifiOnly,
                chargingOnly = false,
                instantBackup = state.autoBackupEnabled
            )
            syncRepository.fullResync()
            channelRepository.refresh()
            settingsRepository.preferences.first().storageChatId?.let { chatId ->
                channelRepository.setBackupFolders(chatId, folders)
                // The first backup starts right here, so a new user sees files leave the
                // phone before they can drift away. Failures are left to the workers.
                if (state.autoBackupEnabled && folders.isNotEmpty()) {
                    backupRepository.startBackup(BackupTrigger.MANUAL)
                }
            }
            _uiState.update { it.copy(step = OnboardingStep.DONE, finishing = false) }
        }
    }

    private fun runAction(block: suspend () -> AppResult<*>) {
        _uiState.update { it.copy(working = true, error = null) }
        viewModelScope.launch {
            when (val result = block()) {
                is AppResult.Success -> Unit
                is AppResult.Failure -> _uiState.update {
                    it.copy(working = false, error = result.error.toUiText())
                }
            }
        }
    }

    private companion object {
        const val COUNTRY_LOAD_TIMEOUT_MS = 8_000L
        const val DEFAULT_DRIVE_LABEL = ""
    }
}
