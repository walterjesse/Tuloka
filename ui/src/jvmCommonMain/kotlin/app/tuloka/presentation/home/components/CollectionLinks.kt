package app.tuloka.presentation.home.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import app.tuloka.presentation.collection.CollectionType
import app.tuloka.presentation.common.Formatters
import app.tuloka.presentation.common.etaText
import app.tuloka.presentation.common.add
import app.tuloka.presentation.components.GroupedList
import app.tuloka.resources.Res
import app.tuloka.resources.collection_offline_on_device
import app.tuloka.resources.home_active_transfers
import app.tuloka.resources.home_deleted_files_kept_removal
import app.tuloka.resources.home_transfer_history
import app.tuloka.resources.home_transfer_history_subtitle
import app.tuloka.resources.home_transfers_in_progress_eta
import app.tuloka.resources.trash
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CollectionLinks(
    showArchived: Boolean,
    showHidden: Boolean,
    activeTransferCount: Int,
    transferEtaSeconds: Long?,
    offlineBytes: Long,
    onOpenCollection: (CollectionType) -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenTrash: () -> Unit
) {
    GroupedList(horizontalPadding = 0.dp) {
        CollectionType.entries.forEach { collection ->
            val visible = when (collection) {
                CollectionType.ARCHIVED -> showArchived
                CollectionType.HIDDEN -> showHidden
                else -> true
            }
            add(visible = visible) {
                CollectionRow(
                    icon = collection.icon,
                    title = stringResource(collection.titleRes),
                    subtitle = if (
                        collection == CollectionType.AVAILABLE_OFFLINE && offlineBytes > 0
                    ) {
                        stringResource(
                            Res.string.collection_offline_on_device,
                            Formatters.bytes(offlineBytes)
                        )
                    } else {
                        stringResource(collection.subtitleRes)
                    },
                    onClick = { onOpenCollection(collection) }
                )
            }
        }
        add {
            CollectionRow(
                icon = Icons.Filled.SwapVert,
                title = stringResource(Res.string.home_transfer_history),
                subtitle = if (activeTransferCount > 0) {
                    val active = pluralStringResource(
                        Res.plurals.home_active_transfers,
                        activeTransferCount,
                        activeTransferCount
                    )
                    if (transferEtaSeconds != null) {
                        stringResource(
                            Res.string.home_transfers_in_progress_eta,
                            active,
                            etaText(transferEtaSeconds)
                        )
                    } else {
                        active
                    }
                } else {
                    stringResource(Res.string.home_transfer_history_subtitle)
                },
                onClick = onOpenTransfers
            )
        }
        add {
            CollectionRow(
                icon = Icons.Filled.Delete,
                title = stringResource(Res.string.trash),
                subtitle = stringResource(Res.string.home_deleted_files_kept_removal),
                onClick = onOpenTrash
            )
        }
    }
}
