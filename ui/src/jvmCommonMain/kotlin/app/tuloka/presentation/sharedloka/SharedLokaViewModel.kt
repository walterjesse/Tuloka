package app.tuloka.presentation.sharedloka

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tuloka.core.common.AppError
import app.tuloka.core.common.AppResult
import app.tuloka.data.repository.ActiveChannel
import app.tuloka.domain.model.DriveFolder
import app.tuloka.domain.model.FolderAccess
import app.tuloka.domain.model.FolderAccessLevel
import app.tuloka.domain.model.LokaAccess
import app.tuloka.domain.model.LokaMember
import app.tuloka.domain.model.LokaPermission
import app.tuloka.domain.model.LokaPolicy
import app.tuloka.domain.model.LokaRole
import app.tuloka.domain.repository.ChannelRepository
import app.tuloka.domain.repository.FileRepository
import app.tuloka.domain.repository.KeyBackupRepository
import app.tuloka.domain.repository.SharedLokaRepository
import app.tuloka.presentation.common.UiText
import app.tuloka.presentation.common.toUiText
import app.tuloka.presentation.settings.KeyHint
import app.tuloka.resources.Res
import app.tuloka.resources.message_key_backup_saved
import app.tuloka.resources.message_key_restored
import app.tuloka.resources.message_wrong_passphrase
import app.tuloka.resources.shared_loka_synced
import app.tuloka.resources.shared_loka_sync_failed
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The five flows the screen reads, before the Loka's name is folded in. */
private data class Members(
    val members: List<LokaMember>,
    val policy: LokaPolicy,
    val folderAccess: List<FolderAccess>,
    val access: LokaAccess,
    val folders: List<DriveFolder>
)

/** One row of the folder picker, so the screen never walks the folder tree itself. */
data class LokaFolder(val id: String, val name: String)

data class SharedLokaUiState(
    val loading: Boolean = true,
    val title: String = "",
    val members: List<LokaMember> = emptyList(),
    val policy: LokaPolicy = LokaPolicy(),
    val folderAccess: List<FolderAccess> = emptyList(),
    val folders: List<LokaFolder> = emptyList(),
    val access: LokaAccess = LokaAccess.NONE,
    val encryptionReady: Boolean? = null,
    val syncing: Boolean = false,
    val inviteLink: String? = null
) {

    val canManageRoles: Boolean get() = access.allows(LokaPermission.MANAGE_ROLES)

    val canInvite: Boolean get() = access.allows(LokaPermission.INVITE)

}

@OptIn(ExperimentalCoroutinesApi::class)
class SharedLokaViewModel(
    private val sharedLoka: SharedLokaRepository,
    private val channelRepository: ChannelRepository,
    private val keyBackupRepository: KeyBackupRepository,
    private val fileRepository: FileRepository,
    private val activeChannel: ActiveChannel
) : ViewModel() {

    private val _messages = MutableSharedFlow<UiText>()
    val messages: SharedFlow<UiText> = _messages.asSharedFlow()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing

    private val _inviteLink = MutableStateFlow<String?>(null)
    val inviteLink: StateFlow<String?> = _inviteLink

    private val _encryptionReady = MutableStateFlow<Boolean?>(null)

    private val _keyBackupWorking = MutableStateFlow(false)
    val keyBackupWorking: StateFlow<Boolean> = _keyBackupWorking

    private val _keyHint = MutableStateFlow<KeyHint>(KeyHint.Unknown)
    val keyHint: StateFlow<KeyHint> = _keyHint
    private var keyHintJob: Job? = null

    init {
        // The mirror only fills on a sync, so a fresh install (or a Loka never opened here)
        // would list nobody and fall back to default roles until someone pressed Sync.
        viewModelScope.launch {
            val chatId = activeChannel.observe().filterNotNull().first()
            refreshEncryption(chatId)
            sharedLoka.refreshAccess(chatId)
            if (sharedLoka.observeMembers(chatId).first().isEmpty()) {
                sync()
                return@launch
            }
        }
        // If a push notification is missed, a screen left open still picks up another device's
        // access changes without the user pressing Sync.
        viewModelScope.launch {
            while (true) {
                delay(LIVE_REFRESH_MS)
                val chatId = activeChannel.id() ?: continue
                sharedLoka.refreshAccess(chatId)
                refreshEncryption(chatId)
            }
        }
    }

    val uiState: StateFlow<SharedLokaUiState> = activeChannel.observe()
        .flatMapLatest { chatId ->
            if (chatId == null) {
                flowOf(SharedLokaUiState(loading = false))
            } else {
                val rights = combine(
                    sharedLoka.observeMembers(chatId),
                    sharedLoka.observePolicy(chatId),
                    sharedLoka.observeFolderOverrides(chatId),
                    sharedLoka.observeAccess(chatId),
                    fileRepository.observeFolders(null, false, false)
                ) { members, policy, folderAccess, access, folders ->
                    Members(members, policy, folderAccess, access, folders)
                }
                combine(
                    rights,
                    channelRepository.observeChannels(),
                    _encryptionReady
                ) { state, channels, encryptionReady ->
                    SharedLokaUiState(
                        loading = false,
                        title = channels.firstOrNull { it.chatId == chatId }?.title.orEmpty(),
                        members = state.members,
                        policy = state.policy,
                        folderAccess = state.folderAccess,
                        folders = state.folders.map { LokaFolder(it.id, it.name) },
                        access = state.access,
                        encryptionReady = encryptionReady
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SharedLokaUiState())

    private suspend fun refreshEncryption(chatId: Long) {
        _encryptionReady.value = sharedLoka.isEncryptionReady(chatId)
    }

    fun sync() {
        viewModelScope.launch {
            val chatId = activeChannel.id() ?: return@launch
            _syncing.value = true
            val result = sharedLoka.syncMembers(chatId)
            _syncing.value = false
            _messages.tryEmit(
                when (result) {
                    is AppResult.Success ->
                        UiText.Resource(Res.string.shared_loka_synced, result.value)
                    else -> UiText.Resource(Res.string.shared_loka_sync_failed)
                }
            )
            if (_inviteLink.value != null) _inviteLink.value = null
            refreshEncryption(chatId)
        }
    }

    fun setRole(userId: Long, role: LokaRole) {
        viewModelScope.launch {
            val chatId = activeChannel.id() ?: return@launch
            report(sharedLoka.setRole(chatId, userId, role))
            refreshEncryption(chatId)
        }
    }

    fun setPermission(role: LokaRole, permission: LokaPermission, allowed: Boolean) {
        viewModelScope.launch {
            val chatId = activeChannel.id() ?: return@launch
            report(sharedLoka.setPermission(chatId, role, permission, allowed))
            refreshEncryption(chatId)
        }
    }

    fun setFolderAccess(folderId: String, userId: Long, level: FolderAccessLevel?) {
        viewModelScope.launch {
            val chatId = activeChannel.id() ?: return@launch
            report(sharedLoka.setFolderAccess(chatId, folderId, userId, level))
            refreshEncryption(chatId)
        }
    }

    fun createInviteLink() {
        viewModelScope.launch {
            val chatId = activeChannel.id() ?: return@launch
            when (val result = sharedLoka.createInviteLink(chatId, "Tuloka", 30)) {
                is AppResult.Success -> _inviteLink.value = result.value
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun loadKeyHint() {
        keyHintJob?.cancel()
        keyHintJob = viewModelScope.launch {
            val chatId = activeChannel.id() ?: return@launch
            _keyHint.value = KeyHint.Loading
            _keyHint.value = when (val result = keyBackupRepository.backupHint(chatId)) {
                is AppResult.Success -> KeyHint.Loaded(result.value)
                is AppResult.Failure ->
                    if (result.error == AppError.NotFound) KeyHint.Missing else KeyHint.Failed
            }
        }
    }

    /** Saves the key backup and turns encryption on, so sharing can start right away. */
    fun backUpEncryptionKey(passphrase: String, hint: String) {
        _keyBackupWorking.value = true
        viewModelScope.launch {
            val chatId = activeChannel.id()
            if (chatId == null) {
                _keyBackupWorking.value = false
                return@launch
            }
            val result = try {
                keyBackupRepository.createBackup(
                    chatId,
                    passphrase.toCharArray(),
                    hint.takeIf { it.isNotBlank() }
                )
            } finally {
                _keyBackupWorking.value = false
            }
            when (result) {
                is AppResult.Success -> finishSettingUp(Res.string.message_key_backup_saved, chatId)
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
            _keyHint.value = KeyHint.Unknown
        }
    }

    fun restoreEncryptionKey(passphrase: String) {
        _keyBackupWorking.value = true
        viewModelScope.launch {
            val chatId = activeChannel.id()
            if (chatId == null) {
                _keyBackupWorking.value = false
                return@launch
            }
            val result = try {
                keyBackupRepository.restore(chatId, passphrase.toCharArray())
            } finally {
                _keyBackupWorking.value = false
            }
            when (result) {
                is AppResult.Success -> {
                    if (result.value) {
                        finishSettingUp(Res.string.message_key_restored, chatId)
                    } else {
                        _messages.tryEmit(UiText.Resource(Res.string.message_wrong_passphrase))
                    }
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
            _keyHint.value = KeyHint.Unknown
        }
    }

    private suspend fun finishSettingUp(message: org.jetbrains.compose.resources.StringResource, chatId: Long) {
        val enabled = channelRepository.setEncryptUploads(chatId, true)
        if (enabled is AppResult.Failure) {
            _messages.tryEmit(enabled.error.toUiText())
        } else {
            _messages.tryEmit(UiText.Resource(message))
        }
        refreshEncryption(chatId)
        sharedLoka.refreshAccess(chatId)
    }

    fun useInviteLink(link: String?) {
        _inviteLink.value = link
    }

    /** Refused changes explain themselves instead of snapping the switch back silently. */
    private fun report(result: AppResult<Unit>) {
        if (result is AppResult.Failure) {
            _messages.tryEmit(result.error.toUiText())
        }
    }

    private companion object {
        const val LIVE_REFRESH_MS = 12_000L
    }
}
