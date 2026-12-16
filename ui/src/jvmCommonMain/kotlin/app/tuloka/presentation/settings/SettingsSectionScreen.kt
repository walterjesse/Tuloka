package app.tuloka.presentation.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tuloka.presentation.common.CollectSnackbarMessages
import app.tuloka.presentation.components.BlockingProgressDialog
import app.tuloka.presentation.components.ConfirmDialog
import app.tuloka.presentation.components.IconTooltip
import app.tuloka.presentation.components.LoadingState
import app.tuloka.presentation.components.VerticalScrollbar
import app.tuloka.presentation.components.glass.GlassScaffold
import app.tuloka.presentation.components.glass.GlassSnackbarHost
import app.tuloka.presentation.components.glass.GlassToolbarItem
import app.tuloka.presentation.components.glass.GlassToolbarTitle
import app.tuloka.presentation.components.liftedTopAppBarColors
import app.tuloka.presentation.components.rememberToolbarLift
import app.tuloka.presentation.platform.LocalDeleteConsentLauncher
import app.tuloka.presentation.platform.LocalFileRevealer
import app.tuloka.presentation.platform.LocalFileSharer
import app.tuloka.presentation.settings.sections.AccountSection
import app.tuloka.presentation.settings.sections.AdvancedSection
import app.tuloka.presentation.settings.sections.AppearanceSection
import app.tuloka.presentation.settings.sections.BackupSection
import app.tuloka.presentation.settings.sections.DropSection
import app.tuloka.presentation.settings.sections.SyncedFolderSection
import app.tuloka.presentation.settings.sections.NotificationsSection
import app.tuloka.presentation.settings.sections.PlaybackSection
import app.tuloka.presentation.settings.sections.SecuritySection
import app.tuloka.presentation.settings.sections.StorageSection
import app.tuloka.resources.Res
import app.tuloka.resources.common_back
import app.tuloka.resources.settings_cached_previews_thumbnails_temporary
import app.tuloka.resources.settings_clear_cache_action
import app.tuloka.resources.settings_clear_cache_title
import app.tuloka.resources.settings_debug_log_reveal_failed
import app.tuloka.resources.settings_files_stay_telegram_channel
import app.tuloka.resources.settings_log
import app.tuloka.resources.settings_log_telegram
import app.tuloka.resources.settings_logging_out
import app.tuloka.resources.settings_share_debug_log
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsSectionScreen(
    section: SettingsSectionType,
    onOpenChannels: () -> Unit,
    onBack: () -> Unit,
    onOpenExclusions: () -> Unit,
    onOpenProxy: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenHealth: () -> Unit,
    onOpenSharedLoka: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmLogout by remember { mutableStateOf(false) }
    var confirmClearCache by remember { mutableStateOf(false) }

    val deleteConsentLauncher = LocalDeleteConsentLauncher.current

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    val fileSharer = LocalFileSharer.current
    val fileRevealer = LocalFileRevealer.current
    val logChooserTitle = stringResource(Res.string.settings_share_debug_log)
    val revealFailed = stringResource(Res.string.settings_debug_log_reveal_failed)
    LaunchedEffect(Unit) {
        viewModel.shareRequests.collect { request ->
            if (fileRevealer == null) {
                fileSharer.share(request.paths, request.mimeType, logChooserTitle)
            } else if (request.paths.none(fileRevealer::reveal)) {
                snackbarHostState.showSnackbar(revealFailed)
            }
        }
    }
    LaunchedEffect(Unit) {
        viewModel.deleteConsentRequests.collect { request ->
            deleteConsentLauncher.launch(request) { granted ->
                if (granted) viewModel.freeUpSpace()
            }
        }
    }

    val scrollState = rememberScrollState()
    val lifted by rememberToolbarLift(scrollState)

    GlassScaffold(
        snackbarHost = { GlassSnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = liftedTopAppBarColors(lifted),
                title = {
                    GlassToolbarTitle { Text(stringResource(section.titleRes)) }
                },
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
            LoadingState(modifier = Modifier.padding(padding))
            return@GlassScaffold
        }
        Box {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                Spacer(Modifier.height(padding.calculateTopPadding() + 8.dp))
                when (section) {
                    SettingsSectionType.ACCOUNT -> AccountSection(
                        onPickChannel = onOpenChannels,
                        state = state,
                        viewModel = viewModel,
                        onLogout = { confirmLogout = true }
                    )

                    SettingsSectionType.BACKUP -> BackupSection(
                        state = state,
                        viewModel = viewModel,
                        onOpenExclusions = onOpenExclusions
                    )

                    SettingsSectionType.STORAGE -> StorageSection(
                        state = state,
                        viewModel = viewModel,
                        onClearCache = { confirmClearCache = true },
                        onOpenDuplicates = onOpenDuplicates,
                        onOpenHealth = onOpenHealth,
                        onOpenSharedLoka = onOpenSharedLoka
                    )

                    SettingsSectionType.PERMISSIONS ->
                        PermissionsSection(viewModel.permissionChecker)

                    SettingsSectionType.SECURITY -> SecuritySection(state, viewModel)
                    SettingsSectionType.APPEARANCE -> AppearanceSection(state, viewModel)
                    SettingsSectionType.PLAYBACK -> PlaybackSection(state, viewModel)
                    SettingsSectionType.NOTIFICATIONS -> NotificationsSection(state, viewModel)
                    SettingsSectionType.DROP -> DropSection(state, viewModel)
                    SettingsSectionType.SYNC_FOLDER -> SyncedFolderSection(state, viewModel)
                    SettingsSectionType.ADVANCED -> AdvancedSection(
                        state = state,
                        viewModel = viewModel,
                        onOpenProxy = onOpenProxy
                    )
                    SettingsSectionType.ABOUT -> AboutSection(state, viewModel)
                }
                Spacer(Modifier.height(24.dp + padding.calculateBottomPadding()))
            }
            VerticalScrollbar(scrollState, PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()))
        }
    }

    val loggingOut by viewModel.loggingOut.collectAsStateWithLifecycle()
    if (loggingOut) BlockingProgressDialog(message = stringResource(Res.string.settings_logging_out))
    if (confirmLogout) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_log_telegram),
            message = stringResource(Res.string.settings_files_stay_telegram_channel),
            confirmLabel = stringResource(Res.string.settings_log),
            destructive = true,
            onConfirm = {
                confirmLogout = false
                viewModel.logout(onLoggedOut)
            },
            onDismiss = { confirmLogout = false }
        )
    }
    if (confirmClearCache) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_clear_cache_title),
            message = stringResource(Res.string.settings_cached_previews_thumbnails_temporary),
            confirmLabel = stringResource(Res.string.settings_clear_cache_action),
            onConfirm = {
                confirmClearCache = false
                viewModel.clearCache()
            },
            onDismiss = { confirmClearCache = false }
        )
    }
}
