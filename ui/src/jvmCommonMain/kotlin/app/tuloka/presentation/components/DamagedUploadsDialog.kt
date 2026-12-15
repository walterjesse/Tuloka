package app.tuloka.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import app.tuloka.presentation.components.glass.GlassAlertDialog
import app.tuloka.resources.Res
import app.tuloka.resources.common_dismiss
import app.tuloka.resources.upload_damaged_message_many
import app.tuloka.resources.upload_damaged_message_one
import app.tuloka.resources.upload_damaged_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun DamagedUploadsDialog(fileNames: List<String>, onDismiss: () -> Unit) {
    val single = fileNames.distinct().singleOrNull()
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.upload_damaged_title)) },
        text = {
            FocusRingHost {
                if (single != null) {
                    Text(stringResource(Res.string.upload_damaged_message_one, single))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(Res.string.upload_damaged_message_many))
                        Text(
                            fileNames.distinct().joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            FocusRingHost {
                Button(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.common_dismiss))
                }
            }
        }
    )
}
