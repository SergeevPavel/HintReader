package com.hintreader.app.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class TextSettingsTest {

    @Test
    fun fontSizeStepsAndLimits() {
        assertEquals(20, FontSizes.larger(18))
        assertEquals(16, FontSizes.smaller(18))
        assertEquals(28, FontSizes.larger(24))
        assertEquals("stays at the largest", 28, FontSizes.larger(28))
        assertEquals("stays at the smallest", 14, FontSizes.smaller(14))
    }

    @Test
    fun storedSizesSnapToTheNearestStep() {
        assertEquals(18, FontSizes.coerce(null))
        assertEquals(18, FontSizes.coerce(18))
        assertEquals(28, FontSizes.coerce(40))
        assertEquals(14, FontSizes.coerce(3))
        assertEquals(24, FontSizes.coerce(25))
    }

    @Test
    fun unknownFontsFallBackToSerif() {
        for (id in FontIds.BUILT_IN) assertEquals(id, FontIds.coerce(id))
        assertEquals(FontIds.SERIF, FontIds.coerce(null))
        assertEquals(FontIds.SERIF, FontIds.coerce("comic-sans"))
    }
}
