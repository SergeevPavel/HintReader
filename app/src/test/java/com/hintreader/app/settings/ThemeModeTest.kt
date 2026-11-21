package com.hintreader.app.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {

    @Test
    fun followsTheDeviceOnlyInSystemMode() {
        assertFalse(ThemeMode.Light.isDark(systemDark = true))
        assertTrue(ThemeMode.Dark.isDark(systemDark = false))
        assertTrue(ThemeMode.System.isDark(systemDark = true))
        assertFalse(ThemeMode.System.isDark(systemDark = false))
    }

    @Test
    fun storedValuesRoundTripAndUnknownOnesFallBack() {
        for (mode in ThemeMode.entries) assertEquals(mode, ThemeMode.parse(mode.name))
        assertEquals("default: same as device", ThemeMode.System, ThemeMode.parse(null))
        assertEquals(ThemeMode.System, ThemeMode.parse("Sepia"))
    }
}
