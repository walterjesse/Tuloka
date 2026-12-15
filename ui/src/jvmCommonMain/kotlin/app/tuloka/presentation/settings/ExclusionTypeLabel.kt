package app.tuloka.presentation.settings

import androidx.compose.runtime.Composable
import app.tuloka.domain.model.ExclusionType
import app.tuloka.resources.Res
import app.tuloka.resources.exclusions_type_extension
import app.tuloka.resources.exclusions_type_file
import app.tuloka.resources.exclusions_type_folder
import app.tuloka.resources.exclusions_type_hidden
import app.tuloka.resources.exclusions_type_max_size
import app.tuloka.resources.exclusions_type_mime
import app.tuloka.resources.exclusions_type_pattern
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun labelFor(type: ExclusionType): String = when (type) {
    ExclusionType.FILE_PATH -> stringResource(Res.string.exclusions_type_file)
    ExclusionType.FOLDER_PATH -> stringResource(Res.string.exclusions_type_folder)
    ExclusionType.EXTENSION -> stringResource(Res.string.exclusions_type_extension)
    ExclusionType.MIME_TYPE -> stringResource(Res.string.exclusions_type_mime)
    ExclusionType.PATH_PATTERN -> stringResource(Res.string.exclusions_type_pattern)
    ExclusionType.MAX_SIZE -> stringResource(Res.string.exclusions_type_max_size)
    ExclusionType.HIDDEN -> stringResource(Res.string.exclusions_type_hidden)
}
