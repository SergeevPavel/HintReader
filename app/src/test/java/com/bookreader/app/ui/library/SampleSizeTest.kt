package com.bookreader.app.ui.library

import org.junit.Assert.assertEquals
import org.junit.Test

class SampleSizeTest {
    @Test
    fun keepsImageAtLeastTargetSize() {
        assertEquals(1, sampleSize(200, 300, 144, 216))
        assertEquals(2, sampleSize(500, 700, 144, 216))   // 250x350; /4 would be 125 wide < 144
        assertEquals(4, sampleSize(600, 900, 144, 216))   // 150x225 >= target
        assertEquals(8, sampleSize(1200, 1800, 144, 216)) // 150x225 >= target
        assertEquals(1, sampleSize(100, 100, 144, 216)) // smaller than target: no subsampling
    }
}
