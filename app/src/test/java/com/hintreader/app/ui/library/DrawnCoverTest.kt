package com.hintreader.app.ui.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawnCoverTest {
    @Test
    fun longWordsMakeTheTitleSmaller() {
        assertEquals(1 / 7.5f, titleScale("Emma"))
        assertEquals(1 / 7.5f, titleScale("The Lord of the Rings and a Long Title"))
        assertTrue(titleScale("Pronunciation test") < 1 / 8f)
        assertEquals(1 / 14f, titleScale("Donaudampfschifffahrtsgesellschaft"))
    }
}
