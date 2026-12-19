package com.hintreader.app.ui.reader

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.ui.theme.HintReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The progress slider (B-46): touch, drag, release, and the accessibility action. 101 pages. */
@RunWith(AndroidJUnit4::class)
class ChapterSliderTest {

    @get:Rule val compose = createComposeRule()

    private var dragged by mutableStateOf<Float?>(null)
    private var released: Float? = null
    private var page = -1
    private var barShown by mutableStateOf(true)

    private fun show(enabled: Boolean = true) {
        compose.setContent {
            HintReaderTheme {
                if (barShown) ChapterSlider(
                    pageIndex = 50, pageCount = 101, items = emptyList(), enabled = enabled, dragged = dragged,
                    onDrag = { dragged = it }, onRelease = { released = dragged; dragged = null }, onCancel = { dragged = null },
                    onGoToPage = { page = it }, modifier = Modifier.width(324.dp), // a track of 300 dp
                )
            }
        }
    }

    private val slider get() = compose.onNodeWithTag(SLIDER_TAG)

    @Test
    fun tapChangesNothing() {
        show()
        slider.performTouchInput { down(center.copy(x = (12 + 75).dp.toPx())); up() }
        assertNull(released)
        assertNull(dragged)
    }

    @Test
    fun dragAnywhereMovesThePositionByAsMuchAsTheFinger() {
        show()
        // The position is in the middle, the finger starts far to the left of it.
        slider.performTouchInput {
            down(center.copy(x = 40.dp.toPx()))
            moveBy(center.copy(x = 60.dp.toPx(), y = 0f))
        }
        assertEquals(0.7f, dragged!!, 0.005f)
        assertNull("the page changes on release only", released)
        slider.performTouchInput { up() }
        assertEquals(0.7f, released!!, 0.005f)
    }

    @Test
    fun turningBackPastTheEndMovesAtOnce() {
        show()
        slider.performTouchInput {
            down(center)
            moveBy(center.copy(x = 900.dp.toPx(), y = 0f))
            moveBy(center.copy(x = (-30).dp.toPx(), y = 0f))
            up()
        }
        assertEquals(0.9f, released!!, 0.005f)
    }

    @Test
    fun cancelledDragLeavesThePageAsItWas() {
        show()
        slider.performTouchInput { down(center); moveBy(center); cancel() }
        assertNull(dragged)
        assertNull(released)
    }

    @Test
    fun closingTheBarDuringADragEndsIt() {
        show()
        slider.performTouchInput { down(center); moveBy(center / 2f) }
        assertEquals(true, dragged != null)
        barShown = false
        compose.waitForIdle()
        assertNull(dragged)
        assertNull(released)
    }

    @Test
    fun disabledSliderIgnoresTouches() {
        show(enabled = false)
        slider.performTouchInput { down(center); up() }
        assertNull(dragged)
        assertNull(released)
    }

    @Test
    fun accessibilityActionGoesToAPage() {
        show()
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(20f) }
        assertEquals(20, page)
    }
}
