package com.hintreader.app.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class PageTurnTest {

    private val width = 1000f
    private val fling = 1500f
    private fun settle(dragged: Float, from: Int, velocity: Float = 0f, last: Int = 10) =
        settlePage(dragged, from, velocity, fling, last)

    @Test
    fun aShortDragTurnsOtherwiseSpringsBack() {
        assertEquals(5, settle(0.1f, 5))
        assertEquals(6, settle(0.2f, 5))
        assertEquals(5, settle(-0.1f, 5))
        assertEquals(4, settle(-0.2f, 5))
    }

    @Test
    fun aFlingTurnsEvenAfterATinyDrag() {
        assertEquals(6, settle(0.05f, 5, velocity = -2000f))
        assertEquals(4, settle(-0.05f, 5, velocity = 2000f))
    }

    @Test
    fun aSwipeDuringATurnContinuesFromItsTarget() {
        // Turn 5 → 6 interrupted (from = 6): a fling forward goes on to 7, back to 5.
        assertEquals(7, settle(0.1f, 6, velocity = -2000f))
        assertEquals(5, settle(-0.1f, 6, velocity = 2000f))
        // Touching the moving page without a real drag lets the turn finish.
        assertEquals(6, settle(-0.05f, 6))
    }

    @Test
    fun neverSettlesOutsideTheBook() {
        assertEquals(0, settle(-0.1f, 0, velocity = 2000f))
        assertEquals(10, settle(0.1f, 10, velocity = -2000f))
    }

    @Test
    fun thePageFollowsTheFinger() {
        assertEquals(5.25f, dragScroll(5f, -250f, width, 10), 1e-4f)
        assertEquals(4.75f, dragScroll(5f, 250f, width, 10), 1e-4f)
    }

    @Test
    fun pastTheEdgesThePageResists() {
        val pulled = dragScroll(0f, 100f, width, 10)
        assertEquals(-0.03f, pulled, 1e-4f)
        assertEquals(-0.15f, dragScroll(-0.14f, 500f, width, 10), 1e-4f)
        assertEquals(10.03f, dragScroll(10f, -100f, width, 10), 1e-4f)
        // Back towards the book: no resistance.
        assertEquals(0.07f, dragScroll(-0.03f, -100f, width, 10), 1e-4f)
    }
}
