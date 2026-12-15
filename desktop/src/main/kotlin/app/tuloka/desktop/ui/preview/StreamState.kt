package app.tuloka.desktop.ui.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tuloka.core.crypto.DriveKeys
import app.tuloka.core.crypto.StreamCrypto
import app.tuloka.core.media.PartedMediaByteSource
import app.tuloka.core.media.TelegramMediaByteSource
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.desktop.media.ExternalMediaPlayer
import app.tuloka.desktop.media.MediaStreamServer
import app.tuloka.desktop.resources.Res as DesktopRes
import app.tuloka.desktop.resources.preview_open_failed
import app.tuloka.desktop.resources.preview_stream
import app.tuloka.domain.model.DriveFile
import app.tuloka.presentation.common.Formatters
import app.tuloka.presentation.preview.PreviewContent
import app.tuloka.resources.Res
import app.tuloka.resources.common_download
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun StreamState(
    file: DriveFile,
    content: PreviewContent.StreamedMedia,
    onDownload: () -> Unit,
    snackbarHostState: SnackbarHostState
) {
    val streamServer = koinInject<MediaStreamServer>()
    val player = koinInject<ExternalMediaPlayer>()
    val telegramClient = koinInject<TelegramClient>()
    val streamCrypto = koinInject<StreamCrypto>()
    val driveKeys = koinInject<DriveKeys>()
    val scope = rememberCoroutineScope()

    var playFailed by remember(file.id) { mutableStateOf(false) }
    if (playFailed) {
        LaunchedEffect(file.id) {
            snackbarHostState.showSnackbar(getString(DesktopRes.string.preview_open_failed))
            playFailed = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (content.isAudio) Icons.Filled.Audiotrack else Icons.Filled.Movie,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = Formatters.bytes(file.sizeBytes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = {
            scope.launch(Dispatchers.IO) {
                val contentKey = if (content.encrypted) driveKeys.get(file.chatId) else null
                val url = streamServer.serve(file.name, file.mimeType) {
                    if (content.parts.isEmpty()) {
                        TelegramMediaByteSource(telegramClient, content.remoteFileId)
                    } else {
                        PartedMediaByteSource(
                            telegramClient = telegramClient,
                            streamCrypto = streamCrypto,
                            parts = content.parts,
                            encrypted = content.encrypted,
                            contentKey = contentKey
                        )
                    }
                }
                if (!player.play(url)) playFailed = true
            }
        }) {
            Text(stringResource(DesktopRes.string.preview_stream))
        }
        OutlinedButton(onClick = onDownload) {
            Text(stringResource(Res.string.common_download))
        }
    }
}
