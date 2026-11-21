package com.hintreader.app.reader.layout

import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hintreader.app.settings.FontIds
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderFontsTest {

    init {
        ReaderFonts.init(InstrumentationRegistry.getInstrumentation().targetContext)
    }

    private fun width(text: String, bold: Boolean, italic: Boolean, id: String) =
        Paint().apply { textSize = 40f; typeface = ReaderFonts.faces(id).get(bold, italic) }.measureText(text)

    @Test
    fun everyFontHasCyrillicAndLatinGlyphs() {
        for (id in FontIds.BUILT_IN) for (bold in listOf(false, true)) for (italic in listOf(false, true)) {
            val paint = Paint().apply { typeface = ReaderFonts.faces(id).get(bold, italic) }
            for (glyph in listOf("Ж", "ё", "Щ", "é", "W", "—", "«")) assertTrue("$id bold=$bold italic=$italic: $glyph", paint.hasGlyph(glyph))
        }
    }

    @Test
    fun bundledFontsAreLoadedWithRealBoldFaces() {
        val sample = "Война и мир. War and Peace."
        val serif = width(sample, bold = false, italic = false, FontIds.SERIF)
        for (id in listOf(FontIds.LITERATA, FontIds.PT_SERIF)) {
            assertNotEquals("$id differs from the system serif (not a fallback)", serif, width(sample, false, false, id), 0.5f)
            assertNotEquals("$id bold differs from regular", width(sample, false, false, id), width(sample, true, false, id), 0.5f)
            assertNotEquals("$id italic differs from regular", width(sample, false, false, id), width(sample, false, true, id), 0.5f)
        }
    }
}
