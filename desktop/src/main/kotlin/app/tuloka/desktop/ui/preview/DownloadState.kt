package app.tuloka.desktop.ui.preview

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.runtime.Composable
import app.tuloka.presentation.common.Formatters
import app.tuloka.presentation.components.EmptyState
import app.tuloka.resources.Res
import app.tuloka.resources.common_download
import app.tuloka.resources.preview_download_view
import app.tuloka.resources.preview_requires_download
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DownloadState(sizeBytes: Long, onDownload: () -> Unit) {
    EmptyState(
        icon = Icons.Filled.Download,
        title = stringResource(Res.string.preview_download_view),
        description = stringResource(
            Res.string.preview_requires_download,
            Formatters.bytes(sizeBytes)
        ),
        actionLabel = stringResource(Res.string.common_download),
        onAction = onDownload
    )
}
