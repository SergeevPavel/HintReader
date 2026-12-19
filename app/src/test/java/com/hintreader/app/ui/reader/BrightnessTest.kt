package com.hintreader.app.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrightnessTest {

    @Test
    fun lowestLevelKeepsTheScreenOn() {
        assertTrue(windowBrightness(0f) > 0f)
        assertEquals(1f, windowBrightness(1f), 0.0001f)
    }

    @Test
    fun startingFromTheDevicesBrightnessChangesNothing() {
        for (setting in listOf(4, 20, 128, 255)) {
            assertEquals(setting / 255f, windowBrightness(brightnessLevel(setting / 255f)), 0.0001f)
        }
        assertEquals("darker than the darkest level", 0f, brightnessLevel(0f), 0f)
    }
}
