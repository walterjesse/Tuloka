package app.tuloka.desktop.window

import app.tuloka.core.common.SafeLog
import java.awt.Rectangle
import java.io.File

internal const val MIN_WINDOW_WIDTH = 480
internal const val MIN_WINDOW_HEIGHT = 600

private const val MIN_VISIBLE_WIDTH = 120
private const val MIN_VISIBLE_HEIGHT = 80

/**
 * The window's own bounds, kept between launches so Tuloka opens where it was left. A maximized
 * window reports the screen bounds, so the floating bounds are what gets stored.
 */
internal data class WindowGeometry(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val maximized: Boolean = false
) {

    /** Enough of the window still lands on a screen that exists; a removed monitor does not count. */
    fun visibleOn(screens: List<Rectangle>): Boolean = screens.any { screen ->
        val overlap = screen.intersection(Rectangle(x, y, width, height))
        overlap.width >= MIN_VISIBLE_WIDTH && overlap.height >= MIN_VISIBLE_HEIGHT
    }

    /** Shrinks and slides the window back into a screen, keeping at least a handle reachable. */
    fun fittedTo(screens: List<Rectangle>): WindowGeometry {
        val screen = screens.firstOrNull { it.contains(x + 1, y + 1) }
            ?: screens.firstOrNull { it.intersects(Rectangle(x, y, width, height)) }
            ?: return this
        val fittedWidth = width.coerceIn(MIN_WINDOW_WIDTH, screen.width)
        val fittedHeight = height.coerceIn(MIN_WINDOW_HEIGHT, screen.height)
        val fittedX = x.coerceIn(
            screen.x,
            (screen.x + screen.width - MIN_VISIBLE_WIDTH).coerceAtLeast(screen.x)
        )
        val fittedY = y.coerceIn(
            screen.y,
            (screen.y + screen.height - MIN_VISIBLE_HEIGHT).coerceAtLeast(screen.y)
        )
        return copy(x = fittedX, y = fittedY, width = fittedWidth, height = fittedHeight)
    }
}

internal class WindowGeometryStore(private val file: File) {

    /** Null when nothing was saved yet or the saved window no longer fits any screen. */
    fun load(screens: List<Rectangle>): WindowGeometry? {
        val text = runCatching { file.readText() }.getOrNull() ?: return null
        val values = text.lineSequence()
            .mapNotNull { line ->
                val split = line.indexOf('=')
                if (split <= 0) null else line.substring(0, split).trim() to line.substring(split + 1).trim()
            }
            .toMap()
        val geometry = WindowGeometry(
            x = values["x"]?.toIntOrNull() ?: return null,
            y = values["y"]?.toIntOrNull() ?: return null,
            width = values["width"]?.toIntOrNull() ?: return null,
            height = values["height"]?.toIntOrNull() ?: return null,
            maximized = values["maximized"]?.toBoolean() ?: false
        )
        if (geometry.width <= 0 || geometry.height <= 0) return null
        if (screens.isEmpty()) return null
        // Fit first: a window hanging over an edge still fits, one left on a removed monitor does not.
        val fitted = geometry.fittedTo(screens)
        return fitted.takeIf { it.visibleOn(screens) }
    }

    fun save(geometry: WindowGeometry) {
        val text = buildString {
            appendLine("x=${geometry.x}")
            appendLine("y=${geometry.y}")
            appendLine("width=${geometry.width}")
            appendLine("height=${geometry.height}")
            appendLine("maximized=${geometry.maximized}")
        }
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(text)
        }.onFailure { SafeLog.w(TAG, "Could not remember the window position", it) }
    }

    private companion object {
        const val TAG = "WindowGeometry"
    }
}