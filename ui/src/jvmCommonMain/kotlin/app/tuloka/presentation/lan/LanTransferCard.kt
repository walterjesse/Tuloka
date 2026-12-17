package app.tuloka.presentation.lan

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
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tuloka.presentation.common.add
import app.tuloka.presentation.components.GroupedList
import app.tuloka.resources.Res
import app.tuloka.resources.home_lan_receive_action
import app.tuloka.resources.home_lan_send_action
import app.tuloka.resources.home_lan_subtitle
import app.tuloka.resources.home_lan_title
import org.jetbrains.compose.resources.stringResource

/** Entry point for sending files straight to another Tuloka device on the same network. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun LanTransferCard(
    onSend: () -> Unit,
    onReceive: () -> Unit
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
                            imageVector = Icons.Filled.Wifi,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp).size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.home_lan_title),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            stringResource(Res.string.home_lan_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(Res.string.home_lan_send_action))
                    }
                    FilledTonalButton(
                        onClick = onReceive,
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(Res.string.home_lan_receive_action))
                    }
                }
            }
        }
    }
}