package com.hintreader.app.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class PageMarginsTest {

    /** 18 sp text at [density] px/dp. */
    private fun margin(widthDp: Int, density: Float, sp: Float = 18f) =
        sideMargin((widthDp * density).toInt(), density, sp * density)

    @Test
    fun phonesGetNarrowMargins() {
        assertEquals(48, margin(360, 3f)) // realme 8: 16 dp
        assertEquals(42, margin(411, 2.625f)) // medium phone: 16 dp
    }

    @Test
    fun theBaselineTabletIsUnchanged() {
        assertEquals(80, margin(600, 2f)) // 40 dp, column 520 dp < 36 em
    }

    @Test
    fun wideScreensCentreAColumnOf36Em() {
        // 7" tablet, 800 dp: column 36 × 18 = 648 dp, margins (800 − 648) / 2 = 76 dp.
        assertEquals(76 * 2, margin(800, 2f))
        // Phone in landscape, 914 dp at 2.625: (914 − 648) / 2 = 133 dp.
        assertEquals(349, margin(914, 2.625f))
        // Larger text, wider column: 28 sp × 36 = 1008 dp > 914 → the base 40 dp.
        assertEquals(105, margin(914, 2.625f, sp = 28f))
    }
}
