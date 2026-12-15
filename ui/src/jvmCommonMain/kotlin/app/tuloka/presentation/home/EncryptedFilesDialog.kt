package app.tuloka.presentation.home

import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import app.tuloka.presentation.components.FocusRingHost
import app.tuloka.presentation.components.glass.GlassAlertDialog
import app.tuloka.resources.Res
import app.tuloka.resources.home_encrypted_later
import app.tuloka.resources.home_encrypted_message
import app.tuloka.resources.home_encrypted_open_settings
import app.tuloka.resources.home_encrypted_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EncryptedFilesDialog(
    count: Int,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.home_encrypted_title)) },
        text = { FocusRingHost { Text(pluralStringResource(Res.plurals.home_encrypted_message, count, count)) } },
        confirmButton = {
            FocusRingHost {
                Button(onClick = onOpenSettings, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.home_encrypted_open_settings))
                }
            }
        },
        dismissButton = {
            FocusRingHost {
                OutlinedButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.home_encrypted_later))
                }
            }
        }
    )
}
