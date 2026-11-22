package com.hintreader.app.reader.layout

import org.junit.Assert.assertEquals
import org.junit.Test

class PageTest {

    @Test
    fun endIsJustAfterTheLastSlice() {
        assertEquals(Anchor(3, 40), Page(listOf(TextSlice(2, 5, 9, 100, 300, 0, 0, 50), TextSlice(3, 0, 2, 0, 40, 0, 60, 50))).end)
        assertEquals("an image ends at the next block", Anchor(5, 0), Page(listOf(TextSlice(3, 0, 1, 0, 10, 0, 0, 50), ImageSlice(4, 0, 60, 100, 100))).end)
        assertEquals(Anchor.START, Page(emptyList()).end)
    }
}
