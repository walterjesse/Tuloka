package app.tuloka.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.tuloka.presentation.collection.CollectionType
import app.tuloka.presentation.components.skeleton.SkeletonBlock
import app.tuloka.presentation.components.skeleton.rememberShimmerBrush
import app.tuloka.presentation.home.components.CollectionRowSkeleton
import app.tuloka.presentation.home.components.RecentTileSkeleton
import app.tuloka.presentation.home.components.SectionHeaderSkeleton
import app.tuloka.resources.Res
import app.tuloka.resources.common_loading
import org.jetbrains.compose.resources.stringResource

@Composable
fun HomeSkeleton(
    sections: HomeSections,
    showBackupCard: Boolean,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    val loading = stringResource(Res.string.common_loading)
    val linkCount = CollectionType.entries.count { collection ->
        when (collection) {
            CollectionType.ARCHIVED -> sections.showArchived
            CollectionType.HIDDEN -> sections.showHidden
            else -> true
        }
    } + EXTRA_LINKS

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .clearAndSetSemantics { contentDescription = loading },
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        userScrollEnabled = false
    ) {
        if (showBackupCard) {
            item {
                SkeletonBlock(
                    brush = brush,
                    modifier = Modifier.fillMaxWidth().height(BACKUP_CARD_HEIGHT),
                    shape = MaterialTheme.shapes.extraLarge
                )
            }
        }
        if (sections.showRecent) {
            item {
                Column {
                    SectionHeaderSkeleton(brush)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(RECENT_TILES) { RecentTileSkeleton(brush) }
                    }
                }
            }
        }
        item {
            Column {
                SectionHeaderSkeleton(brush)
                Spacer(Modifier.height(8.dp))
                SkeletonBlock(
                    brush = brush,
                    modifier = Modifier.fillMaxWidth().height(STORAGE_CARD_HEIGHT),
                    shape = MaterialTheme.shapes.large
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(linkCount) { CollectionRowSkeleton(brush) }
            }
        }
    }
}

private const val EXTRA_LINKS = 2
private const val RECENT_TILES = 4
private val BACKUP_CARD_HEIGHT = 152.dp
private val STORAGE_CARD_HEIGHT = 200.dp
