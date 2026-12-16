package app.tuloka.presentation.files.fab

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp

@Stable
class FilesFabBinding {
    var visible by mutableStateOf(true)
    var lift by mutableStateOf(0.dp)
    var onAddFiles: () -> Unit = {}
    var onAddFolder: () -> Unit = {}
    var onNewNote: () -> Unit = {}

    /** Rights from the Loka, so the menu offers only what would not be refused. */
    var canAddFiles by mutableStateOf(true)
    var canAddFolder by mutableStateOf(true)
}
