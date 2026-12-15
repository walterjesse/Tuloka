package app.tuloka.presentation.settings.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import app.tuloka.resources.Res
import app.tuloka.resources.settings_shown_channels_private_owned
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ChannelCriteria() {
    Text(
        text = stringResource(Res.string.settings_shown_channels_private_owned),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
