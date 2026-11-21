package com.hintreader.app.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageTurnTest {

    private val width = 1200f
    private val fling = 1500f

    @Test
    fun pastAThirdTurnsTheOtherwiseSpringsBack() {
        assertEquals(Turn.Next, pageTurn(-401f, 0f, width, fling))
        assertEquals(Turn.Previous, pageTurn(401f, 0f, width, fling))
        assertEquals(Turn.Stay, pageTurn(-300f, -200f, width, fling))
        assertEquals(Turn.Stay, pageTurn(300f, 200f, width, fling))
        assertEquals(Turn.Stay, pageTurn(0f, -5000f, width, fling))
    }

    @Test
    fun aFlingTurnsEvenAfterAShortDrag() {
        assertEquals(Turn.Next, pageTurn(-60f, -2000f, width, fling))
        assertEquals(Turn.Previous, pageTurn(60f, 2000f, width, fling))
        assertEquals("flung back against the drag", Turn.Stay, pageTurn(-60f, 2000f, width, fling))
    }

    @Test
    fun thePageFollowsTheFingerUpToAPage() {
        assertEquals(-250f, dragOffset(-200f, -50f, width, hasNext = true, hasPrevious = true), 0.01f)
        assertEquals(-width, dragOffset(-1190f, -50f, width, hasNext = true, hasPrevious = true), 0.01f)
        assertEquals("back across zero", 30f, dragOffset(-20f, 50f, width, hasNext = true, hasPrevious = true), 0.01f)
    }

    @Test
    fun withoutANeighbourThePageResists() {
        val o = dragOffset(0f, -100f, width, hasNext = false, hasPrevious = true)
        assertEquals(-30f, o, 0.01f)
        var x = 0f
        repeat(100) { x = dragOffset(x, -100f, width, hasNext = false, hasPrevious = true) }
        assertTrue("limited to 15 % of the width: $x", x >= -width * 0.15f)
        assertEquals(30f, dragOffset(0f, 100f, width, hasNext = true, hasPrevious = false), 0.01f)
    }
}
