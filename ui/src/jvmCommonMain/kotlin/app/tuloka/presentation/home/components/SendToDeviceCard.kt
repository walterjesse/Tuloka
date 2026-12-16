package app.tuloka.presentation.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tuloka.presentation.common.add
import app.tuloka.presentation.components.GroupedList
import app.tuloka.resources.Res
import app.tuloka.resources.home_drop_arrivals
import app.tuloka.resources.home_drop_download_action
import app.tuloka.resources.home_send_text_action
import app.tuloka.resources.home_send_to_device_action
import app.tuloka.resources.home_send_to_device_open
import app.tuloka.resources.home_send_to_device_subtitle
import app.tuloka.resources.home_send_to_device_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Entry point for moving hand-picked files between the phones and computers signed in to the same
 * account: files land in Tuloka Drop, a normal folder in this Loka, and show up on every device.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun SendToDeviceCard(
    hasFolder: Boolean,
    arrivalCount: Int,
    sending: Boolean,
    onSend: () -> Unit,
    onSendText: () -> Unit,
    onDownload: () -> Unit,
    onOpenFolder: () -> Unit
) {
    GroupedList(horizontalPadding = 0.dp) {
        add {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Devices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp).size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.home_send_to_device_title),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (arrivalCount > 0) {
                                pluralStringResource(
                                    Res.plurals.home_drop_arrivals,
                                    arrivalCount,
                                    arrivalCount
                                )
                            } else {
                                stringResource(Res.string.home_send_to_device_subtitle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (arrivalCount > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                FlowRow(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledTonalButton(
                        onClick = onSend,
                        enabled = !sending,
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(Res.string.home_send_to_device_action))
                    }
                    TextButton(onClick = onSendText, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.home_send_text_action))
                    }
                    if (hasFolder) {
                        TextButton(onClick = onOpenFolder, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(Res.string.home_send_to_device_open))
                        }
                    }
                }
                if (arrivalCount > 0) {
                    FilledTonalButton(
                        onClick = onDownload,
                        modifier = Modifier.padding(top = 8.dp),
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(
                                Res.string.home_drop_download_action,
                                arrivalCount
                            )
                        )
                    }
                }
            }
        }
    }
}
