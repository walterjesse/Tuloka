package app.tuloka.presentation.duplicates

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tuloka.domain.model.DuplicateGroup
import app.tuloka.presentation.common.Formatters
import app.tuloka.presentation.common.add
import app.tuloka.presentation.components.ConfirmDialog
import app.tuloka.presentation.components.EmptyState
import app.tuloka.presentation.components.IconTooltip
import app.tuloka.presentation.components.LoadingState
import app.tuloka.presentation.components.VerticalScrollbar
import app.tuloka.presentation.components.glass.GlassScaffold
import app.tuloka.presentation.components.glass.GlassToolbarItem
import app.tuloka.presentation.components.glass.GlassToolbarTitle
import app.tuloka.presentation.components.liftedTopAppBarColors
import app.tuloka.presentation.components.rememberToolbarLift
import app.tuloka.resources.Res
import app.tuloka.resources.common_back
import app.tuloka.resources.common_confirm_trash_count_title
import app.tuloka.resources.common_move_trash
import app.tuloka.resources.duplicates
import app.tuloka.resources.duplicates_confirm_message
import app.tuloka.resources.duplicates_empty
import app.tuloka.resources.duplicates_empty_hint
import app.tuloka.resources.duplicates_keeps_copy
import app.tuloka.resources.duplicates_summary
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesScreen(
    onBack: () -> Unit,
    viewModel: DuplicatesViewModel = koinViewModel()
) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<DuplicateGroup?>(null) }
    val listState = rememberLazyListState()
    val lifted by rememberToolbarLift(listState)

    pending?.let { group ->
        ConfirmDialog(
            title = stringResource(
                Res.string.common_confirm_trash_count_title,
                group.duplicates.size
            ),
            message = stringResource(Res.string.duplicates_confirm_message),
            confirmLabel = stringResource(Res.string.common_move_trash),
            onConfirm = {
                pending = null
                viewModel.trashCopies(group)
            },
            onDismiss = { pending = null }
        )
    }

    GlassScaffold(
        topBar = {
            TopAppBar(
                colors = liftedTopAppBarColors(lifted),
                title = { GlassToolbarTitle { Text(stringResource(Res.string.duplicates)) } },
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
        val loaded = groups
        when {
            loaded == null -> LoadingState(Modifier.padding(padding))
            loaded.isEmpty() -> EmptyState(
                icon = Icons.Filled.ContentCopy,
                title = stringResource(Res.string.duplicates_empty),
                description = stringResource(Res.string.duplicates_empty_hint),
                modifier = Modifier.padding(padding)
            )
            else -> Box {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = padding.add(horizontal = 16.dp, top = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "summary") {
                        Text(
                            text = stringResource(
                                Res.string.duplicates_summary,
                                loaded.size,
                                Formatters.bytes(loaded.sumOf { it.wastedBytes })
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    items(loaded, key = { it.hash }) { group ->
                        DuplicateCard(group = group, onTrash = { pending = group })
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
    }
}

@Composable
private fun DuplicateCard(group: DuplicateGroup, onTrash: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = group.keep.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(Res.string.duplicates_keeps_copy),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            group.duplicates.forEach { copy ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = copy.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = Formatters.bytes(copy.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onTrash, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                Text(
                    text = stringResource(Res.string.common_move_trash),
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}