package com.hintreader.app.ui.reader

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class PageFitTest {

    @Test
    fun wholePageFitsBetweenTheBars() {
        val fit = pageFit(width = 1200f, height = 1920f, top = 160f, bottom = 1840f, progress = 1f)
        assertEquals(0.875f, fit.scale, 0.0001f)
        assertEquals("first line below the top bar", 160f, fit.toScreenY(0f), 0.01f)
        assertEquals("last line above the bottom bar", 1840f, fit.toScreenY(1920f), 0.01f)
        assertEquals("in the middle", 75f, fit.left, 0.01f)
    }

    @Test
    fun withoutBarsThePageIsAsItWas() {
        assertEquals(PageFit.Full, pageFit(1200f, 1920f, 160f, 1840f, progress = 0f))
    }

    @Test
    fun touchFindsThePointDrawnThere() {
        val fit = pageFit(1200f, 1920f, 160f, 1840f, progress = 1f)
        val point = fit.toPage(Offset(75f + 100 * 0.875f, 160f + 400 * 0.875f))
        assertEquals(100f, point.x, 0.01f)
        assertEquals(400f, point.y, 0.01f)
    }

    @Test
    fun neverEnlargedNorUnreadable() {
        assertEquals(1f, pageFit(1200f, 1000f, 0f, 1500f, 1f).scale, 0f)
        assertEquals(0.5f, pageFit(800f, 300f, 60f, 100f, 1f).scale, 0f)
    }
}
