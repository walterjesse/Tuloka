package app.tuloka.presentation.lan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tuloka.core.lan.LanFileEntry
import app.tuloka.core.lan.LanProtocol
import app.tuloka.core.lan.LanTransferProgress
import app.tuloka.presentation.components.glass.GlassAlertDialog
import app.tuloka.presentation.platform.LocalFolderPicker
import app.tuloka.presentation.platform.LocalLanPermissionRequester
import app.tuloka.presentation.platform.LocalMultiFilePicker
import app.tuloka.presentation.platform.PickResult
import app.tuloka.resources.Res
import app.tuloka.resources.lan_close
import app.tuloka.resources.lan_permission_denied
import app.tuloka.resources.lan_progress_percent
import app.tuloka.resources.lan_receive_checksum
import app.tuloka.resources.lan_receive_choose_folder
import app.tuloka.resources.lan_receive_decline
import app.tuloka.resources.lan_receive_failed
import app.tuloka.resources.lan_receive_hint
import app.tuloka.resources.lan_receive_incoming_summary
import app.tuloka.resources.lan_receive_incoming_title
import app.tuloka.resources.lan_receive_pin_title
import app.tuloka.resources.lan_receive_saved
import app.tuloka.resources.lan_receive_start
import app.tuloka.resources.lan_receive_stop
import app.tuloka.resources.lan_receive_waiting
import app.tuloka.resources.lan_receive_wrong_pin
import app.tuloka.resources.lan_send_action
import app.tuloka.resources.lan_send_change_files
import app.tuloka.resources.lan_send_choose_files
import app.tuloka.resources.lan_send_devices_label
import app.tuloka.resources.lan_send_failed
import app.tuloka.resources.lan_send_files_label
import app.tuloka.resources.lan_send_files_summary
import app.tuloka.resources.lan_send_manual_hint
import app.tuloka.resources.lan_send_manual_label
import app.tuloka.resources.lan_send_manual_use
import app.tuloka.resources.lan_send_no_devices
import app.tuloka.resources.lan_send_no_files
import app.tuloka.resources.lan_send_pin_hint
import app.tuloka.resources.lan_send_pin_label
import app.tuloka.resources.lan_send_rejected
import app.tuloka.resources.lan_send_search_again
import app.tuloka.resources.lan_send_searching
import app.tuloka.resources.lan_send_selected_device
import app.tuloka.resources.lan_send_sent
import app.tuloka.resources.lan_send_wrong_pin
import app.tuloka.resources.lan_tab_receive
import app.tuloka.resources.lan_tab_send
import app.tuloka.resources.lan_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun LanTransferDialog(
    initialTab: LanTab,
    initialFiles: List<String> = emptyList(),
    onDismiss: () -> Unit,
    viewModel: LanViewModel = koinViewModel()
) {
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val pin by viewModel.pin.collectAsStateWithLifecycle()
    val receiving by viewModel.receiving.collectAsStateWithLifecycle()
    val discovering by viewModel.discovering.collectAsStateWithLifecycle()
    val peers by viewModel.peers.collectAsStateWithLifecycle()
    val selectedPeer by viewModel.selectedPeer.collectAsStateWithLifecycle()
    val files by viewModel.files.collectAsStateWithLifecycle()
    val sending by viewModel.sending.collectAsStateWithLifecycle()
    val incoming by viewModel.incoming.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()

    var pinInput by remember { mutableStateOf("") }
    var manualHost by remember { mutableStateOf("") }
    var manualRejected by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }

    val filePicker = LocalMultiFilePicker.current
    val folderPicker = LocalFolderPicker.current
    val lanPermission = LocalLanPermissionRequester.current

    val withPermission: (() -> Unit) -> Unit = { action ->
        lanPermission.ensureGranted { granted ->
            permissionDenied = !granted
            if (granted) action()
        }
    }

    LaunchedEffect(initialTab, initialFiles) {
        withPermission {
            viewModel.open(initialTab)
            if (initialFiles.isNotEmpty()) viewModel.pickFiles(initialFiles)
        }
    }

    val close = {
        viewModel.close()
        onDismiss()
    }

    GlassAlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(Res.string.lan_title)) },
        confirmButton = {
            TextButton(onClick = close) {
                Text(stringResource(Res.string.lan_close))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = tab == LanTab.SEND,
                        onClick = { withPermission { viewModel.selectTab(LanTab.SEND) } },
                        label = { Text(stringResource(Res.string.lan_tab_send)) }
                    )
                    FilterChip(
                        selected = tab == LanTab.RECEIVE,
                        onClick = { withPermission { viewModel.selectTab(LanTab.RECEIVE) } },
                        label = { Text(stringResource(Res.string.lan_tab_receive)) }
                    )
                }
                if (permissionDenied) {
                    Text(
                        stringResource(Res.string.lan_permission_denied),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                HorizontalDivider()
                if (tab == LanTab.SEND) {
                    SendPane(
                        files = files,
                        discovering = discovering,
                        peers = peers,
                        selectedPeerName = selectedPeer?.deviceName,
                        selectedPeerId = selectedPeer?.deviceId,
                        sending = sending,
                        pinInput = pinInput,
                        manualHost = manualHost,
                        manualRejected = manualRejected,
                        progress = progress,
                        notice = notice,
                        onChooseFiles = {
                            filePicker.pick { refs ->
                                if (refs.isNotEmpty()) viewModel.pickFiles(refs)
                            }
                        },
                        onPickPeer = { viewModel.selectPeer(it) },
                        onSearchAgain = { withPermission { viewModel.discover() } },
                        onManualHostChange = {
                            manualHost = it
                            manualRejected = false
                        },
                        onUseManual = {
                            if (viewModel.useManualAddress(manualHost)) {
                                manualRejected = false
                            } else {
                                manualRejected = true
                            }
                        },
                        onPinChange = { value ->
                            pinInput = value.filter { ch -> ch.isDigit() }
                                .take(LanProtocol.PIN_DIGITS)
                        },
                        onSend = { withPermission { viewModel.send(pinInput) } }
                    )
                } else {
                    ReceivePane(
                        pin = pin,
                        receiving = receiving,
                        incoming = incoming,
                        progress = progress,
                        notice = notice,
                        onStart = { withPermission { viewModel.startReceiving() } },
                        onStop = viewModel::stopReceiving,
                        onChooseFolder = {
                            folderPicker.pick { result ->
                                if (result is PickResult.Picked) {
                                    viewModel.acceptIncoming(result.path)
                                } else {
                                    viewModel.declineIncoming()
                                }
                            }
                        },
                        onDecline = viewModel::declineIncoming
                    )
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SendPane(
    files: List<LanFileEntry>,
    discovering: Boolean,
    peers: List<app.tuloka.core.lan.LanPeer>,
    selectedPeerName: String?,
    selectedPeerId: String?,
    sending: Boolean,
    pinInput: String,
    manualHost: String,
    manualRejected: Boolean,
    progress: LanTransferProgress?,
    notice: LanNotice?,
    onChooseFiles: () -> Unit,
    onPickPeer: (app.tuloka.core.lan.LanPeer) -> Unit,
    onSearchAgain: () -> Unit,
    onManualHostChange: (String) -> Unit,
    onUseManual: () -> Unit,
    onPinChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(Res.string.lan_send_files_label),
            style = MaterialTheme.typography.labelLarge
        )
        if (files.isEmpty()) {
            OutlinedButton(
                onClick = onChooseFiles,
                enabled = !sending,
                shapes = ButtonDefaults.shapes()
            ) {
                Text(stringResource(Res.string.lan_send_choose_files))
            }
        } else {
            val total = files.sumOf { it.sizeBytes }
            Text(
                stringResource(Res.string.lan_send_files_summary, files.size, formatBytes(total)),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                files.take(3).joinToString(", ") { it.name } +
                    if (files.size > 3) " …" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onChooseFiles, enabled = !sending) {
                Text(stringResource(Res.string.lan_send_change_files))
            }
        }

        Text(
            stringResource(Res.string.lan_send_devices_label),
            style = MaterialTheme.typography.labelLarge
        )
        if (discovering) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(Res.string.lan_send_searching),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        } else {
            if (peers.isEmpty()) {
                Text(
                    stringResource(Res.string.lan_send_no_devices),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    peers.forEach { peer ->
                        FilterChip(
                            selected = selectedPeerId == peer.deviceId,
                            onClick = { onPickPeer(peer) },
                            label = { Text(peer.deviceName) }
                        )
                    }
                }
            }
            TextButton(onClick = onSearchAgain, enabled = !sending) {
                Text(stringResource(Res.string.lan_send_search_again))
            }
        }

        OutlinedTextField(
            value = manualHost,
            onValueChange = onManualHostChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(Res.string.lan_send_manual_label)) },
            placeholder = { Text(stringResource(Res.string.lan_send_manual_hint)) },
            singleLine = true,
            isError = manualRejected,
            enabled = !sending
        )
        TextButton(onClick = onUseManual, enabled = manualHost.isNotBlank() && !sending) {
            Text(stringResource(Res.string.lan_send_manual_use))
        }

        selectedPeerName?.let { name ->
            Text(
                stringResource(Res.string.lan_send_selected_device, name),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }

        OutlinedTextField(
            value = pinInput,
            onValueChange = onPinChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(Res.string.lan_send_pin_label)) },
            placeholder = { Text(stringResource(Res.string.lan_send_pin_hint)) },
            singleLine = true,
            enabled = !sending,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = onSend,
                enabled = !sending && selectedPeerName != null && files.isNotEmpty() &&
                    pinInput.length == LanProtocol.PIN_DIGITS,
                shapes = ButtonDefaults.shapes()
            ) {
                if (sending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(stringResource(Res.string.lan_send_action))
            }
        }

        ProgressBlock(progress = progress, sending = sending)
        NoticeBlock(notice = notice)
    }
}

@Composable
private fun ReceivePane(
    pin: String?,
    receiving: Boolean,
    incoming: LanIncoming?,
    progress: LanTransferProgress?,
    notice: LanNotice?,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onChooseFolder: () -> Unit,
    onDecline: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (receiving && pin != null) {
            Text(
                stringResource(Res.string.lan_receive_pin_title),
                style = MaterialTheme.typography.labelLarge
            )
            Text(
                text = pin,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 8.sp
            )
            Text(
                stringResource(Res.string.lan_receive_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (incoming == null) {
                Text(
                    stringResource(Res.string.lan_receive_waiting),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            TextButton(onClick = onStop) {
                Text(stringResource(Res.string.lan_receive_stop))
            }
        } else {
            Button(
                onClick = onStart,
                shapes = ButtonDefaults.shapes()
            ) {
                Text(stringResource(Res.string.lan_receive_start))
            }
        }

        incoming?.let { request ->
            HorizontalDivider()
            Text(
                stringResource(Res.string.lan_receive_incoming_title),
                style = MaterialTheme.typography.labelLarge
            )
            Text(
                stringResource(
                    Res.string.lan_receive_incoming_summary,
                    request.files.size,
                    formatBytes(request.totalBytes)
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                request.files.take(3).joinToString(", ") { it.name } +
                    if (request.files.size > 3) " …" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onChooseFolder,
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text(stringResource(Res.string.lan_receive_choose_folder))
                }
                OutlinedButton(
                    onClick = onDecline,
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text(stringResource(Res.string.lan_receive_decline))
                }
            }
        }

        ProgressBlock(progress = progress, sending = false)
        NoticeBlock(notice = notice)
    }
}

@Composable
private fun ProgressBlock(progress: LanTransferProgress?, sending: Boolean) {
    if (progress == null || progress.sending != sending) return
    val percent = if (progress.totalBytes > 0L) {
        ((progress.bytesDone * 100) / progress.totalBytes).toInt().coerceIn(0, 100)
    } else {
        100
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(
            progress = { percent / 100f },
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            stringResource(Res.string.lan_progress_percent, percent),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun NoticeBlock(notice: LanNotice?) {
    if (notice == null) return
    var failed = false
    val text = when (notice.kind) {
        LanNoticeKind.SEND_SENT -> stringResource(Res.string.lan_send_sent, notice.count)
        LanNoticeKind.SEND_REJECTED -> stringResource(Res.string.lan_send_rejected)
        LanNoticeKind.SEND_WRONG_PIN -> stringResource(Res.string.lan_send_wrong_pin)
        LanNoticeKind.SEND_FAILED -> {
            failed = true
            stringResource(Res.string.lan_send_failed, notice.detail)
        }
        LanNoticeKind.SEND_NO_FILES -> {
            failed = true
            stringResource(Res.string.lan_send_no_files)
        }
        LanNoticeKind.RECEIVE_SAVED ->
            stringResource(Res.string.lan_receive_saved, notice.count, notice.detail)
        LanNoticeKind.RECEIVE_WRONG_PIN -> {
            failed = true
            stringResource(Res.string.lan_receive_wrong_pin)
        }
        LanNoticeKind.RECEIVE_CHECKSUM -> {
            failed = true
            stringResource(Res.string.lan_receive_checksum)
        }
        LanNoticeKind.RECEIVE_FAILED -> {
            failed = true
            stringResource(Res.string.lan_receive_failed, notice.detail)
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MB".format(mb)
    return "%.2f GB".format(mb / 1024.0)
}