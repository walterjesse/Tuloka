package app.tuloka.presentation.home.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tuloka.presentation.common.add
import app.tuloka.presentation.components.GroupedList
import app.tuloka.resources.Res
import app.tuloka.resources.home_send_to_device_action
import app.tuloka.resources.home_send_to_device_open
import app.tuloka.resources.home_send_to_device_subtitle
import app.tuloka.resources.home_send_to_device_title
import org.jetbrains.compose.resources.stringResource

/**
 * Entry point for moving hand-picked files between the phones and computers signed in to the same
 * account: files land in Tuloka Drop, a normal folder in this Loka, and show up on every device.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SendToDeviceCard(
    hasFolder: Boolean,
    onSend: () -> Unit,
    onOpenFolder: () -> Unit
) {
    GroupedList(horizontalPadding = 0.dp) {
        add {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Devices,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(Res.string.home_send_to_device_title),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = stringResource(Res.string.home_send_to_device_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(
                            onClick = onSend,
                            shapes = ButtonDefaults.shapes()
                        ) {
                            Text(stringResource(Res.string.home_send_to_device_action))
                        }
                        if (hasFolder) {
                            Spacer(Modifier.width(8.dp))
                            TextButton(
                                onClick = onOpenFolder,
                                shapes = ButtonDefaults.shapes()
                            ) {
                                Text(stringResource(Res.string.home_send_to_device_open))
                            }
                        }
                    }
                }
            }
        }
    }
}
