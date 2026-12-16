package app.tuloka.presentation.files

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.DriveFolderUpload
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import app.tuloka.domain.model.DriveFolder
import app.tuloka.domain.model.ViewMode
import app.tuloka.presentation.common.AppBackHandler
import app.tuloka.presentation.common.CollectSnackbarMessages
import app.tuloka.presentation.common.add
import app.tuloka.presentation.common.isInitialLoad
import app.tuloka.presentation.common.rememberPosition
import app.tuloka.presentation.common.resolve
import app.tuloka.presentation.components.ActionMenu
import app.tuloka.presentation.components.BlockingProgressDialog
import app.tuloka.presentation.components.BottomBarSnackbarHost
import app.tuloka.presentation.components.ConfirmDialog
import app.tuloka.presentation.components.EmptyState
import app.tuloka.presentation.components.FileInfoSheet
import app.tuloka.presentation.components.FocusRingHost
import app.tuloka.presentation.components.FolderIconDialog
import app.tuloka.presentation.components.FolderInfoSheet
import app.tuloka.presentation.components.IconTooltip
import app.tuloka.presentation.components.MenuAction
import app.tuloka.presentation.components.PointerMenu
import app.tuloka.presentation.components.RefreshAction
import app.tuloka.presentation.components.RefreshableContent
import app.tuloka.presentation.components.RenameDialog
import app.tuloka.presentation.components.SortMenu
import app.tuloka.presentation.components.WheelScrollTarget
import app.tuloka.presentation.components.glass.GlassAlertDialog
import app.tuloka.presentation.components.glass.GlassScaffold
import app.tuloka.presentation.components.glass.GlassToolbarItem
import app.tuloka.presentation.components.glass.GlassToolbarTitle
import app.tuloka.presentation.components.glass.rememberScaffoldBackdrop
import app.tuloka.presentation.components.liftedTopAppBarColors
import app.tuloka.presentation.components.rememberToolbarLift
import app.tuloka.presentation.components.skeleton.CollectionSkeleton
import app.tuloka.presentation.files.components.Breadcrumbs
import app.tuloka.presentation.files.components.FilesContent
import app.tuloka.presentation.files.fab.FilesFabBinding
import app.tuloka.presentation.files.fab.LocalFilesFab
import app.tuloka.presentation.navigation.FabBottomBarInset
import app.tuloka.presentation.navigation.LocalBottomBarInset
import app.tuloka.presentation.platform.FileDropArea
import app.tuloka.presentation.platform.LocalDeleteConsentLauncher
import app.tuloka.presentation.platform.LocalFileRevealer
import app.tuloka.presentation.platform.LocalFileSharer
import app.tuloka.presentation.platform.LocalFolderPicker
import app.tuloka.presentation.platform.LocalMultiFilePicker
import app.tuloka.presentation.platform.LocalPlatformCapabilities
import app.tuloka.presentation.platform.PickResult
import app.tuloka.presentation.preview.PreviewSequence
import app.tuloka.resources.Res
import app.tuloka.resources.common_actions
import app.tuloka.resources.common_add_favorites
import app.tuloka.resources.common_back
import app.tuloka.resources.common_cancel
import app.tuloka.resources.common_clear_selection
import app.tuloka.resources.common_confirm_trash_count_title
import app.tuloka.resources.common_create
import app.tuloka.resources.common_deselect_all
import app.tuloka.resources.common_download
import app.tuloka.resources.common_free_space
import app.tuloka.resources.common_make_available_offline
import app.tuloka.resources.common_move_trash
import app.tuloka.resources.common_organize
import app.tuloka.resources.common_remove_from_offline
import app.tuloka.resources.common_rename
import app.tuloka.resources.common_restore_trash_emptied
import app.tuloka.resources.common_select_all
import app.tuloka.resources.common_selection_count
import app.tuloka.resources.common_share
import app.tuloka.resources.files_send_to_drop
import app.tuloka.resources.common_storage_actions
import app.tuloka.resources.common_upload
import app.tuloka.resources.files
import app.tuloka.resources.files_add_files
import app.tuloka.resources.files_add_folder
import app.tuloka.resources.files_archive
import app.tuloka.resources.files_back_import_appear
import app.tuloka.resources.files_change_icon
import app.tuloka.resources.files_copy
import app.tuloka.resources.files_copy_here
import app.tuloka.resources.files_copy_to
import app.tuloka.resources.files_cut
import app.tuloka.resources.files_delete_local
import app.tuloka.resources.files_delete_local_copies
import app.tuloka.resources.files_file_exists_message
import app.tuloka.resources.files_file_keep_both
import app.tuloka.resources.files_file_replace
import app.tuloka.resources.files_file_skip
import app.tuloka.resources.files_files_exist_message
import app.tuloka.resources.files_files_exist_title
import app.tuloka.resources.files_folder_exists_message
import app.tuloka.resources.files_folder_exists_title
import app.tuloka.resources.files_folder_keep_both
import app.tuloka.resources.files_folder_merge
import app.tuloka.resources.files_folders_exist_message
import app.tuloka.resources.files_folders_exist_title
import app.tuloka.resources.files_hide
import app.tuloka.resources.files_move
import app.tuloka.resources.files_move_here
import app.tuloka.resources.files_move_to
import app.tuloka.resources.files_new_folder
import app.tuloka.resources.files_nothing_here_yet
import app.tuloka.resources.files_only_files_verified_telegram
import app.tuloka.resources.files_paste
import app.tuloka.resources.files_rename_file
import app.tuloka.resources.files_rename_folder
import app.tuloka.resources.files_search
import app.tuloka.resources.files_share_destination_confirm
import app.tuloka.resources.files_share_destination_title
import app.tuloka.resources.files_show_in_file_manager
import app.tuloka.resources.files_sort
import app.tuloka.resources.info_details
import app.tuloka.resources.note_edit_action
import app.tuloka.resources.note_new
import app.tuloka.resources.preview_remove_favorites
import app.tuloka.resources.preview_share_chooser_title
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
    ExperimentalComposeUiApi::class
)
@Composable
fun FilesScreen(
    focusFileId: String? = null,
    onOpenFolder: (String) -> Unit,
    onOpenCrumb: (String?) -> Unit,
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenSearch: (String?) -> Unit,
    onNewNote: (String?) -> Unit,
    onEditNote: (String, String) -> Unit,
    onBack: (() -> Unit)?,
    onReplaceFolder: (String) -> Unit,
    viewModel: FilesViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val renameTarget by viewModel.renameTarget.collectAsStateWithLifecycle()
    val files = viewModel.pagedFiles.collectAsLazyPagingItems()
    val infoTarget by viewModel.infoTarget.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val allSelected by viewModel.allSelected.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateFolder by remember { mutableStateOf(false) }
    var confirmDeleteLocal by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMovePicker by remember { mutableStateOf(false) }
    var showCopyPicker by remember { mutableStateOf(false) }
    var iconTarget by remember { mutableStateOf<DriveFolder?>(null) }
    var showSelectionOverflow by remember { mutableStateOf(false) }
    var confirmTrash by remember { mutableStateOf(false) }
    val uploadPicker = LocalMultiFilePicker.current
    val onPickUploads = {
        uploadPicker.pick { references ->
            if (references.isNotEmpty()) viewModel.importAndUpload(references)
        }
    }
    val folderUploadPicker = LocalFolderPicker.current
    val onPickUploadFolder = {
        folderUploadPicker.pick { result ->
            if (result is PickResult.Picked) viewModel.importAndUpload(listOf(result.path))
        }
    }

    val deleteConsentLauncher = LocalDeleteConsentLauncher.current

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(state.folderGone) {
        if (!state.folderGone) return@LaunchedEffect
        val survivor = viewModel.onFolderGone()
        lifecycleOwner.lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        if (survivor != null) onReplaceFolder(survivor) else onBack?.invoke()
    }
    LaunchedEffect(Unit) {
        viewModel.deleteConsentRequests.collect { request ->
            deleteConsentLauncher.launch(request) { granted ->
                if (granted) viewModel.retryLocalCopyRemoval()
            }
        }
    }

    val working by viewModel.working.collectAsStateWithLifecycle()
    working?.let { BlockingProgressDialog(message = it.resolve()) }
    val canUpload by viewModel.canUpload.collectAsStateWithLifecycle()
    val canDownload by viewModel.canDownload.collectAsStateWithLifecycle()
    val canTrash by viewModel.canTrash.collectAsStateWithLifecycle()

    AppBackHandler(enabled = state.selectionMode) { viewModel.clearSelection() }
    val clickSelected by viewModel.clickSelection.collectAsStateWithLifecycle()
    val plainClick = LocalPlatformCapabilities.current.usesPointerSelection && clickSelected

    val selectionActions = if (state.selectionMode) {
        val fileRevealer = LocalFileRevealer.current
        val revealPath = state.capabilities.soleLocalPath
            ?.takeIf { path -> remember(path) { File(path).exists() } }
        val editableNote = state.capabilities.canEditNote &&
                state.selectionCount == 1 &&
                state.folderSelection.isEmpty()
        val filesOnly = !state.folderInSelection

        val organize = buildList {
            add(
                MenuAction(
                    label = stringResource(
                        if (state.allSelectedFavorite) {
                            Res.string.preview_remove_favorites
                        } else {
                            Res.string.common_add_favorites
                        }
                    ),
                    icon = if (state.allSelectedFavorite) {
                        Icons.Filled.Star
                    } else {
                        Icons.Filled.StarOutline
                    }
                ) { viewModel.favoriteSelected(!state.allSelectedFavorite) }
            )
            add(
                MenuAction(
                    label = stringResource(
                        if (state.allSelectedAvailableOffline) {
                            Res.string.common_remove_from_offline
                        } else {
                            Res.string.common_make_available_offline
                        }
                    ),
                    icon = Icons.Filled.OfflinePin
                ) { viewModel.setSelectedAvailableOffline(!state.allSelectedAvailableOffline) }
            )
            add(
                MenuAction(
                    label = stringResource(Res.string.files_hide),
                    icon = Icons.Filled.VisibilityOff
                ) { viewModel.hideSelected(true) }
            )
            add(
                MenuAction(
                    label = stringResource(Res.string.files_archive),
                    icon = Icons.Filled.Archive
                ) { viewModel.archiveSelected(true) }
            )
        }

        val storage = buildList {
            if (canDownload && (state.folderInSelection || state.capabilities.canDownload)) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_download),
                        icon = Icons.Filled.Download
                    ) { viewModel.downloadSelected() }
                )
            }
            if (canUpload && filesOnly && state.capabilities.canUpload) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_upload),
                        icon = Icons.Filled.Upload
                    ) { viewModel.uploadSelected() }
                )
            }
            if (filesOnly && state.capabilities.canFreeUpSpace) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_free_space),
                        icon = Icons.Filled.CleaningServices
                    ) { confirmDeleteLocal = true }
                )
            }
            if (fileRevealer != null && revealPath != null) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.files_show_in_file_manager),
                        icon = Icons.Filled.FolderOpen
                    ) { fileRevealer.reveal(revealPath) }
                )
            }
        }

        val actions = buildList {
            if (filesOnly) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.files_send_to_drop),
                        icon = Icons.Filled.Devices
                    ) { viewModel.sendSelectedToDrop() }
                )
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_share),
                        icon = Icons.Filled.Share
                    ) { viewModel.shareSelected() }
                )
            }
            if (state.selectionCount == 1) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_rename),
                        icon = Icons.Filled.DriveFileRenameOutline
                    ) { viewModel.requestRenameSelected() }
                )
            }
            val soleFolder = state.folderSelection.singleOrNull()
                ?.takeIf { state.selectionCount == 1 }
                ?.let { id -> state.folders.firstOrNull { it.id == id } }
            if (soleFolder != null) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.files_change_icon),
                        icon = Icons.Filled.Palette
                    ) { iconTarget = soleFolder }
                )
            }
            if (filesOnly) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.files_copy),
                        icon = Icons.Filled.ContentCopy
                    ) { showCopyPicker = true }
                )
            }
            if (storage.isNotEmpty()) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_storage_actions),
                        icon = Icons.Filled.Storage,
                        children = storage
                    )
                )
            }
            add(
                MenuAction(
                    label = stringResource(Res.string.common_organize),
                    icon = Icons.Filled.Tune,
                    children = organize
                )
            )
            if (editableNote) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.note_edit_action),
                        icon = Icons.Filled.EditNote
                    ) { viewModel.editSelectedNote() }
                )
            }
            if (state.selectionCount == 1) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.info_details),
                        icon = Icons.Outlined.Info
                    ) { viewModel.showInfoForSelection() }
                )
            }
            if (canTrash) {
                add(
                    MenuAction(
                        label = stringResource(Res.string.common_move_trash),
                        icon = Icons.Filled.DeleteOutline
                    ) { confirmTrash = true }
                )
            }
        }
        actions
    } else {
        emptyList()
    }
    var contextMenuAt by remember { mutableStateOf<Offset?>(null) }
    var backgroundMenuAt by remember { mutableStateOf<Offset?>(null) }
    var screenOrigin by remember { mutableStateOf(Offset.Zero) }
    var contextCreatedSelection by remember { mutableStateOf(false) }
    val canPaste by viewModel.canPaste.collectAsStateWithLifecycle()
    val pasteAction = MenuAction(
        label = stringResource(Res.string.files_paste),
        icon = Icons.Filled.ContentPaste
    ) { viewModel.paste() }
    val cutAction = MenuAction(
        label = stringResource(Res.string.files_cut),
        icon = Icons.Filled.ContentCut
    ) { viewModel.cutSelected() }
    val backgroundActions = listOfNotNull(
        pasteAction.takeIf { canPaste },
        MenuAction(
            label = stringResource(Res.string.files_new_folder),
            icon = Icons.Filled.CreateNewFolder
        ) { showCreateFolder = true }.takeIf { canUpload },
        MenuAction(
            label = stringResource(Res.string.files_add_files),
            icon = Icons.Filled.Upload
        ) { onPickUploads() }.takeIf { canUpload },
        MenuAction(
            label = stringResource(Res.string.files_add_folder),
            icon = Icons.Filled.DriveFolderUpload
        ) { onPickUploadFolder() }.takeIf { canUpload },
        MenuAction(
            label = stringResource(Res.string.note_new),
            icon = Icons.Filled.EditNote
        ) { onNewNote(state.folderId) }.takeIf { canUpload }
    )

    val gridState = rememberLazyGridState()
    gridState.rememberPosition(viewModel.listPosition, state.folders.size + files.itemCount)
    WheelScrollTarget(gridState)
    var fabVisible by remember { mutableStateOf(true) }
    val listScrolls by remember {
        derivedStateOf { gridState.canScrollForward || gridState.canScrollBackward }
    }
    LaunchedEffect(listScrolls) { if (!listScrolls) fabVisible = true }
    val fabScrollConnection = remember {
        object : NestedScrollConnection {
            @Suppress("SameReturnValue")
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!listScrolls) return Offset.Zero
                when {
                    available.y < -FAB_SCROLL_THRESHOLD -> fabVisible = false
                    available.y > FAB_SCROLL_THRESHOLD -> fabVisible = true
                }
                return Offset.Zero
            }
        }
    }
    val lifted by rememberToolbarLift(gridState)

    var highlightedFileId by remember(focusFileId) { mutableStateOf<String?>(null) }
    LaunchedEffect(focusFileId) {
        val target = focusFileId ?: return@LaunchedEffect
        // The effect starts before paging has anything, so wait for the first
        // page rather than giving up on an empty list.
        snapshotFlow { files.itemCount to files.loadState.refresh }
            .first { (count, refresh) -> count > 0 && refresh !is LoadState.Loading }

        var start = 0
        var rounds = 0
        while (start < files.itemCount && rounds++ < FOCUS_PAGE_LIMIT) {
            val end = minOf(start + FOCUS_WINDOW, files.itemCount)
            val missing = (start until end).firstOrNull { files.peek(it) == null }
            if (missing != null) {
                files[missing]
                withTimeoutOrNull(FOCUS_PAGE_WAIT_MS.milliseconds) {
                    snapshotFlow { files.peek(missing) }.first { it != null }
                } ?: return@LaunchedEffect
            }
            val index = (start until end).firstOrNull { files.peek(it)?.id == target }
            if (index != null) {
                gridState.animateScrollToItem(state.folders.size + index)
                highlightedFileId = target
                delay(FOCUS_HIGHLIGHT_MS.milliseconds)
                highlightedFileId = null
                return@LaunchedEffect
            }
            start = end
        }
    }

    val density = LocalDensity.current
    var snackbarHeight by remember { mutableStateOf(0.dp) }
    val fabBinding = remember { FilesFabBinding() }
    val filesFab = LocalFilesFab.current
    val barLift by rememberUpdatedState(
        if (LocalBottomBarInset.current > 0.dp) FabBottomBarInset else 0.dp
    )
    val selectionHidesFab by rememberUpdatedState(state.selectionMode && !plainClick)
    LaunchedEffect(fabBinding) {
        snapshotFlow { fabVisible && !selectionHidesFab }.collect { fabBinding.visible = it }
    }
    LaunchedEffect(fabBinding) {
        snapshotFlow { snackbarHeight + barLift }.collect { fabBinding.lift = it }
    }
    SideEffect {
        fabBinding.visible = fabVisible && !selectionHidesFab
        fabBinding.lift = snackbarHeight + barLift
        fabBinding.onAddFiles = onPickUploads
        fabBinding.onAddFolder = onPickUploadFolder
        fabBinding.onNewNote = { onNewNote(state.folderId) }
        fabBinding.canAddFiles = canUpload
        fabBinding.canAddFolder = canUpload
    }
    DisposableEffect(filesFab, fabBinding) {
        filesFab.claim(fabBinding)
        onDispose { filesFab.release(fabBinding) }
    }
    val scaffoldBackdrop = rememberScaffoldBackdrop()

    FileDropArea(onDropped = { references -> viewModel.importAndUpload(references) }) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { screenOrigin = it.positionInRoot() }
        ) {
            PointerMenu(
                at = contextMenuAt?.minus(screenOrigin),
                actions = listOf(cutAction) + selectionActions,
                onDismiss = { acted ->
                    contextMenuAt = null
                    if (!acted && contextCreatedSelection) viewModel.clearSelection()
                }
            )
            PointerMenu(
                at = backgroundMenuAt?.minus(screenOrigin),
                actions = backgroundActions,
                onDismiss = { backgroundMenuAt = null }
            )
            GlassScaffold(
                backdrop = scaffoldBackdrop,
                snackbarHost = {},
                topBar = {
                    Column {
                        if (state.selectionMode && !plainClick) {
                            TopAppBar(
                                colors = liftedTopAppBarColors(lifted),
                                title = {
                                    GlassToolbarTitle {
                                        Text(
                                            text = stringResource(
                                                Res.string.common_selection_count,
                                                state.selectionCount
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                navigationIcon = {
                                    GlassToolbarItem {
                                        IconTooltip(label = stringResource(Res.string.common_clear_selection)) {
                                            IconButton(onClick = viewModel::clearSelection) {
                                                Icon(
                                                    Icons.Filled.Close,
                                                    contentDescription = stringResource(Res.string.common_clear_selection)
                                                )
                                            }
                                        }
                                    }
                                },
                                actions = {
                                    GlassToolbarItem {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            val selectAllLabel = if (allSelected) {
                                                stringResource(Res.string.common_deselect_all)
                                            } else {
                                                stringResource(Res.string.common_select_all)
                                            }
                                            IconTooltip(label = selectAllLabel) {
                                                IconButton(
                                                    onClick = {
                                                        if (allSelected) viewModel.clearSelection() else viewModel.selectAll()
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = if (allSelected) {
                                                            Icons.Filled.Deselect
                                                        } else {
                                                            Icons.Filled.SelectAll
                                                        },
                                                        contentDescription = selectAllLabel
                                                    )
                                                }
                                            }
                                            IconTooltip(label = stringResource(Res.string.files_move)) {
                                                IconButton(onClick = { showMovePicker = true }) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.DriveFileMove,
                                                        contentDescription = stringResource(Res.string.files_move)
                                                    )
                                                }
                                            }
                                            Box {
                                                IconTooltip(label = stringResource(Res.string.common_actions)) {
                                                    IconButton(onClick = { showSelectionOverflow = true }) {
                                                        Icon(
                                                            Icons.Filled.MoreVert,
                                                            contentDescription = stringResource(Res.string.common_actions)
                                                        )
                                                    }
                                                }
                                                ActionMenu(
                                                    expanded = showSelectionOverflow,
                                                    onDismissRequest = { showSelectionOverflow = false },
                                                    actions = selectionActions
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                        } else {
                            TopAppBar(
                                colors = liftedTopAppBarColors(lifted),
                                title = {
                                    GlassToolbarTitle { Text(stringResource(Res.string.files)) }
                                },
                                navigationIcon = {
                                    onBack?.let {
                                        GlassToolbarItem {
                                            IconTooltip(label = stringResource(Res.string.common_back)) {
                                                IconButton(onClick = it) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = stringResource(Res.string.common_back)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                },
                                actions = {
                                    GlassToolbarItem {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RefreshAction(
                                                refreshing = refreshing,
                                                onRefresh = viewModel::refresh
                                            )
                                            IconTooltip(label = stringResource(Res.string.files_search)) {
                                                IconButton(onClick = { onOpenSearch(state.folderId) }) {
                                                    Icon(
                                                        Icons.Filled.Search,
                                                        contentDescription = stringResource(Res.string.files_search)
                                                    )
                                                }
                                            }
                                            IconTooltip(label = stringResource(Res.string.files_new_folder)) {
                                                IconButton(onClick = { showCreateFolder = true }) {
                                                    Icon(
                                                        Icons.Filled.CreateNewFolder,
                                                        contentDescription = stringResource(Res.string.files_new_folder)
                                                    )
                                                }
                                            }
                                            Box {
                                                IconTooltip(label = stringResource(Res.string.files_sort)) {
                                                    IconButton(onClick = { showSortMenu = true }) {
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.Sort,
                                                            contentDescription = stringResource(Res.string.files_sort)
                                                        )
                                                    }
                                                }
                                                SortMenu(
                                                    expanded = showSortMenu,
                                                    current = state.sortField,
                                                    direction = state.sortDirection,
                                                    onDismiss = { showSortMenu = false },
                                                    onSelect = { field, direction ->
                                                        showSortMenu = false
                                                        viewModel.setSort(field, direction)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                        }
                        if (state.breadcrumbs.size > 1) {
                            Breadcrumbs(
                                crumbs = state.breadcrumbs,
                                onOpen = onOpenCrumb
                            )
                        }
                    }
                }
            ) { padding ->
                var everLoaded by remember(state.folderId) { mutableStateOf(false) }
                val loadingNow = !state.loaded || files.isInitialLoad
                LaunchedEffect(loadingNow) {
                    if (!loadingNow) everLoaded = true
                }
                val isLoading = loadingNow && !everLoaded
                val isEmpty = files.itemCount == 0 && state.folders.isEmpty() && !loadingNow
                val contentTop = padding.calculateTopPadding()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(fabScrollConnection)
                ) {
                    RefreshableContent(
                        isRefreshing = refreshing,
                        onRefresh = viewModel::refresh,
                        modifier = Modifier.fillMaxSize(),
                        indicatorPadding = PaddingValues(top = contentTop)
                    ) {
                        if (isLoading) {
                            CollectionSkeleton(
                                columns = if (state.viewMode == ViewMode.GRID) state.gridSize else 1,
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 12.dp + contentTop,
                                    bottom = 100.dp + padding.calculateBottomPadding() +
                                            LocalBottomBarInset.current
                                ),
                                horizontalSpacing = 10.dp,
                                verticalSpacing = 10.dp
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize()) {
                                FilesContent(
                                    onContextMenu = { at, created ->
                                        contextMenuAt = at
                                        contextCreatedSelection = created
                                    },
                                    onBackgroundMenu = { backgroundMenuAt = it },
                                    highlightedFileId = highlightedFileId,
                                    gridState = gridState,
                                    state = state,
                                    files = files,
                                    padding = PaddingValues(
                                        top = contentTop,
                                        bottom = padding.calculateBottomPadding() +
                                                LocalBottomBarInset.current
                                    ),
                                    onOpenFolder = onOpenFolder,
                                    onOpenFile = onOpenFile,
                                    onRequestTrash = { confirmTrash = true },
                                    onBack = onBack,
                                    viewModel = viewModel
                                )
                                if (isEmpty) {
                                    EmptyState(
                                        icon = Icons.Outlined.FolderOff,
                                        title = stringResource(Res.string.files_nothing_here_yet),
                                        description = if (state.folderId == null) {
                                            stringResource(Res.string.files_back_import_appear)
                                        } else {
                                            null
                                        },
                                        modifier = Modifier.padding(top = contentTop),
                                        actionLabel =
                                            stringResource(Res.string.files_add_files)
                                                .takeIf { canUpload },
                                        onAction = onPickUploads.takeIf { canUpload }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                BottomBarSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.onSizeChanged { size ->
                        snackbarHeight = with(density) { size.height.toDp() }
                    },
                    backdrop = scaffoldBackdrop
                )
            }
        }
    }

    val folderConflict by viewModel.folderConflict.collectAsStateWithLifecycle()
    folderConflict?.takeIf { it.names.size > 1 }?.let { conflict ->
        ConflictChoiceDialog(
            title = stringResource(Res.string.files_folders_exist_title),
            message = stringResource(Res.string.files_folders_exist_message),
            names = conflict.names,
            options = listOf(
                FolderConflictChoice.MERGE to stringResource(Res.string.files_folder_merge),
                FolderConflictChoice.KEEP_BOTH to stringResource(Res.string.files_folder_keep_both),
                FolderConflictChoice.SKIP to stringResource(Res.string.files_file_skip)
            ),
            initial = FolderConflictChoice.MERGE,
            onConfirm = viewModel::resolveFolderConflicts,
            onDismiss = viewModel::cancelFolderImport
        )
    }
    folderConflict?.takeIf { it.names.size == 1 }?.let { conflict ->
        val single = conflict.names.singleOrNull()
        GlassAlertDialog(
            onDismissRequest = viewModel::cancelFolderImport,
            title = {
                Text(
                    if (single != null) {
                        stringResource(Res.string.files_folder_exists_title, single)
                    } else {
                        stringResource(Res.string.files_folders_exist_title)
                    }
                )
            },
            text = {
                FocusRingHost {
                    Text(
                        if (single != null) {
                            stringResource(
                                Res.string.files_folder_exists_message,
                                conflict.renamed.getValue(single)
                            )
                        } else {
                            stringResource(Res.string.files_folders_exist_message)
                        }
                    )
                }
            },
            confirmButton = {
                FocusRingHost {
                    Button(
                        onClick = viewModel::mergeIntoExistingFolders,
                        shapes = ButtonDefaults.shapes()
                    ) { Text(stringResource(Res.string.files_folder_merge)) }
                }
            },
            dismissButton = {
                FocusRingHost {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = viewModel::cancelFolderImport,
                            shapes = ButtonDefaults.shapes()
                        ) { Text(stringResource(Res.string.common_cancel)) }
                        OutlinedButton(
                            onClick = viewModel::keepBothFolders,
                            shapes = ButtonDefaults.shapes()
                        ) { Text(stringResource(Res.string.files_folder_keep_both)) }
                    }
                }
            }
        )
    }

    val fileConflict by viewModel.fileConflict.collectAsStateWithLifecycle()
    fileConflict?.takeIf { it.pending.size > 1 }?.let { conflict ->
        ConflictChoiceDialog(
            title = stringResource(Res.string.files_files_exist_title),
            message = stringResource(Res.string.files_files_exist_message),
            names = conflict.pending.map { it.file.name },
            options = listOf(
                FileConflictChoice.REPLACE to stringResource(Res.string.files_file_replace),
                FileConflictChoice.KEEP_BOTH to stringResource(Res.string.files_file_keep_both),
                FileConflictChoice.SKIP to stringResource(Res.string.files_file_skip)
            ),
            initial = FileConflictChoice.KEEP_BOTH,
            onConfirm = viewModel::resolveFileConflicts,
            onDismiss = viewModel::cancelFileImport
        )
    }
    fileConflict?.takeIf { it.pending.size == 1 }?.let { conflict ->
        val single = conflict.pending.singleOrNull()
        GlassAlertDialog(
            onDismissRequest = viewModel::cancelFileImport,
            title = {
                Text(
                    if (single != null) {
                        stringResource(Res.string.files_folder_exists_title, single.file.name)
                    } else {
                        stringResource(Res.string.files_files_exist_title)
                    }
                )
            },
            text = {
                FocusRingHost {
                    Text(
                        stringResource(
                            if (single != null) {
                                Res.string.files_file_exists_message
                            } else {
                                Res.string.files_files_exist_message
                            }
                        )
                    )
                }
            },
            confirmButton = {
                FocusRingHost {
                    Button(
                        onClick = viewModel::replaceExistingFiles,
                        shapes = ButtonDefaults.shapes()
                    ) { Text(stringResource(Res.string.files_file_replace)) }
                }
            },
            dismissButton = {
                FocusRingHost {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = viewModel::cancelFileImport,
                            shapes = ButtonDefaults.shapes()
                        ) { Text(stringResource(Res.string.common_cancel)) }
                        OutlinedButton(
                            onClick = viewModel::keepBothFiles,
                            shapes = ButtonDefaults.shapes()
                        ) { Text(stringResource(Res.string.files_file_keep_both)) }
                    }
                }
            }
        )
    }

    if (showMovePicker || showCopyPicker) {
        val moving = showMovePicker
        FolderPickerHost(
            title = stringResource(
                if (moving) Res.string.files_move_to else Res.string.files_copy_to
            ),
            confirmLabel = stringResource(
                if (moving) Res.string.files_move_here else Res.string.files_copy_here
            ),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            excludedFolderIds = state.folderSelection,
            onConfirm = { target ->
                showMovePicker = false
                showCopyPicker = false
                if (moving) viewModel.moveSelected(target) else viewModel.copySelected(target)
            },
            onDismiss = {
                showMovePicker = false
                showCopyPicker = false
            }
        )
    }
    iconTarget?.let { target ->
        FolderIconDialog(
            current = target.icon,
            onSave = { icon ->
                iconTarget = null
                viewModel.setFolderIcon(target.id, icon)
            },
            onDismiss = { iconTarget = null }
        )
    }
    if (showCreateFolder) {
        RenameDialog(
            title = stringResource(Res.string.files_new_folder),
            initialValue = "",
            confirmLabel = stringResource(Res.string.common_create),
            onConfirm = {
                showCreateFolder = false
                viewModel.createFolder(it)
            },
            onDismiss = { showCreateFolder = false }
        )
    }
    renameTarget?.let { target ->
        RenameDialog(
            title = if (target.isFolder) stringResource(Res.string.files_rename_folder) else stringResource(
                Res.string.files_rename_file
            ),
            initialValue = target.name,
            confirmLabel = stringResource(Res.string.common_rename),
            onConfirm = viewModel::confirmRename,
            onDismiss = viewModel::dismissRename
        )
    }
    if (confirmTrash) {
        ConfirmDialog(
            title = stringResource(
                Res.string.common_confirm_trash_count_title,
                state.selectionCount
            ),
            message = stringResource(Res.string.common_restore_trash_emptied),
            confirmLabel = stringResource(Res.string.common_move_trash),
            destructive = true,
            onConfirm = {
                confirmTrash = false
                viewModel.trashSelected()
            },
            onDismiss = { confirmTrash = false }
        )
    }
    if (confirmDeleteLocal) {
        ConfirmDialog(
            title = stringResource(Res.string.files_delete_local_copies),
            message = stringResource(Res.string.files_only_files_verified_telegram),
            confirmLabel = stringResource(Res.string.files_delete_local),
            destructive = true,
            onConfirm = {
                confirmDeleteLocal = false
                viewModel.deleteLocalCopies()
            },
            onDismiss = { confirmDeleteLocal = false }
        )
    }
    LaunchedEffect(Unit) {
        viewModel.editRequests.collect { request ->
            onEditNote(request.fileId, request.title)
        }
    }

    val fileSharer = LocalFileSharer.current
    val shareChooserTitle = stringResource(Res.string.preview_share_chooser_title)
    LaunchedEffect(Unit) {
        viewModel.shareRequests.collect { request ->
            fileSharer.share(request.paths, request.mimeType, shareChooserTitle)
        }
    }

    val sharedUris by viewModel.sharedUris.collectAsStateWithLifecycle()
    if (sharedUris.isNotEmpty()) {
        FolderPickerHost(
            title = stringResource(Res.string.files_share_destination_title),
            confirmLabel = stringResource(Res.string.files_share_destination_confirm),
            loadChildren = viewModel::childFolders,
            createFolder = viewModel::createFolderIn,
            onConfirm = { target -> viewModel.acceptShare(sharedUris, target) },
            onDismiss = viewModel::dismissShare
        )
    }

    val folderInfoTarget by viewModel.folderInfoTarget.collectAsStateWithLifecycle()
    folderInfoTarget?.let { folder ->
        FolderInfoSheet(folder = folder, onDismiss = viewModel::dismissFolderInfo)
    }

    infoTarget?.let { info ->
        FileInfoSheet(
            file = info.file,
            onDismiss = viewModel::dismissInfo,
            folderPath = info.folderPath
        )
    }
}

private const val FAB_SCROLL_THRESHOLD = 6f

private const val FOCUS_PAGE_LIMIT = 15
private const val FOCUS_WINDOW = 60
private const val FOCUS_PAGE_WAIT_MS = 5_000L
private const val FOCUS_HIGHLIGHT_MS = 1_800L
