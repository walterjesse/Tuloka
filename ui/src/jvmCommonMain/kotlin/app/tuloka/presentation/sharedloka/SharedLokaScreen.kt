package app.tuloka.presentation.sharedloka

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tuloka.domain.model.FolderAccess
import app.tuloka.domain.model.FolderAccessLevel
import app.tuloka.domain.model.LokaMember
import app.tuloka.domain.model.LokaPermission
import app.tuloka.domain.model.LokaPolicy
import app.tuloka.domain.model.LokaRole
import app.tuloka.domain.model.LokaTelegramStatus
import app.tuloka.presentation.common.add
import app.tuloka.presentation.components.IconTooltip
import app.tuloka.presentation.components.LoadingState
import app.tuloka.presentation.components.VerticalScrollbar
import app.tuloka.presentation.components.glass.GlassScaffold
import app.tuloka.presentation.components.glass.GlassToolbarItem
import app.tuloka.presentation.components.glass.GlassToolbarTitle
import app.tuloka.presentation.components.liftedTopAppBarColors
import app.tuloka.presentation.components.rememberToolbarLift
import app.tuloka.presentation.platform.LocalTextClipboard
import app.tuloka.presentation.settings.KeyBackupDialog
import app.tuloka.presentation.settings.KeyHint
import app.tuloka.presentation.settings.KeyRestoreDialog
import app.tuloka.resources.Res
import app.tuloka.resources.common_back
import app.tuloka.resources.common_dismiss
import app.tuloka.resources.shared_loka
import app.tuloka.resources.shared_loka_copy_link
import app.tuloka.resources.shared_loka_create_invite
import app.tuloka.resources.shared_loka_encryption_required_body
import app.tuloka.resources.shared_loka_encryption_required_title
import app.tuloka.resources.shared_loka_folder_access
import app.tuloka.resources.shared_loka_folder_hint
import app.tuloka.resources.shared_loka_folder_overrides
import app.tuloka.resources.shared_loka_folder_title
import app.tuloka.resources.shared_loka_follow_role
import app.tuloka.resources.shared_loka_invite
import app.tuloka.resources.shared_loka_invite_hint
import app.tuloka.resources.shared_loka_level_hidden
import app.tuloka.resources.shared_loka_link_copied
import app.tuloka.resources.shared_loka_level_read_only
import app.tuloka.resources.shared_loka_members
import app.tuloka.resources.shared_loka_not_member
import app.tuloka.resources.shared_loka_perm_delete
import app.tuloka.resources.shared_loka_perm_download
import app.tuloka.resources.shared_loka_perm_invite
import app.tuloka.resources.shared_loka_perm_manage_roles
import app.tuloka.resources.shared_loka_perm_upload
import app.tuloka.resources.shared_loka_perm_view_files
import app.tuloka.resources.shared_loka_perm_view_hidden
import app.tuloka.resources.shared_loka_role_admin
import app.tuloka.resources.shared_loka_role_member
import app.tuloka.resources.shared_loka_role_owner
import app.tuloka.resources.shared_loka_role_viewer
import app.tuloka.resources.shared_loka_roles
import app.tuloka.resources.shared_loka_status_banned
import app.tuloka.resources.shared_loka_status_left
import app.tuloka.resources.shared_loka_status_restricted
import app.tuloka.resources.shared_loka_summary
import app.tuloka.resources.shared_loka_sync
import app.tuloka.resources.settings_restore_encryption_key
import app.tuloka.resources.settings_set_passphrase
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedLokaScreen(
    onBack: () -> Unit,
    viewModel: SharedLokaViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val syncing by viewModel.syncing.collectAsStateWithLifecycle()
    val inviteLink by viewModel.inviteLink.collectAsStateWithLifecycle()
    val keyBackupWorking by viewModel.keyBackupWorking.collectAsStateWithLifecycle()
    val keyHint by viewModel.keyHint.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val lifted by rememberToolbarLift(listState)
    var roleTarget by remember { mutableStateOf<LokaMember?>(null) }
    var folderTarget by remember { mutableStateOf<LokaFolder?>(null) }
    var showKeyBackupDialog by remember { mutableStateOf(false) }
    var showKeyRestoreDialog by remember { mutableStateOf(false) }
    var checkingBackup by remember { mutableStateOf(false) }

    LaunchedEffect(checkingBackup, keyHint) {
        if (!checkingBackup) return@LaunchedEffect
        when (keyHint) {
            is KeyHint.Loaded -> {
                checkingBackup = false
                showKeyRestoreDialog = true
            }

            KeyHint.Missing, KeyHint.Failed -> {
                checkingBackup = false
                showKeyBackupDialog = true
            }

            KeyHint.Unknown, KeyHint.Loading -> Unit
        }
    }

    GlassScaffold(
        topBar = {
            TopAppBar(
                colors = liftedTopAppBarColors(lifted),
                title = { GlassToolbarTitle { Text(stringResource(Res.string.shared_loka)) } },
                navigationIcon = {
                    GlassToolbarItem {
                        IconTooltip(label = stringResource(Res.string.common_back)) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(Res.string.common_back)
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (state.loading) {
            LoadingState(Modifier.padding(padding))
            return@GlassScaffold
        }
        Box {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = padding.add(horizontal = 16.dp, top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "summary") {
                    SummaryCard(
                        title = state.title,
                        memberCount = state.members.size,
                        role = state.access.role,
                        syncing = syncing,
                        onSync = viewModel::sync
                    )
                }
                if (state.encryptionReady == false) {
                    item(key = "encryption") {
                        EncryptionRequiredCard(
                            onSetPassphrase = {
                                if (!checkingBackup) {
                                    if (keyHint == KeyHint.Failed || keyHint == KeyHint.Unknown) {
                                        viewModel.loadKeyHint()
                                    }
                                    checkingBackup = true
                                }
                            },
                            onRestore = {
                                if (keyHint == KeyHint.Unknown || keyHint == KeyHint.Failed) {
                                    viewModel.loadKeyHint()
                                }
                                showKeyRestoreDialog = true
                            }
                        )
                    }
                }
                item(key = "members") {
                    SectionHeader(stringResource(Res.string.shared_loka_members))
                }
                if (state.members.isEmpty()) {
                    item(key = "members-empty") {
                        Text(
                            text = stringResource(Res.string.shared_loka_not_member),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(state.members, key = { it.userId }) { member ->
                        MemberCard(
                            member = member,
                            isSelf = member.userId == state.access.userId,
                            editable = state.canManageRoles && member.role != LokaRole.OWNER,
                            onEdit = { roleTarget = member }
                        )
                    }
                }
                item(key = "invite") {
                    SectionHeader(stringResource(Res.string.shared_loka_invite))
                    InviteCard(
                        link = inviteLink,
                        canInvite = state.canInvite,
                        onCreate = viewModel::createInviteLink
                    )
                }
                item(key = "roles") {
                    SectionHeader(stringResource(Res.string.shared_loka_roles))
                    LokaRolesCard(
                        policy = state.policy,
                        editable = state.canManageRoles,
                        onToggle = viewModel::setPermission
                    )
                }
                item(key = "folders") {
                    SectionHeader(stringResource(Res.string.shared_loka_folder_access))
                    Text(
                        text = stringResource(Res.string.shared_loka_folder_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(state.folders, key = { it.id }) { folder ->
                    val overrides = state.folderAccess.count { it.folderId == folder.id }
                    FolderRow(
                        folder = folder,
                        overrides = overrides,
                        onOpen = { folderTarget = folder }
                    )
                }
            }
            VerticalScrollbar(
                listState,
                PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding()
                )
            )
        }
    }

    roleTarget?.let { member ->
        RolePickerDialog(
            member = member,
            onPick = { role ->
                viewModel.setRole(member.userId, role)
                roleTarget = null
            },
            onDismiss = { roleTarget = null }
        )
    }
    folderTarget?.let { folder ->
        FolderAccessDialog(
            folder = folder,
            members = state.members,
            overrides = state.folderAccess.filter { it.folderId == folder.id },
            editable = state.canManageRoles,
            onPick = viewModel::setFolderAccess,
            onDismiss = { folderTarget = null }
        )
    }
    if (showKeyBackupDialog) {
        KeyBackupDialog(
            working = keyBackupWorking,
            changing = false,
            onConfirm = { passphrase, hint ->
                showKeyBackupDialog = false
                viewModel.backUpEncryptionKey(passphrase, hint)
            },
            onDismiss = { showKeyBackupDialog = false }
        )
    }
    if (showKeyRestoreDialog) {
        KeyRestoreDialog(
            working = keyBackupWorking,
            hint = keyHint,
            onConfirm = { passphrase ->
                showKeyRestoreDialog = false
                viewModel.restoreEncryptionKey(passphrase)
            },
            onDismiss = { showKeyRestoreDialog = false }
        )
    }
}

@Composable
private fun EncryptionRequiredCard(
    onSetPassphrase: () -> Unit,
    onRestore: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(Modifier.size(10.dp))
                Text(
                    text = stringResource(Res.string.shared_loka_encryption_required_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(Res.string.shared_loka_encryption_required_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSetPassphrase) {
                    Text(stringResource(Res.string.settings_set_passphrase))
                }
                OutlinedButton(onClick = onRestore) {
                    Text(stringResource(Res.string.settings_restore_encryption_key))
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(
    title: String,
    memberCount: Int,
    role: LokaRole?,
    syncing: Boolean,
    onSync: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = title.ifBlank { stringResource(Res.string.shared_loka) },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(
                    Res.string.shared_loka_summary,
                    memberCount,
                    role?.let { stringResource(roleLabel(it)) }
                        ?: stringResource(Res.string.shared_loka_not_member)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onSync, enabled = !syncing) {
                Icon(Icons.Filled.Sync, contentDescription = null)
                Text(
                    text = stringResource(Res.string.shared_loka_sync),
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun MemberCard(
    member: LokaMember,
    isSelf: Boolean,
    editable: Boolean,
    onEdit: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (editable) Modifier.clickable { onEdit() } else Modifier)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = member.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val username = member.username
                if (username != null) {
                    Text(
                        text = "@$username",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val status = when (member.status) {
                    LokaTelegramStatus.LEFT -> Res.string.shared_loka_status_left
                    LokaTelegramStatus.RESTRICTED -> Res.string.shared_loka_status_restricted
                    LokaTelegramStatus.BANNED -> Res.string.shared_loka_status_banned
                    else -> null
                }
                if (status != null) {
                    Text(
                        text = stringResource(status),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            FilterChip(
                selected = false,
                onClick = onEdit,
                enabled = editable,
                label = { Text(stringResource(roleLabel(member.role))) }
            )
        }
    }
}

@Composable
private fun InviteCard(link: String?, canInvite: Boolean, onCreate: () -> Unit) {
    val clipboard = LocalTextClipboard.current
    var copied by remember(link) { mutableStateOf(false) }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = stringResource(Res.string.shared_loka_invite_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = onCreate, enabled = canInvite) {
                Icon(Icons.Filled.Link, contentDescription = null)
                Text(
                    text = stringResource(Res.string.shared_loka_create_invite),
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
            if (link != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = link,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        copied = clipboard.copy(link)
                    }
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                        contentDescription = null
                    )
                    Text(
                        text = stringResource(
                            if (copied) Res.string.shared_loka_link_copied
                            else Res.string.shared_loka_copy_link
                        ),
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LokaRolesCard(
    policy: LokaPolicy,
    editable: Boolean,
    onToggle: (LokaRole, LokaPermission, Boolean) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(vertical = 4.dp)) {
            listOf(LokaRole.ADMIN, LokaRole.MEMBER, LokaRole.VIEWER).forEachIndexed { index, role ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(
                        text = stringResource(roleLabel(role)),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(4.dp))
                    LokaPermission.entries.forEach { permission ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(permissionLabel(permission)),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = policy.allows(role, permission),
                                onCheckedChange = { onToggle(role, permission, it) },
                                enabled = editable && role != LokaRole.OWNER
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderRow(folder: LokaFolder, overrides: Int, onOpen: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpen() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Folder,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = folder.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp)
            )
            if (overrides > 0) {
                Text(
                    text = stringResource(Res.string.shared_loka_folder_overrides, overrides),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RolePickerDialog(
    member: LokaMember,
    onPick: (LokaRole) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(member.displayName) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // The owner is fixed, so it is only offered on the person who already is one.
                LokaRole.entries
                    .filter { it != LokaRole.OWNER || member.role == LokaRole.OWNER }
                    .forEach { role ->
                    FilterChip(
                        selected = role == member.role,
                        onClick = { onPick(role) },
                        label = { Text(stringResource(roleLabel(role))) }
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_dismiss)) }
        }
    )
}

@Composable
private fun FolderAccessDialog(
    folder: LokaFolder,
    members: List<LokaMember>,
    overrides: List<FolderAccess>,
    editable: Boolean,
    onPick: (String, Long, FolderAccessLevel?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.shared_loka_folder_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(folder.name, style = MaterialTheme.typography.titleSmall)
                members.forEach { member ->
                    val level = overrides.firstOrNull { it.userId == member.userId }?.level
                    Column {
                        Text(member.displayName, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LevelChip(
                                label = stringResource(Res.string.shared_loka_follow_role),
                                selected = level == null,
                                enabled = editable,
                                onClick = { onPick(folder.id, member.userId, null) }
                            )
                            LevelChip(
                                label = stringResource(Res.string.shared_loka_level_read_only),
                                selected = level == FolderAccessLevel.VIEW,
                                enabled = editable,
                                onClick = {
                                    onPick(folder.id, member.userId, FolderAccessLevel.VIEW)
                                }
                            )
                            LevelChip(
                                label = stringResource(Res.string.shared_loka_level_hidden),
                                selected = level == FolderAccessLevel.NONE,
                                enabled = editable,
                                onClick = { onPick(folder.id, member.userId, FolderAccessLevel.NONE) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_dismiss)) }
        }
    )
}

@Composable
private fun LevelChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
internal fun roleLabel(role: LokaRole): StringResource = when (role) {
    LokaRole.OWNER -> Res.string.shared_loka_role_owner
    LokaRole.ADMIN -> Res.string.shared_loka_role_admin
    LokaRole.MEMBER -> Res.string.shared_loka_role_member
    LokaRole.VIEWER -> Res.string.shared_loka_role_viewer
}

@Composable
internal fun permissionLabel(permission: LokaPermission): StringResource = when (permission) {
    LokaPermission.VIEW_FILES -> Res.string.shared_loka_perm_view_files
    LokaPermission.UPLOAD -> Res.string.shared_loka_perm_upload
    LokaPermission.DOWNLOAD -> Res.string.shared_loka_perm_download
    LokaPermission.DELETE -> Res.string.shared_loka_perm_delete
    LokaPermission.INVITE -> Res.string.shared_loka_perm_invite
    LokaPermission.MANAGE_ROLES -> Res.string.shared_loka_perm_manage_roles
    LokaPermission.VIEW_HIDDEN -> Res.string.shared_loka_perm_view_hidden
}
