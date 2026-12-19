package com.hintreader.app.ui.reader

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Brightness by dragging along the left side (B-33), next to the page's other gestures. */
@RunWith(AndroidJUnit4::class)
class BrightnessDragTest {

    @get:Rule val compose = createComposeRule()

    private val levels = mutableListOf<Float>()
    private var ended = 0
    private var swiped = false
    private var tapped = false
    private var pressed = false

    private fun touch(block: TouchInjectionScope.() -> Unit) {
        compose.setContent {
            Box(
                Modifier
                    .size(400.dp)
                    .testTag("page")
                    .brightnessDrag(startLevel = { 0.5f }, onLevel = { levels += it }, onEnd = { ended++ })
                    .pointerInput(Unit) { detectHorizontalDragGestures { _, _ -> swiped = true } }
                    .pointerInput(Unit) { detectTapGestures(onLongPress = { pressed = true }, onTap = { tapped = true }) },
            )
        }
        compose.onNodeWithTag("page").performTouchInput(block)
        compose.waitForIdle()
    }

    private fun TouchInjectionScope.drag(fromX: Float, fromY: Float, dx: Float, dy: Float) {
        down(Offset(width * fromX, height * fromY))
        repeat(10) { moveBy(Offset(width * dx / 10, height * dy / 10)) }
        up()
    }

    @Test
    fun upIsBrighterAndDownIsDimmer() {
        touch { drag(0.1f, 0.8f, 0f, -0.4f) }
        assertTrue("$levels", levels.last() in 0.8f..0.9f)
        assertEquals(0.5f, levels.first(), 0f)
        assertEquals(1, ended)
        levels.clear()
        compose.onNodeWithTag("page").performTouchInput { drag(0.1f, 0.2f, 0f, 0.7f) }
        compose.waitForIdle()
        assertEquals(0f, levels.last(), 0f)
        assertEquals(false, swiped || tapped || pressed)
    }

    @Test
    fun swipeStartingThereTurnsThePage() {
        touch { drag(0.2f, 0.5f, 0.5f, 0.1f) }
        assertEquals(emptyList<Float>(), levels)
        assertTrue(swiped)
    }

    @Test
    fun elsewhereAndFromTheTopNothingChanges() {
        touch { drag(0.5f, 0.8f, 0f, -0.4f) }
        compose.onNodeWithTag("page").performTouchInput { drag(0.1f, 0.05f, 0f, 0.5f) }
        compose.waitForIdle()
        assertEquals(emptyList<Float>(), levels)
    }

    @Test
    fun tapAndLongPressStillWorkThere() {
        touch { down(Offset(width * 0.1f, height * 0.5f)); up() }
        compose.mainClock.advanceTimeBy(500)
        assertTrue(tapped)
        compose.onNodeWithTag("page").performTouchInput {
            down(Offset(width * 0.1f, height * 0.5f))
            advanceEventTime(700)
            repeat(5) { moveBy(Offset(0f, -height * 0.05f)) }
            up()
        }
        compose.waitForIdle()
        assertTrue(pressed)
        assertEquals("a press that became a lookup does not change the brightness", emptyList<Float>(), levels)
    }
}
