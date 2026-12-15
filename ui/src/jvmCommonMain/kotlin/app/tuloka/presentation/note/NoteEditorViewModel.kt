package app.tuloka.presentation.note

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.tuloka.resources.Res
import app.tuloka.resources.note_saved
import app.tuloka.core.common.AppResult
import app.tuloka.domain.repository.FileRepository
import app.tuloka.domain.repository.TransferRepository
import app.tuloka.presentation.common.UiText
import app.tuloka.presentation.common.toUiText
import app.tuloka.presentation.navigation.Route
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NoteEditorViewModel(
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val route = savedStateHandle.toRoute<Route.NoteEditor>()

    private val _uiState = MutableStateFlow(NoteEditorUiState(isNew = route.fileId == null))
    val uiState: StateFlow<NoteEditorUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 2)
    val messages = _messages.asSharedFlow()

    private val _saved = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val saved = _saved.asSharedFlow()

    init {
        val fileId = route.fileId
        if (fileId == null) {
            _uiState.update { it.copy(body = route.sharedText.orEmpty(), loading = false) }
        } else {
            viewModelScope.launch { load(fileId) }
        }
    }

    private suspend fun load(fileId: String) {
        when (val result = fileRepository.readNote(fileId)) {
            is AppResult.Success -> _uiState.update {
                it.copy(title = route.title.orEmpty(), body = result.value, loading = false)
            }

            is AppResult.Failure -> {
                _messages.tryEmit(result.error.toUiText())
                _uiState.update { it.copy(loading = false) }
            }
        }
    }

    fun setTitle(value: String) = _uiState.update { it.copy(title = value) }

    fun setBody(value: String) = _uiState.update { it.copy(body = value) }

    fun save() {
        val state = _uiState.value
        if (state.saving || state.body.isBlank()) return
        _uiState.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = fileRepository.saveNote(
                fileId = route.fileId,
                folderId = route.folderId,
                title = state.title.trim(),
                body = state.body.trim()
            )
            when (result) {
                is AppResult.Success -> {
                    transferRepository.enqueueUpload(result.value)
                    _messages.tryEmit(UiText.Resource(Res.string.note_saved))
                    _saved.tryEmit(Unit)
                }

                is AppResult.Failure -> {
                    _messages.tryEmit(result.error.toUiText())
                    _uiState.update { it.copy(saving = false) }
                }
            }
        }
    }
}
