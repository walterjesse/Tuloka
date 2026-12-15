package app.tuloka.presentation.files

import app.tuloka.core.files.ImportedFile

data class PendingImport(
    val file: ImportedFile,
    val destination: String?,
    val clashingIds: List<String>
)
