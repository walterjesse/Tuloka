package app.tuloka.presentation.duplicates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tuloka.data.repository.ActiveChannel
import app.tuloka.domain.model.DuplicateGroup
import app.tuloka.domain.model.duplicateGroupsOf
import app.tuloka.domain.repository.FileRepository
import app.tuloka.domain.repository.TrashRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class DuplicatesViewModel(
    private val fileRepository: FileRepository,
    private val trashRepository: TrashRepository,
    private val activeChannel: ActiveChannel
) : ViewModel() {

    /** Null until the first query answers, so the screen can tell "none" from "not yet". */
    val groups: StateFlow<List<DuplicateGroup>?> = activeChannel.observe()
        .flatMapLatest { chatId -> fileRepository.observeDuplicateFiles(chatId) }
        .map { files -> duplicateGroupsOf(files) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun trashCopies(group: DuplicateGroup) {
        viewModelScope.launch {
            trashRepository.moveFilesToTrash(group.duplicates.map { it.id })
        }
    }
}