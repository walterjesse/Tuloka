package app.tuloka.desktop.ui

import app.tuloka.desktop.resources.Res
import app.tuloka.desktop.resources.app_icon
import app.tuloka.desktop.resources.launcher_icon_aurora
import app.tuloka.desktop.resources.launcher_icon_blueprint
import app.tuloka.desktop.resources.launcher_icon_clay
import app.tuloka.desktop.resources.launcher_icon_glass
import app.tuloka.desktop.resources.launcher_icon_gold
import app.tuloka.desktop.resources.launcher_icon_light
import app.tuloka.desktop.resources.launcher_icon_midnight
import app.tuloka.desktop.resources.launcher_icon_neon
import app.tuloka.desktop.resources.launcher_icon_paper
import app.tuloka.desktop.resources.launcher_icon_pixel
import app.tuloka.desktop.resources.launcher_icon_sunset
import app.tuloka.domain.model.LauncherIcon
import org.jetbrains.compose.resources.DrawableResource

val DesktopLauncherIcons: List<LauncherIcon> = LauncherIcon.entries.filter { it != LauncherIcon.MONET }

val LauncherIcon.drawable: DrawableResource
    get() = when (this) {
        LauncherIcon.CLASSIC, LauncherIcon.MONET -> Res.drawable.app_icon
        LauncherIcon.LIGHT -> Res.drawable.launcher_icon_light
        LauncherIcon.MIDNIGHT -> Res.drawable.launcher_icon_midnight
        LauncherIcon.GLASS -> Res.drawable.launcher_icon_glass
        LauncherIcon.CLAY -> Res.drawable.launcher_icon_clay
        LauncherIcon.NEON -> Res.drawable.launcher_icon_neon
        LauncherIcon.BLUEPRINT -> Res.drawable.launcher_icon_blueprint
        LauncherIcon.PAPER -> Res.drawable.launcher_icon_paper
        LauncherIcon.PIXEL -> Res.drawable.launcher_icon_pixel
        LauncherIcon.SUNSET -> Res.drawable.launcher_icon_sunset
        LauncherIcon.AURORA -> Res.drawable.launcher_icon_aurora
        LauncherIcon.GOLD -> Res.drawable.launcher_icon_gold
    }
