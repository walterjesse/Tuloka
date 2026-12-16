package app.tuloka.desktop.window

import java.awt.Rectangle
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowGeometryStoreTest {

    private val file = File.createTempFile("tuloka-window", ".txt").also { it.delete() }
    private val store = WindowGeometryStore(file)
    private val screen = Rectangle(0, 0, 1920, 1080)

    @Test
    fun `a saved window comes back as it was`() {
        store.save(WindowGeometry(x = 120, y = 80, width = 1400, height = 900, maximized = true))

        val loaded = store.load(listOf(screen))

        assertEquals(WindowGeometry(120, 80, 1400, 900, maximized = true), loaded)
    }

    @Test
    fun `nothing saved yet means nothing to restore`() {
        assertNull(store.load(listOf(screen)))
    }

    @Test
    fun `a window left on a removed monitor is forgotten`() {
        store.save(WindowGeometry(x = 4200, y = 300, width = 1200, height = 800))

        assertNull(store.load(listOf(screen)))
    }

    @Test
    fun `a window narrower than the minimum grows back to a usable size`() {
        store.save(WindowGeometry(x = 40, y = 40, width = 200, height = 200))

        val loaded = store.load(listOf(screen))!!

        assertEquals(MIN_WINDOW_WIDTH, loaded.width)
        assertEquals(MIN_WINDOW_HEIGHT, loaded.height)
    }

    @Test
    fun `a window hanging off the right edge keeps a handle on screen`() {
        store.save(WindowGeometry(x = 1900, y = 200, width = 1200, height = 800))

        val loaded = store.load(listOf(screen))!!

        assertTrue("no handle is left on screen", loaded.x + loaded.width > screen.x + 120)
        assertTrue(loaded.visibleOn(listOf(screen)))
    }

    @Test
    fun `garbage in the file is ignored`() {
        file.writeText("x=twelve\ny=80\nwidth=1400\nheight=900\n")

        assertNull(store.load(listOf(screen)))
    }
}