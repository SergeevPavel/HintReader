package com.hintreader.app.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageInputTest {

    @Test
    fun pageNumbersAreOneBased() {
        assertEquals(0, parsePageInput("1", 540))
        assertEquals(539, parsePageInput(" 540 ", 540))
        assertEquals(120, parsePageInput("121", 540))
    }

    @Test
    fun outOfRangeOrNotANumberIsRejected() {
        for (input in listOf("0", "541", "-3", "", "abc", "12a", "99999999999")) assertNull(input, parsePageInput(input, 540))
    }

    @Test
    fun sliderEndsAreTheFirstAndLastPage() {
        assertEquals(0, pageAtFraction(0f, 540))
        assertEquals(539, pageAtFraction(1f, 540))
        assertEquals(270, pageAtFraction(0.5f, 541))
        assertEquals(0, pageAtFraction(0.7f, 1))
        for (page in listOf(0, 1, 120, 538, 539)) assertEquals(page, pageAtFraction(fractionOfPage(page, 540), 540))
    }
}
