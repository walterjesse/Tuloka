package app.tuloka.core.media

import app.tuloka.core.telegram.TelegramFileInfo
import java.io.File

internal val TelegramFileInfo.hasLocalCopy: Boolean
    get() = isDownloadingCompleted && localPath?.let { File(it).isFile } == true
