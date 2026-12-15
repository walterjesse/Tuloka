package app.tuloka.presentation.preview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tuloka.presentation.components.VerticalScrollbar
import app.tuloka.presentation.preview.document.DocBlock
import app.tuloka.presentation.preview.document.DocumentContent
import app.tuloka.presentation.preview.documentview.DocBlockView
import app.tuloka.resources.Res
import app.tuloka.resources.preview_document_truncated
import org.jetbrains.compose.resources.stringResource

@Composable
fun DocumentPreview(
    content: DocumentContent,
    contentPadding: PaddingValues,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    textScale: Float = 1f
) {
    val listState = rememberLazyListState()
    Box(modifier = modifier.fillMaxSize()) {
        SelectionContainer {
            LazyColumn(
                state = listState,
                contentPadding = contentPadding,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(content.blocks) { index, block ->
                    Box(
                        modifier = Modifier
                            .widthIn(max = MaxReadableWidth)
                            .fillMaxWidth()
                            .padding(top = if (index == 0) 0.dp else block.spacingAbove())
                    ) {
                        DocBlockView(block = block, textScale = textScale, onOpenUrl = onOpenUrl)
                    }
                }
                if (content.truncated) {
                    item {
                        Text(
                            text = stringResource(Res.string.preview_document_truncated),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .widthIn(max = MaxReadableWidth)
                                .fillMaxWidth()
                                .padding(top = 16.dp)
                        )
                    }
                }
            }
        }
        VerticalScrollbar(listState, contentPadding)
    }
}

private fun DocBlock.spacingAbove(): Dp = when (this) {
    is DocBlock.Heading -> 16.dp
    is DocBlock.SlideHeader -> 24.dp
    is DocBlock.Paragraph -> if (listMarker != null) 4.dp else 10.dp
    else -> 10.dp
}

private val MaxReadableWidth = 840.dp
