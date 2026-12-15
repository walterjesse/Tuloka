package app.tuloka.presentation.proxy

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tuloka.domain.model.ProxyServer
import app.tuloka.presentation.common.CollectSnackbarMessages
import app.tuloka.presentation.common.add
import app.tuloka.presentation.components.CollectionShortcuts
import app.tuloka.presentation.components.ConfirmDialog
import app.tuloka.presentation.components.EmptyState
import app.tuloka.presentation.components.IconTooltip
import app.tuloka.presentation.components.VerticalScrollbar
import app.tuloka.presentation.components.glass.GlassScaffold
import app.tuloka.presentation.components.glass.GlassSnackbarHost
import app.tuloka.presentation.components.glass.GlassToolbarItem
import app.tuloka.presentation.components.glass.GlassToolbarTitle
import app.tuloka.presentation.components.keyboardCollection
import app.tuloka.presentation.components.keyboardCollectionItem
import app.tuloka.presentation.components.liftedTopAppBarColors
import app.tuloka.presentation.components.rememberKeyboardCollection
import app.tuloka.presentation.components.rememberToolbarLift
import app.tuloka.presentation.proxy.components.ImportLinkSheet
import app.tuloka.presentation.proxy.components.ProxyCard
import app.tuloka.presentation.proxy.components.ProxyEditorSheet
import app.tuloka.presentation.proxy.components.RoutingCard
import app.tuloka.resources.Res
import app.tuloka.resources.common_back
import app.tuloka.resources.proxy_add
import app.tuloka.resources.proxy_delete_action
import app.tuloka.resources.proxy_delete_message
import app.tuloka.resources.proxy_delete_title
import app.tuloka.resources.proxy_none_saved
import app.tuloka.resources.proxy_none_saved_summary
import app.tuloka.resources.proxy_paste_link
import app.tuloka.resources.proxy_saved
import app.tuloka.resources.proxy_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxyScreen(
    onBack: () -> Unit,
    viewModel: ProxyViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<ProxyServer?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var importOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ProxyServer?>(null) }

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    val listState = rememberLazyListState()
    val lifted by rememberToolbarLift(listState)

    GlassScaffold(
        snackbarHost = { GlassSnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = liftedTopAppBarColors(lifted),
                title = {
                    GlassToolbarTitle { Text(stringResource(Res.string.proxy_title)) }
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
                },
                actions = {
                    GlassToolbarItem {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTooltip(label = stringResource(Res.string.proxy_paste_link)) {
                                IconButton(onClick = { importOpen = true }) {
                                    Icon(
                                        Icons.Filled.ContentPaste,
                                        contentDescription = stringResource(Res.string.proxy_paste_link)
                                    )
                                }
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            IconTooltip(label = stringResource(Res.string.proxy_add)) {
                FloatingActionButton(
                    onClick = {
                        editing = null
                        editorOpen = true
                    }
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(Res.string.proxy_add))
                }
            }
        }
    ) { padding ->
        val proxyStart = 2
        val keyboard = rememberKeyboardCollection(listState) { it >= proxyStart }
        val shortcuts = CollectionShortcuts(
            onDelete = { index -> state.proxies.getOrNull(index - proxyStart)?.let { pendingDelete = it } },
            onBack = onBack
        )
        Box {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .keyboardCollection(keyboard, state.proxies.size, shortcuts),
                contentPadding = padding.add(top = 8.dp, bottom = 96.dp)
            ) {
                item(key = ROUTING_CARD_KEY) {
                    RoutingCard(
                        enabled = state.enabled,
                        hasProxies = state.proxies.isNotEmpty(),
                        onChange = viewModel::setEnabled,
                        modifier = Modifier.animateItem()
                    )
                }
                if (state.loading) {
                    return@LazyColumn
                }
                if (state.proxies.isEmpty()) {
                    item(key = EMPTY_STATE_KEY) {
                        EmptyState(
                            icon = Icons.Outlined.VpnKey,
                            title = stringResource(Res.string.proxy_none_saved),
                            description = stringResource(Res.string.proxy_none_saved_summary),
                            modifier = Modifier
                                .animateItem()
                                .padding(top = 24.dp)
                        )
                    }
                } else {
                    item(key = LIST_HEADER_KEY) {
                        Text(
                            text = stringResource(Res.string.proxy_saved),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .animateItem()
                                .padding(start = 24.dp, top = 24.dp, bottom = 8.dp)
                                .semantics { heading() }
                        )
                    }
                    itemsIndexed(state.proxies, key = { _, it -> it.id }) { index, proxy ->
                        ProxyCard(
                            proxy = proxy,
                            routing = state.enabled,
                            reachability = state.reachability[proxy.id],
                            actionsFocusable = keyboard.current == proxyStart + index,
                            modifier = Modifier
                                .keyboardCollectionItem(keyboard, proxyStart + index, index)
                                .animateItem(),
                            onSelect = { viewModel.select(proxy.id) },
                            onTest = { viewModel.test(proxy) },
                            onEdit = {
                                editing = proxy
                                editorOpen = true
                            },
                            onDelete = { pendingDelete = proxy }
                        )
                    }
                }
            }
            VerticalScrollbar(listState, PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()))
        }
    }

    if (editorOpen) {
        ProxyEditorSheet(
            original = editing,
            onSave = {
                editorOpen = false
                viewModel.save(it)
            },
            onDismiss = { editorOpen = false }
        )
    }

    if (importOpen) {
        ImportLinkSheet(
            onImport = {
                importOpen = false
                viewModel.importLink(it)
            },
            onDismiss = { importOpen = false }
        )
    }

    pendingDelete?.let { proxy ->
        ConfirmDialog(
            title = stringResource(Res.string.proxy_delete_title),
            message = stringResource(Res.string.proxy_delete_message, proxy.label),
            confirmLabel = stringResource(Res.string.proxy_delete_action),
            destructive = true,
            onConfirm = {
                pendingDelete = null
                viewModel.delete(proxy.id)
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

private const val ROUTING_CARD_KEY = "routing"
private const val EMPTY_STATE_KEY = "empty"
private const val LIST_HEADER_KEY = "header"
