package app.tuloka.presentation.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tuloka.presentation.components.FocusRingHost
import app.tuloka.presentation.components.glass.GlassAlertDialog
import app.tuloka.presentation.settings.components.ModeOption
import app.tuloka.presentation.settings.components.RemoveRow
import app.tuloka.resources.Res
import app.tuloka.resources.backup_folder_keep_versions
import app.tuloka.resources.backup_folder_keep_versions_summary
import app.tuloka.resources.backup_folder_replace
import app.tuloka.resources.backup_folder_replace_summary
import app.tuloka.resources.backup_folder_when_changed
import app.tuloka.resources.common_cancel
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BackupFolderDialog(
    title: String,
    replacing: Boolean,
    onSelectReplacing: (Boolean) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            FocusRingHost {
                Column {
                    Text(
                        text = stringResource(Res.string.backup_folder_when_changed),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    ModeOption(
                        label = stringResource(Res.string.backup_folder_keep_versions),
                        summary = stringResource(Res.string.backup_folder_keep_versions_summary),
                        selected = !replacing,
                        onClick = { onSelectReplacing(false) }
                    )
                    ModeOption(
                        label = stringResource(Res.string.backup_folder_replace),
                        summary = stringResource(Res.string.backup_folder_replace_summary),
                        selected = replacing,
                        onClick = { onSelectReplacing(true) }
                    )
                    if (onRemove != null) {
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        RemoveRow(onClick = onRemove)
                    }
                }
            }
        },
        confirmButton = { FocusRingHost {} },
        dismissButton = {
            FocusRingHost {
                OutlinedButton(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes()
                ) { Text(stringResource(Res.string.common_cancel)) }
            }
        }
    )
}
