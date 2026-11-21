package com.hintreader.app.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Runs against the app's real settings file: the value found is restored afterwards. */
@RunWith(AndroidJUnit4::class)
class SettingsTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun themeIsStoredAndReadBack() = runBlocking {
        val settings = Settings(context)
        val original = settings.theme.first()
        try {
            for (mode in ThemeMode.entries) {
                settings.setTheme(mode)
                assertEquals(mode, Settings(context).theme.first())
            }
        } finally {
            settings.setTheme(original)
        }
    }
}
