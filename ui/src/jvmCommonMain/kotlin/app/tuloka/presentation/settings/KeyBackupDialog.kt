package app.tuloka.presentation.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.tuloka.presentation.components.FocusRingHost
import app.tuloka.presentation.components.dpadExit
import app.tuloka.resources.settings_change_passphrase
import app.tuloka.resources.settings_change_passphrase_action
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.tuloka.presentation.components.glass.GlassAlertDialog
import app.tuloka.resources.Res
import app.tuloka.resources.common_cancel
import app.tuloka.resources.settings_back_encryption_key
import app.tuloka.resources.settings_hint_optional
import app.tuloka.resources.settings_passphrase
import app.tuloka.resources.settings_passphrase_min_length
import app.tuloka.resources.settings_passphrase_unrecoverable
import app.tuloka.resources.settings_passphrases_do_not_match
import app.tuloka.resources.settings_repeat_passphrase
import app.tuloka.resources.settings_required_encryption_key_wrapped
import app.tuloka.resources.settings_save_backup
import app.tuloka.resources.settings_stored_unencrypted_never_put

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KeyBackupDialog(
    working: Boolean,
    onConfirm: (passphrase: String, hint: String) -> Unit,
    onDismiss: () -> Unit,
    changing: Boolean = false
) {
    var passphrase by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    val mismatch = repeated.isNotEmpty() && passphrase != repeated
    val tooShort = passphrase.isNotEmpty() && passphrase.length < MIN_LENGTH

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (changing) Res.string.settings_change_passphrase else Res.string.settings_back_encryption_key
                )
            )
        },
        text = {
            FocusRingHost {
                Column {
                    Text(
                        text = stringResource(Res.string.settings_required_encryption_key_wrapped),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(Res.string.settings_passphrase_unrecoverable),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text(stringResource(Res.string.settings_passphrase)) },
                        singleLine = true,
                        isError = tooShort,
                        supportingText = if (tooShort) {
                            {
                                Text(
                                    stringResource(
                                        Res.string.settings_passphrase_min_length,
                                        MIN_LENGTH
                                    )
                                )
                            }
                        } else null,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().dpadExit()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = repeated,
                        onValueChange = { repeated = it },
                        label = { Text(stringResource(Res.string.settings_repeat_passphrase)) },
                        singleLine = true,
                        isError = mismatch,
                        supportingText = if (mismatch) {
                            { Text(stringResource(Res.string.settings_passphrases_do_not_match)) }
                        } else null,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().dpadExit()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = hint,
                        onValueChange = { hint = it },
                        label = { Text(stringResource(Res.string.settings_hint_optional)) },
                        singleLine = true,
                        supportingText = { Text(stringResource(Res.string.settings_stored_unencrypted_never_put)) },
                        modifier = Modifier.fillMaxWidth().dpadExit()
                    )
                }
            }
        },
        confirmButton = {
            FocusRingHost {
                Button(
                    onClick = { onConfirm(passphrase, hint.trim()) },
                    shapes = ButtonDefaults.shapes(),
                    enabled = !working && passphrase.length >= MIN_LENGTH && passphrase == repeated
                ) {
                    Text(
                        stringResource(
                            if (changing) Res.string.settings_change_passphrase_action else Res.string.settings_save_backup
                        )
                    )
                }
            }
        },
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

private const val MIN_LENGTH = 8
