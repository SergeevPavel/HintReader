package com.hintreader.app.reader.layout

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.settings.FontIds
import com.hintreader.dict.Words
import com.hintreader.app.reader.style.BlockStyler
import com.hintreader.app.reader.style.TextBlock
import com.hintreader.fb2.PullFb2Parser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/** Pressing a word on a page finds it (M3 T4). */
@RunWith(AndroidJUnit4::class)
class WordHitTest {

    private val geometry = PageGeometry(1040, 1700, 36f, 2f, Locale.ENGLISH)

    /**
     * A box edge sits in the gap next to its word: some column within [EDGE] px outside it has no
     * ink. Not a fixed distance: narrowed gaps (a line fitted a few px wider than the column) are
     * only ~5 px wide, and italic letters and an *f* overhang their advance by 2–4 px.
     */
    private val EDGE = 5

    /** Whether a column without ink lies within [EDGE] px left of [x] ([direction] -1) or right (+1). */
    private fun gapBeside(x: Float, direction: Int, ink: (Int) -> Boolean): Boolean {
        val edge = if (direction < 0) x.toInt() else kotlin.math.ceil(x).toInt()
        return (1..EDGE).any { !ink(edge + direction * it) }
    }
    private val text = "“I don’t know what you mean by ‘glory,’” Alice said. Humpty Dumpty smiled " +
        "contemptuously. “Of course you don’t—till I tell you. I meant ‘there’s a nice " +
        "knock-down argument for you!’” “But ‘glory’ doesn’t mean ‘a nice knock-down argument,’” Alice objected."
    private val book = BlockStyler().style(
        PullFb2Parser().parse(
            ("""<FictionBook><description><title-info><book-title>T</book-title><lang>en</lang></title-info></description>""" +
                """<body><section><p>$text</p><p>Short.</p></section></body></FictionBook>""").byteInputStream(),
        ),
    )
    private val page = runBlocking { Paginator(book, geometry).paginate() }.pages.first()
    private val renderer = PageRenderer(book, geometry, 0xFF000000.toInt())
    private val slice = page.slices.filterIsInstance<TextSlice>().first()
    private val block = book.blocks[slice.blockIndex] as TextBlock

    /** Content-area point in the middle of character [index] of the first paragraph, where it is drawn. */
    private fun pointAt(index: Int): Pair<Float, Float> {
        val layout = renderer.layout(slice.blockIndex)
        val line = layout.getLineForOffset(index)
        val word = Words.at(block.text, index)!!
        val lineTop = slice.top + layout.getLineTop(line) - layout.getLineTop(slice.lineStart)
        val lineBottom = slice.top + layout.getLineBottom(line) - layout.getLineTop(slice.lineStart)
        val box = renderer.wordRects(page, WordHit(slice.blockIndex, word.first, word.last + 1, "")).first {
            it.centerY() in lineTop.toFloat()..lineBottom.toFloat()
        }
        // Proportional position of the character within its word's drawn box.
        val x = box.left + box.width() * (index - word.first + 0.5f) / (word.last + 1 - word.first)
        val y = slice.top + (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f - layout.getLineTop(slice.lineStart)
        return x to y
    }

    private fun wordAt(index: Int) = pointAt(index).let { (x, y) -> renderer.wordAt(page, x, y, 8f) }

    /**
     * The highlight boxes match the drawn ink of every word of a justified line (on Android 10
     * the layout's own positions ignore justification). Rendered to a bitmap: each box has ink
     * inside and no ink just outside it, in the gaps.
     */
    @Test
    fun highlightMatchesTheDrawnWordsOnJustifiedLines() {
        val bitmap = Bitmap.createBitmap(geometry.widthPx, geometry.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { drawColor(Color.WHITE) }
        renderer.draw(canvas, page)
        val layout = renderer.layout(slice.blockIndex)
        val line = 1 // a full, justified line
        val dy = slice.top - layout.getLineTop(slice.lineStart)
        val top = layout.getLineTop(line) + dy
        val bottom = layout.getLineBottom(line) + dy
        fun ink(x: Int) = x in 0 until bitmap.width && (top until bottom).any { y -> Color.red(bitmap.getPixel(x, y)) < 128 }
        var i = layout.getLineStart(line)
        var checked = 0
        while (i < layout.getLineEnd(line)) {
            val range = Words.at(block.text, i)
            if (range == null) { i++; continue }
            val box = renderer.wordRects(page, WordHit(slice.blockIndex, range.first, range.last + 1, "")).first { it.centerY() in top.toFloat()..bottom.toFloat() }
            assertTrue("ink inside ${Words.text(block.text, range)} $box", (box.left.toInt()..box.right.toInt()).any(::ink))
            // Outside the box is a gap where the neighbour is a space (not a quote or a full stop).
            if (block.text.getOrNull(range.first - 1) == ' ') {
                assertTrue("no gap left of ${Words.text(block.text, range)} $box", gapBeside(box.left, -1, ::ink))
            }
            if (block.text.getOrNull(range.last + 1) == ' ') {
                assertTrue("no gap right of ${Words.text(block.text, range)} $box", gapBeside(box.right, 1, ::ink))
            }
            checked++
            i = range.last + 1
        }
        assertTrue(checked >= 5)
    }

    /**
     * B-48: on lines mixing italic, bold and regular text, every word's highlight box still
     * matches its ink, on every justified line of the paragraph (and the last, unjustified one),
     * in every reading font (the bundled ones have separate italic and bold files).
     */
    @Test
    fun highlightMatchesTheDrawnWordsAfterStyledText() {
        val errors = FontIds.BUILT_IN.flatMap { font -> misplacedBoxes(geometry.copy(fontId = font)).map { "$font: $it" } }
        assertTrue("${errors.size} misplaced boxes:\n" + errors.joinToString("\n"), errors.isEmpty())
    }

    /**
     * Phone width (a 411 dp phone at 2.625 px/dp, 18 sp text): narrow columns hyphenate long
     * words. Every word's box matches its ink also on hyphenated lines, whose hyphen is drawn
     * after the line's last character but is not part of the text.
     */
    @Test
    fun highlightMatchesTheDrawnWordsOnHyphenatedLines() {
        val phone = PageGeometry(870, 2200, 47.25f, 2.625f, Locale.ENGLISH)
        val text = "Presently she began again. “I wonder if I shall fall right through the earth! How " +
            "funny it’ll seem to come out among the people that walk with their heads downward! The " +
            "Antipathies, I think—” (she was rather glad there was no one listening, this time, as it " +
            "didn’t sound at all the right word) “—but I shall have to ask them what the name of the " +
            "country is, you know. Please, Ma’am, is this New Zealand or Australia?” (and she tried to " +
            "curtsey as she spoke—fancy curtseying as you’re falling through the air! Do you think you " +
            "could manage it?) “And what an ignorant little girl she’ll think me for asking! No, it’ll " +
            "never do to ask: perhaps I shall see it written up somewhere. Unquestionably, the " +
            "extraordinarily disproportionate circumstances notwithstanding, uncharacteristically " +
            "indefatigable investigations continued.”"
        var hyphenated = 0
        val errors = FontIds.BUILT_IN.flatMap { font ->
            misplacedBoxes(phone.copy(fontId = font), text) { hyphenated += it }.map { "$font: $it" }
        }
        assertTrue("no hyphenated line: the test does not cover them", hyphenated > 0)
        assertTrue("${errors.size} misplaced boxes:\n" + errors.joinToString("\n"), errors.isEmpty())
    }

    private val styledParagraph = "Alice was <emphasis>beginning to get very tired</emphasis> of sitting by her sister on " +
        "the bank, and of having <strong>nothing to do</strong>: once or twice she had peeped into the " +
        "book her sister was reading, but it had <emphasis>no pictures or conversations</emphasis> in it, " +
        "“and what is the use of a <emphasis>book</emphasis>,” thought Alice, “without pictures or " +
        "<emphasis>conversations</emphasis>?” So she was considering in her own mind (as well as she could)."

    /** [onHyphenated]: the number of hyphenated lines on the page. */
    private fun misplacedBoxes(
        geometry: PageGeometry,
        styled: String = styledParagraph,
        onHyphenated: (Int) -> Unit = {},
    ): List<String> {
        val book = BlockStyler().style(
            PullFb2Parser().parse(
                ("""<FictionBook><description><title-info><book-title>T</book-title><lang>en</lang></title-info></description>""" +
                    """<body><section><p>$styled</p></section></body></FictionBook>""").byteInputStream(),
            ),
        )
        val page = runBlocking { Paginator(book, geometry).paginate() }.pages.first()
        val renderer = PageRenderer(book, geometry, 0xFF000000.toInt())
        val slice = page.slices.filterIsInstance<TextSlice>().first()
        val text = (book.blocks[slice.blockIndex] as TextBlock).text
        val bitmap = Bitmap.createBitmap(geometry.widthPx, geometry.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { drawColor(Color.WHITE) }
        renderer.draw(canvas, page)
        val layout = renderer.layout(slice.blockIndex)
        val dy = slice.top - layout.getLineTop(slice.lineStart)
        val errors = mutableListOf<String>()
        onHyphenated((slice.lineStart until slice.lineEnd).count { line ->
            val end = layout.getLineEnd(line)
            end < text.length && text[end - 1].isLetter() && text[end].isLetter()
        })
        for (line in slice.lineStart until slice.lineEnd) {
            val top = layout.getLineTop(line) + dy
            val bottom = layout.getLineBottom(line) + dy
            fun ink(x: Int) = x in 0 until bitmap.width && (top until bottom).any { y -> Color.red(bitmap.getPixel(x, y)) < 128 }
            var i = layout.getLineStart(line)
            while (i < layout.getLineEnd(line)) {
                val range = Words.at(text, i)
                if (range == null) { i++; continue }
                val word = Words.text(text, range)
                val box = renderer.wordRects(page, WordHit(slice.blockIndex, range.first, range.last + 1, "")).first { it.centerY() in top.toFloat()..bottom.toFloat() }
                if ((box.left.toInt()..box.right.toInt()).none(::ink)) errors += "line $line: no ink in $word $box"
                if (text.getOrNull(range.first - 1) == ' ' && !gapBeside(box.left, -1, ::ink)) errors += "line $line: no gap left of $word $box"
                // A word continued on the next line has the drawn hyphen right after its box.
                val continued = range.last + 1 > layout.getLineEnd(line)
                if (!continued && text.getOrNull(range.last + 1) == ' ' && !gapBeside(box.right, 1, ::ink)) errors += "line $line: no gap right of $word $box"
                i = range.last + 1
            }
        }
        assertTrue(layout.lineCount >= 4)
        return errors
    }

    @Test
    fun pressOnAnyLetterFindsTheWord() {
        val start = block.text.indexOf("contemptuously")
        for (i in listOf(start, start + 6, start + 13)) {
            val hit = wordAt(i)!!
            assertEquals("contemptuously", hit.text)
            assertEquals(start, hit.start)
            assertEquals(start + "contemptuously".length, hit.end)
        }
    }

    @Test
    fun apostrophesAndHyphensStayInTheWord() {
        assertEquals("don’t", wordAt(block.text.indexOf("don’t") + 1)!!.text)
        assertEquals("knock-down", wordAt(block.text.indexOf("knock-down") + 1)!!.text)
    }

    @Test
    fun pressOutsideWordsFindsNothing() {
        val layout = renderer.layout(slice.blockIndex)
        // Far right of the last line of the short paragraph: empty space.
        val short = page.slices.filterIsInstance<TextSlice>().last()
        val y = short.top + short.height / 2f
        assertNull(renderer.wordAt(page, short.left + geometry.widthPx - 10f, y, 8f))
        // Below the text.
        assertNull(renderer.wordAt(page, 100f, short.top + short.height + 200f, 8f))
        assertTrue(layout.lineCount > 1)
    }

    @Test
    fun wordHyphenatedAcrossLinesIsFoundWholeFromEitherPart() {
        val narrow = PageGeometry(360, 1700, 36f, 2f, Locale.ENGLISH)
        val book = BlockStyler().style(
            PullFb2Parser().parse(
                ("""<FictionBook><description><title-info><book-title>T</book-title><lang>en</lang></title-info></description>""" +
                    """<body><section><p>Such incomprehensibilities and characteristically uncharacteristic words.</p></section></body></FictionBook>""").byteInputStream(),
            ),
        )
        val page = runBlocking { Paginator(book, narrow).paginate() }.pages.first()
        val renderer = PageRenderer(book, narrow, 0xFF000000.toInt())
        val slice = page.slices.filterIsInstance<TextSlice>().first()
        val text = (book.blocks[slice.blockIndex] as TextBlock).text
        val layout = renderer.layout(slice.blockIndex)
        // A word that starts on one line and ends on the next (hyphenated).
        val split = Words.all(text).first { r -> layout.getLineForOffset(r.first) != layout.getLineForOffset(r.last) }
        val secondLine = layout.getLineForOffset(split.last)
        val dy = slice.top - layout.getLineTop(slice.lineStart)
        val y = (layout.getLineTop(secondLine) + layout.getLineBottom(secondLine)) / 2f + dy
        val x = slice.left + layout.getPrimaryHorizontal(layout.getLineStart(secondLine)) + 4f
        val hit = renderer.wordAt(page, x, y, 4f)!!
        assertEquals(Words.text(text, split), hit.text)
        assertEquals(2, renderer.wordRects(page, hit).size)
    }

    @Test
    fun highlightCoversTheWord() {
        val start = block.text.indexOf("contemptuously")
        val hit = wordAt(start)!!
        val rects = renderer.wordRects(page, hit)
        assertTrue(rects.isNotEmpty())
        val (x, y) = pointAt(start + 6)
        assertTrue("$rects contains ($x, $y)", rects.any { it.contains(x, y) })
    }

    /**
     * The highlight hugs the letters vertically: all of a word's ink on its line is inside the
     * box, and the box leaves out the line spacing below the text.
     */
    @Test
    fun highlightHugsTheLettersVertically() {
        val bitmap = Bitmap.createBitmap(geometry.widthPx, geometry.heightPx, Bitmap.Config.ARGB_8888)
        renderer.draw(Canvas(bitmap).apply { drawColor(Color.WHITE) }, page)
        val layout = renderer.layout(slice.blockIndex)
        val dy = slice.top - layout.getLineTop(slice.lineStart)
        val line = 1
        val top = layout.getLineTop(line) + dy
        val bottom = layout.getLineBottom(line) + dy
        var checked = 0
        for (word in listOf("Humpty", "Dumpty", "contemptuously", "glory", "Alice", "said", "smiled")) {
            val start = block.text.indexOf(word)
            if (layout.getLineForOffset(start) != line) continue
            checked++
            val box = renderer.wordRects(page, WordHit(slice.blockIndex, start, start + word.length, word)).single()
            val inkRows = (top until bottom).filter { y -> (box.left.toInt()..box.right.toInt()).any { x -> Color.red(bitmap.getPixel(x, y)) < 128 } }
            assertTrue("$word: ink ${inkRows.first()}..${inkRows.last()} inside $box", inkRows.first() >= box.top - 1 && inkRows.last() <= box.bottom + 1)
            assertTrue("$word: box $box leaves out the line spacing (line $top..$bottom)", box.bottom < bottom - (bottom - top) * 0.15f)
        }
        assertTrue("words checked: $checked", checked >= 2)
    }
}
