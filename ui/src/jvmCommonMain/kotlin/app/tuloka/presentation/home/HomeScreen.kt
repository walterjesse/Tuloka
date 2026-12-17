package app.tuloka.presentation.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tuloka.domain.model.FileCategory
import app.tuloka.domain.model.FileSortField
import app.tuloka.domain.model.SortDirection
import app.tuloka.presentation.collection.CollectionType
import app.tuloka.presentation.common.CollectSnackbarMessages
import app.tuloka.presentation.common.add
import app.tuloka.presentation.components.BottomBarSnackbarHost
import app.tuloka.presentation.components.ConfirmDialog
import app.tuloka.presentation.components.ConnectionDot
import app.tuloka.presentation.components.DriveAvatarSwitcher
import app.tuloka.presentation.components.EmptyState
import app.tuloka.presentation.components.FileThumbnail
import app.tuloka.presentation.components.FolderGlyph
import app.tuloka.presentation.components.HorizontalScrollbar
import app.tuloka.presentation.components.IconTooltip
import app.tuloka.presentation.components.PermissionWarningCard
import app.tuloka.presentation.components.VerticalScrollbar
import app.tuloka.presentation.components.glass.GlassScaffold
import app.tuloka.presentation.components.glass.GlassToolbarItem
import app.tuloka.presentation.components.glassAwareTopAppBarColors
import app.tuloka.presentation.components.horizontalBleed
import app.tuloka.presentation.components.horizontalFadingEdges
import app.tuloka.presentation.components.keyboardCollection
import app.tuloka.presentation.components.keyboardCollectionItem
import app.tuloka.presentation.components.rememberKeyboardCollection
import app.tuloka.presentation.components.wheelToHorizontalScroll
import app.tuloka.presentation.home.components.BackupCard
import app.tuloka.presentation.home.components.FirstBackupCard
import app.tuloka.presentation.home.components.CollectionLinks
import app.tuloka.presentation.home.components.PendingSyncCard
import app.tuloka.presentation.home.components.SendToDeviceCard
import app.tuloka.presentation.home.components.SectionHeader
import app.tuloka.presentation.home.components.StorageCard
import app.tuloka.presentation.lan.LanLaunchRequests
import app.tuloka.presentation.lan.LanTab
import app.tuloka.presentation.lan.LanTransferCard
import app.tuloka.presentation.navigation.LocalBottomBarInset
import app.tuloka.presentation.platform.LocalMultiFilePicker
import app.tuloka.presentation.platform.LocalPermissionRequester
import app.tuloka.presentation.platform.LocalPlatformCapabilities
import app.tuloka.presentation.preview.PreviewSequence
import app.tuloka.resources.Res
import app.tuloka.resources.app_name
import app.tuloka.resources.files_add_files
import app.tuloka.resources.files_back_import_appear
import app.tuloka.resources.files_nothing_here_yet
import app.tuloka.resources.home_cancel_backup_action
import app.tuloka.resources.home_cancel_backup_title
import app.tuloka.resources.home_lock_app
import app.tuloka.resources.home_open_drives
import app.tuloka.resources.home_queued_uploads_discarded_files
import app.tuloka.resources.home_section_favorites
import app.tuloka.resources.home_section_recent
import app.tuloka.resources.home_section_storage
import app.tuloka.resources.home_see_all
import app.tuloka.resources.home_send_to_device_action
import app.tuloka.resources.home_send_text_cancel
import app.tuloka.resources.home_send_text_hint
import app.tuloka.resources.home_send_text_send
import app.tuloka.resources.home_send_text_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenChannels: () -> Unit,
    onOpenCollection: (CollectionType) -> Unit,
    onOpenAllFiles: () -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenBackupSettings: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    viewModel: HomeViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sections by viewModel.sections.collectAsStateWithLifecycle()
    var lastConnectionStatus by remember { mutableStateOf<ConnectionStatus?>(null) }
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val pendingSync by viewModel.pendingSync.collectAsStateWithLifecycle()
    var shownSync by remember { mutableStateOf(pendingSync) }
    if (pendingSync.visible) shownSync = pendingSync
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionRequester = LocalPermissionRequester.current
    val capabilities = LocalPlatformCapabilities.current
    val uploadPicker = LocalMultiFilePicker.current
    val dropFolderId by viewModel.dropFolderId.collectAsStateWithLifecycle()
    val dropArrivals by viewModel.dropArrivals.collectAsStateWithLifecycle()
    val dropSending by viewModel.dropSending.collectAsStateWithLifecycle()
    var showSendText by remember { mutableStateOf(false) }
    val lanLaunchRequests = koinInject<LanLaunchRequests>()
    val onSendToDevices: () -> Unit = {
        uploadPicker.pick { references ->
            if (references.isNotEmpty()) viewModel.sendToDevices(references)
        }
    }

    val lockedFiles by viewModel.lockedFilesPrompt.collectAsStateWithLifecycle()
    if (lockedFiles > 0) {
        EncryptedFilesDialog(
            count = lockedFiles,
            onOpenSettings = {
                viewModel.dismissLockedFilesPrompt()
                onOpenSecuritySettings()
            },
            onDismiss = viewModel::dismissLockedFilesPrompt
        )
    }

    if (showSendText) {
        SendTextDialog(
            onDismiss = { showSendText = false },
            onSend = { text ->
                showSendText = false
                viewModel.sendText(text)
            }
        )
    }

    var confirmCancelBackup by remember { mutableStateOf<String?>(null) }
    confirmCancelBackup?.let { sessionId ->
        ConfirmDialog(
            title = stringResource(Res.string.home_cancel_backup_title),
            message = stringResource(Res.string.home_queued_uploads_discarded_files),
            confirmLabel = stringResource(Res.string.home_cancel_backup_action),
            destructive = true,
            onConfirm = {
                confirmCancelBackup = null
                viewModel.cancelBackup(sessionId)
            },
            onDismiss = { confirmCancelBackup = null }
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val status = rememberConnectionStatus(
        offline = state.offline,
        connection = state.connection,
        known = !state.loading,
        claimFirstConnect = viewModel::claimFirstConnect
    )
    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    GlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { BottomBarSnackbarHost(snackbarHostState) },
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(Res.string.app_name)) },
                subtitle = {
                    AnimatedVisibility(
                        visible = status != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        val shown = status ?: lastConnectionStatus
                        if (shown != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ConnectionDot(status = shown.indicator)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(shown.labelRes))
                            }
                        }
                    }
                    lastConnectionStatus = status ?: lastConnectionStatus
                },
                actions = {
                    if (state.activeChannel != null) {
                        GlassToolbarItem {
                            IconTooltip(
                                label = stringResource(Res.string.home_send_to_device_action)
                            ) {
                                IconButton(onClick = onSendToDevices) {
                                    Icon(
                                        Icons.Filled.Devices,
                                        contentDescription = stringResource(
                                            Res.string.home_send_to_device_action
                                        )
                                    )
                                }
                            }
                        }
                    }
                    if (state.appLockEnabled) {
                        GlassToolbarItem {
                            IconTooltip(label = stringResource(Res.string.home_lock_app)) {
                                IconButton(onClick = viewModel::lockNow) {
                                    Icon(
                                        Icons.Filled.Lock,
                                        contentDescription = stringResource(Res.string.home_lock_app)
                                    )
                                }
                            }
                        }
                    }
                    state.activeChannel?.let { channel ->
                        val driveCount by viewModel.driveCount.collectAsStateWithLifecycle()
                        IconTooltip(label = stringResource(Res.string.home_open_drives)) {
                            IconButton(
                                onClick = onOpenChannels,
                                modifier = Modifier.padding(end = 8.dp)
                            ) {
                                DriveAvatarSwitcher(
                                    channel = channel,
                                    canCycle = driveCount > 1,
                                    onCycle = viewModel::cycleDrive,
                                    size = AVATAR_SIZE,
                                    contentDescription = stringResource(
                                        Res.string.home_open_drives
                                    )
                                )
                            }
                        }
                    }
                },
                colors = glassAwareTopAppBarColors(),
                scrollBehavior = scrollBehavior
            )
        }
    ) { padding ->
        if (state.loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                HomeSkeleton(
                    sections = sections,
                    showBackupCard = capabilities.supportsAutoBackup,
                    contentPadding = padding.add(
                        horizontal = 16.dp,
                        top = 8.dp,
                        bottom = 24.dp + LocalBottomBarInset.current
                    ),
                    modifier = Modifier.widthIn(max = MAX_CONTENT_WIDTH)
                )
            }
            return@GlassScaffold
        }
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val homeListState = rememberLazyListState()
            LazyColumn(
                state = homeListState,
                modifier = Modifier
                    .widthIn(max = MAX_CONTENT_WIDTH)
                    .fillMaxSize(),
                contentPadding = padding.add(
                    horizontal = 16.dp,
                    top = 8.dp,
                    bottom = 24.dp + LocalBottomBarInset.current
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (state.missingPermissions.isNotEmpty()) {
                    item(key = "permissions") {
                        Column(Modifier.animateItem()) {
                            PermissionWarningCard(
                                missing = state.missingPermissions,
                                onGrant = {
                                    permissionRequester.request(state.missingPermissions) {
                                        viewModel.refreshPermissions()
                                    }
                                }
                            )
                        }
                    }
                }
                if (state.showFirstBackupCelebration) {
                    item(key = "first-backup") {
                        Column(Modifier.animateItem()) {
                            FirstBackupCard(
                                bytes = state.firstBackupBytes,
                                files = state.firstBackupFiles,
                                onDismiss = viewModel::dismissFirstBackupCelebration
                            )
                        }
                    }
                }
                if (capabilities.supportsAutoBackup) {
                    item(key = "backup") {
                        Column(Modifier.animateItem()) {
                            BackupCard(
                                state = state,
                                scanning = scanning,
                                onChooseFolders = onOpenBackupSettings,
                                onScanNow = viewModel::scanNow,
                                onBackUpPending = viewModel::backUpPending,
                                onPause = viewModel::pauseBackup,
                                onResume = viewModel::resumeBackup,
                                onCancel = { confirmCancelBackup = it },
                                onOpenTransfers = onOpenTransfers,
                                onRetryFailedTransfers = viewModel::retryFailedTransfers
                            )
                        }
                    }
                }
                if (pendingSync.visible) {
                    item(key = "pending-sync") {
                        Column(Modifier.animateItem()) {
                            PendingSyncCard(pending = shownSync, onSyncNow = viewModel::syncNow)
                        }
                    }
                }
                item(key = "lan-transfer") {
                    Column(Modifier.animateItem()) {
                        LanTransferCard(
                            onSend = { lanLaunchRequests.open(LanTab.SEND) },
                            onReceive = { lanLaunchRequests.open(LanTab.RECEIVE) }
                        )
                    }
                }
                if (state.activeChannel != null) {
                    item(key = "device-drop") {
                        Column(Modifier.animateItem()) {
                            SendToDeviceCard(
                                hasFolder = dropFolderId != null,
                                arrivalCount = dropArrivals.size,
                                sending = dropSending,
                                onSend = onSendToDevices,
                                onSendText = { showSendText = true },
                                onDownload = viewModel::downloadDropArrivals,
                                onOpenFolder = {
                                    viewModel.markDropSeen()
                                    dropFolderId?.let(onOpenFolder)
                                }
                            )
                        }
                    }
                }
                if (state.favoriteFolders.isNotEmpty()) {
                    item(key = "favorites") {
                        Column(Modifier.animateItem()) {
                            SectionHeader(
                                title = stringResource(Res.string.home_section_favorites),
                                actionLabel = stringResource(Res.string.home_see_all),
                                onAction = { onOpenCollection(CollectionType.FAVORITES) }
                            )
                            Spacer(Modifier.height(4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                state.favoriteFolders.take(5).forEach { folder ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.medium)
                                            .clickable(role = Role.Button) { onOpenFolder(folder.id) }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FolderGlyph(icon = folder.icon)
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            folder.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (state.showRecentSection && state.recentFiles.isNotEmpty()) {
                    item(key = "recent") {
                        Column(Modifier.animateItem()) {
                            SectionHeader(stringResource(Res.string.home_section_recent))
                            Spacer(Modifier.height(8.dp))
                            val recentState = rememberLazyListState()
                            val recentKeyboard = rememberKeyboardCollection(recentState, horizontal = true)
                            Column(Modifier.horizontalBleed(16.dp)) {
                                LazyRow(
                                    state = recentState,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    modifier = Modifier
                                        .horizontalFadingEdges(recentState, 24.dp)
                                        .wheelToHorizontalScroll(recentState)
                                        .keyboardCollection(
                                            recentKeyboard,
                                            state.recentFiles.size,
                                            label = stringResource(Res.string.home_section_recent)
                                        )
                                ) {
                                    itemsIndexed(state.recentFiles, key = { _, it -> it.id }) { index, file ->
                                        Column(
                                            modifier = Modifier
                                                .keyboardCollectionItem(recentKeyboard, index)
                                                .width(112.dp)
                                                .clip(MaterialTheme.shapes.large)
                                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                                .clickable(role = Role.Button) {
                                                    onOpenFile(
                                                        file.id,
                                                        PreviewSequence(
                                                            sortField = FileSortField.DATE_ADDED,
                                                            sortDirection = SortDirection.DESCENDING
                                                        )
                                                    )
                                                }
                                                .padding(6.dp)
                                        ) {
                                            FileThumbnail(
                                                file = file,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .size(100.dp)
                                                    .clip(MaterialTheme.shapes.medium)
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = file.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 2.dp)
                                            )
                                        }
                                    }
                                }
                                HorizontalScrollbar(
                                    recentState,
                                    Modifier.padding(start = 16.dp, top = 6.dp, end = 16.dp)
                                )
                            }
                        }
                    }
                }
                if (state.storage.any { it.totalBytes > 0 }) {
                    item(key = "storage") {
                        Column(Modifier.animateItem()) {
                            SectionHeader(stringResource(Res.string.home_section_storage))
                            Spacer(Modifier.height(8.dp))
                            StorageCard(
                                slices = state.storage,
                                onOpenAllFiles = onOpenAllFiles,
                                onOpenCategory = onOpenCategory,
                                modifier = Modifier.focusable(
                                    enabled = LocalPlatformCapabilities.current.usesRemoteControl
                                )
                            )
                        }
                    }
                }
                if (state.totalFiles == 0 && !state.rebuilding && state.favoriteFolders.isEmpty()) {
                    item(key = "empty") {
                        Column(Modifier.animateItem()) {
                            EmptyState(
                                icon = Icons.Outlined.FolderOff,
                                title = stringResource(Res.string.files_nothing_here_yet),
                                description = stringResource(Res.string.files_back_import_appear),
                                actionLabel = stringResource(Res.string.files_add_files),
                                onAction = onOpenAllFiles
                            )
                        }
                    }
                }
                item(key = "collections") {
                    Column(Modifier.animateItem()) {
                        CollectionLinks(
                            showArchived = state.showArchivedSection,
                            showHidden = state.showHiddenSection,
                            activeTransferCount = state.activeTransferCount,
                            transferEtaSeconds = state.transferEtaSeconds,
                            offlineBytes = state.offlineBytes,
                            onOpenCollection = onOpenCollection,
                            onOpenTransfers = onOpenTransfers,
                            onOpenTrash = onOpenTrash
                        )
                    }
                }
            }
            VerticalScrollbar(homeListState, PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()))
        }
    }
}

private val AVATAR_SIZE = 32.dp
private val MAX_CONTENT_WIDTH = 840.dp

@Composable
private fun SendTextDialog(
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.home_send_text_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(Res.string.home_send_text_hint)) },
                minLines = 3,
                maxLines = 8
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSend(text) },
                enabled = text.isNotBlank()
            ) {
                Text(stringResource(Res.string.home_send_text_send))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.home_send_text_cancel))
            }
        }
    )
}
