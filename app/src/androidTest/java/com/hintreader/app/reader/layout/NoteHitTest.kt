package com.hintreader.app.reader.layout

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.reader.style.BlockStyler
import com.hintreader.app.reader.style.SpanStyle
import com.hintreader.app.reader.style.TextBlock
import com.hintreader.fb2.PullFb2Parser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/** Tapping a footnote mark finds its link (B-7). */
@RunWith(AndroidJUnit4::class)
class NoteHitTest {

    private val geometry = PageGeometry(1040, 1700, 36f, 2f, Locale.forLanguageTag("ru"))
    private val book = BlockStyler().style(
        PullFb2Parser().parse(
            ("""<FictionBook xmlns:l="http://www.w3.org/1999/xlink"><description><title-info><book-title>T</book-title></title-info></description>""" +
                """<body><section><p>Князь Василий говорил всегда лениво, как актер говорит роль старой пиесы.<a l:href="#n1" type="note">1</a> """ +
                """Анна Павловна Шерер, напротив, несмотря на свои сорок лет, была преисполнена оживления и порывов.</p></section></body>""" +
                """<body name="notes"><section id="n1"><title><p>1</p></title><p>Примечание.</p></section></body></FictionBook>""").byteInputStream(),
        ),
    )

    @Test
    fun tapOnOrNearTheMarkFindsTheNote() {
        val page = runBlocking { Paginator(book, geometry).paginate() }.pages.first()
        val renderer = PageRenderer(book, geometry, 0xFF000000.toInt())
        val slice = page.slices.filterIsInstance<TextSlice>().first { s -> (book.blocks[s.blockIndex] as TextBlock).spans.any { it.style is SpanStyle.Link } }
        val span = (book.blocks[slice.blockIndex] as TextBlock).spans.first { it.style is SpanStyle.Link }
        val layout = renderer.layout(slice.blockIndex)
        val line = layout.getLineForOffset(span.start)
        val x = slice.left + layout.getPrimaryHorizontal(span.start) + 2f
        val y = slice.top + (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f - layout.getLineTop(slice.lineStart)
        val slop = 40f

        assertEquals("on the mark", "#n1", renderer.noteAt(page, x, y, slop))
        assertEquals("a finger's width beside it", "#n1", renderer.noteAt(page, x + slop - 5f, y, slop))
        assertNull("far away", renderer.noteAt(page, x + 300f, y + 300f, slop))
    }
}
