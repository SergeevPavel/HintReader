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

    /** B-28: the same line pitch for every font at the same size (prose and verse spacing). */
    @Test
    fun everyFontHasTheSameLinePitch() {
        val text = "Князь Василий говорил всегда лениво, как актер говорит роль старой пиесы. ".repeat(6)
        for (style in listOf(com.hintreader.app.reader.style.Stylesheet.paragraph, com.hintreader.app.reader.style.Stylesheet.verse)) {
            val pitches = FontIds.BUILT_IN.associateWith { id ->
                val g = PageGeometry(1040, 1700, 36f, 2f, java.util.Locale.forLanguageTag("ru"), fontId = id)
                val layout = TextLayoutFactory(g).layout(com.hintreader.app.reader.style.TextBlock(text, emptyList(), com.hintreader.app.reader.style.Role.Paragraph, style))
                assertTrue(layout.lineCount >= 4)
                layout.getLineTop(3) - layout.getLineTop(1)
            }
            val serif = pitches.getValue(FontIds.SERIF)
            for ((id, pitch) in pitches) assertTrue("${style.lineSpacing} $id: $pitch vs serif $serif (2 lines)", kotlin.math.abs(pitch - serif) <= 2)
        }
    }
}
