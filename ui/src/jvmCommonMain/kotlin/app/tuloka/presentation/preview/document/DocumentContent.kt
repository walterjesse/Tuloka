package app.tuloka.presentation.preview.document

data class DocumentContent(
    val blocks: List<DocBlock>,
    val truncated: Boolean = false
)
