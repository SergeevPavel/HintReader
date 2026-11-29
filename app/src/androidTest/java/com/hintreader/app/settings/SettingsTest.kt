package com.hintreader.app.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.hintreader.app.ai.KeyCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import java.io.File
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

    @Test
    fun aiEndpointIsStoredWithTheKeyEncrypted() = runBlocking {
        val settings = Settings(context)
        val original = settings.ai.first()
        val key = "sk-test-" + System.nanoTime()
        try {
            settings.setAiBaseUrl("https://api.example.com/v1")
            settings.setAiKey(key)
            settings.setAiModel("test-model")
            val read = Settings(context).ai.first()
            assertEquals("https://api.example.com/v1", read.baseUrl)
            assertEquals(key, read.apiKey)
            assertEquals("test-model", read.model)
            val file = File(context.filesDir, "datastore/settings.preferences_pb")
            assertFalse("key stored in plain text", file.readBytes().toString(Charsets.ISO_8859_1).contains(key))
            settings.setAiKey("")
            assertEquals("", Settings(context).ai.first().apiKey)
        } finally {
            settings.setAiBaseUrl(original.baseUrl)
            settings.setAiKey(original.apiKey)
            settings.setAiModel(original.model)
        }
    }

    @Test
    fun keyCipherRoundTripAndForeignData() {
        val cipher = KeyCipher("ai-api-key-test")
        assertEquals("ключ-key", cipher.decrypt(cipher.encrypt("ключ-key")))
        assertNull(cipher.decrypt("not base64 !"))
        assertNull(KeyCipher("ai-api-key-other").decrypt(cipher.encrypt("x")))
    }
}
