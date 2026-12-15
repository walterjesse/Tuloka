package app.tuloka.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.stringResource
import app.tuloka.resources.Res
import app.tuloka.resources.common_category_apps
import app.tuloka.resources.common_category_archives
import app.tuloka.resources.common_category_audio
import app.tuloka.resources.common_category_books
import app.tuloka.resources.common_category_documents
import app.tuloka.resources.common_category_other
import app.tuloka.resources.common_category_photos
import app.tuloka.resources.common_category_videos
import app.tuloka.domain.model.FileCategory
import app.tuloka.presentation.theme.ChartPalette
import app.tuloka.presentation.theme.harmonizedWithPrimary

@Composable
fun FileCategory.label(): String = stringResource(
    when (this) {
        FileCategory.IMAGE -> Res.string.common_category_photos
        FileCategory.VIDEO -> Res.string.common_category_videos
        FileCategory.AUDIO -> Res.string.common_category_audio
        FileCategory.DOCUMENT -> Res.string.common_category_documents
        FileCategory.BOOK -> Res.string.common_category_books
        FileCategory.ARCHIVE -> Res.string.common_category_archives
        FileCategory.APP -> Res.string.common_category_apps
        FileCategory.OTHER -> Res.string.common_category_other
    }
)

@Composable
fun FileCategory.chartColor(): Color = when (this) {
    FileCategory.IMAGE -> ChartPalette.Blue
    FileCategory.VIDEO -> ChartPalette.Violet
    FileCategory.AUDIO -> ChartPalette.Teal
    FileCategory.DOCUMENT -> ChartPalette.Amber
    FileCategory.BOOK -> ChartPalette.Brown
    FileCategory.ARCHIVE -> ChartPalette.Rose
    FileCategory.APP -> ChartPalette.Green
    FileCategory.OTHER -> ChartPalette.Slate
}.harmonizedWithPrimary()
