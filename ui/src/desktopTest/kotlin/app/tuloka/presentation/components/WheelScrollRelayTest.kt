package app.tuloka.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The wheel has to work beside a centred list, not only over it, and never twice over it. */
@OptIn(ExperimentalTestApi::class)
class WheelScrollRelayTest {

    @get:Rule
    val rule = createComposeRule()

    private val targets = WheelScrollTargets()
    private val state = LazyListState()

    private fun showPage() {
        rule.setContent {
            CompositionLocalProvider(LocalWheelScrollTargets provides targets) {
                Box(
                    Modifier
                        .size(600.dp, 400.dp)
                        .testTag(PAGE)
                        .wheelScrollRelay(targets)
                ) {
                    LazyColumn(
                        state = state,
                        modifier = Modifier
                            .width(200.dp)
                            .fillMaxHeight()
                            .testTag(LIST)
                    ) {
                        items(ROW_COUNT) { index -> Text("Row $index", Modifier.height(60.dp)) }
                    }
                    WheelScrollTarget(state)
                }
            }
        }
    }

    @Test
    fun `the wheel scrolls a list from the margin beside it`() {
        showPage()

        wheelAt(Offset(500f, 200f))

        assertTrue("the margin did not scroll the list", scrolledDistance() > 0f)
    }

    @Test
    fun `the wheel over the list moves it once, not twice`() {
        showPage()
        wheelAt(Offset(500f, 200f))
        val fromMargin = scrolledDistance()

        reset()
        wheelAt(Offset(100f, 200f))
        val overList = scrolledDistance()

        assertTrue("the list did not scroll", overList > 0f)
        assertTrue(
            "the wheel over the list scrolled $overList for $fromMargin from the margin",
            overList <= fromMargin * 1.5f
        )
    }

    @Test
    fun `a press and drag beside the list pans it, the way a touchscreen arrives`() {
        showPage()

        rule.onNodeWithTag(PAGE).performMouseInput {
            moveTo(Offset(500f, 320f))
            press()
            moveBy(Offset(0f, -240f))
            release()
        }
        rule.waitForIdle()

        assertTrue("the drag did not pan the list", scrolledDistance() > 0f)
    }

    @Test
    fun `a quick flick keeps the list coasting after the press is released`() {
        showPage()

        rule.onNodeWithTag(PAGE).performMouseInput {
            moveTo(Offset(500f, 340f))
            press()
            moveBy(Offset(0f, -120f))
            release()
        }
        rule.waitForIdle()

        val dragged = with(rule.density) { 120.dp.toPx() }
        assertTrue("the flick did not coast past the drag", scrolledDistance() > dragged)
    }

    private fun wheelAt(position: Offset) {
        rule.onNodeWithTag(PAGE).performMouseInput {
            moveTo(position)
            scroll(NOTCHES)
        }
        rule.waitForIdle()
    }

    private fun reset() {
        rule.runOnIdle { runBlocking { state.scrollToItem(0) } }
    }

    private fun scrolledDistance(): Float {
        val row = with(rule.density) { ROW_HEIGHT.dp.toPx() }
        return state.firstVisibleItemIndex * row + state.firstVisibleItemScrollOffset
    }

    private companion object {
        const val PAGE = "page"
        const val LIST = "list"
        const val ROW_COUNT = 200
        const val ROW_HEIGHT = 60
        const val NOTCHES = 3f
    }
}