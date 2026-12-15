package app.tuloka.presentation.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import app.tuloka.domain.model.LauncherIcon
import org.jetbrains.compose.resources.StringResource

interface LauncherIconOptions {

    val icons: List<LauncherIcon>

    val note: StringResource

    @Composable
    fun Preview(icon: LauncherIcon, modifier: Modifier)
}

val LocalLauncherIconOptions = staticCompositionLocalOf<LauncherIconOptions?> { null }
