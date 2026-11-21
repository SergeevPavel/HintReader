package com.hintreader.app.reader.layout

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.reader.style.Role
import com.hintreader.app.reader.style.Stylesheet
import com.hintreader.app.reader.style.TextBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/** Line layout rules of [TextLayoutFactory] (B-4), at a phone-like page width. */
@RunWith(AndroidJUnit4::class)
class TextLayoutFactoryTest {

    private val phone = PageGeometry(widthPx = 870, heightPx = 2200, textSizePx = 47f, density = 2.6f, locale = Locale.forLanguageTag("ru"))
    private val factory = TextLayoutFactory(phone)

    /** x of the line's first character (includes leading margins, unlike getLineLeft). */
    private fun android.text.Layout.startX(line: Int) = getPrimaryHorizontal(getLineStart(line))

    /** Rightmost drawn pixel of each line + 1: what the reader sees (includes justification). */
    private fun android.text.Layout.inkRight(): List<Int> {
        val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        draw(android.graphics.Canvas(bitmap))
        return (0 until lineCount).map { line ->
            val y0 = getLineTop(line)
            val y1 = getLineBottom(line)
            (width - 1 downTo 0).firstOrNull { x -> (y0 until y1).any { y -> android.graphics.Color.alpha(bitmap.getPixel(x, y)) > 0 } }?.plus(1) ?: 0
        }
    }

    @Test
    fun wrappedVerseContinuesWithAHangingIndent() {
        val verse = TextBlock("Мой дядя самых честных правил, когда не в шутку занемог, он уважать себя заставил", emptyList(), Role.Verse, Stylesheet.verse)
        val layout = factory.layout(verse)
        assertTrue("wraps", layout.lineCount >= 2)
        assertEquals(0f, layout.startX(0), 0.5f)
        for (line in 1 until layout.lineCount) assertEquals(phone.em(1.5f).toFloat(), layout.startX(line), 0.5f)
    }

    @Test
    fun ordinaryProseIsJustified() {
        val text = "Князь равнодушно замолк. Анна Павловна, с свойственною ей придворною и женскою ловкостью и " +
            "быстротою такта, захотела и щелкнуть князя за то, что он дерзнул так отозваться о лице."
        val layout = factory.layout(TextBlock(text, emptyList(), Role.Paragraph, Stylesheet.paragraph))
        assertTrue(layout.lineCount >= 3)
        val ink = layout.inkRight()
        for (line in 0 until layout.lineCount - 1) {
            assertTrue("line $line reaches the right edge: ${ink[line]} of ${layout.width}", ink[line] >= layout.width - 4)
        }
    }

    @Test
    fun paragraphThatWouldStretchGapsIsRagged() {
        for (text in listOf(
            "(Государственное издательство Художественной Литературы. Москва, 1959)",
            "Оригинал: http://www.rvb.ru/pushkin " + "-".repeat(60),
        )) assertRagged(text)
    }

    private fun assertRagged(text: String) {
        val layout = factory.layout(TextBlock(text, emptyList(), Role.Paragraph, Stylesheet.paragraph))
        assertTrue(layout.lineCount >= 2)
        val ink = layout.inkRight()
        val short = (0 until layout.lineCount - 1).any { ink[it] < layout.width - phone.em(1f) }
        assertTrue("$text: some line ends well before the right edge (not justified): $ink", short)
    }
}
