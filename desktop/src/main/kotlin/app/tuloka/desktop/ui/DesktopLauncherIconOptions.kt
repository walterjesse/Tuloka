package app.tuloka.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.tuloka.domain.model.LauncherIcon
import app.tuloka.presentation.platform.LauncherIconOptions
import app.tuloka.resources.Res
import app.tuloka.resources.settings_app_icon_note_desktop
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource

object DesktopLauncherIconOptions : LauncherIconOptions {

    override val icons: List<LauncherIcon> = DesktopLauncherIcons

    override val note: StringResource = Res.string.settings_app_icon_note_desktop

    @Composable
    override fun Preview(icon: LauncherIcon, modifier: Modifier) {
        Image(
            painter = painterResource(icon.drawable),
            contentDescription = null,
            modifier = modifier
        )
    }
}
