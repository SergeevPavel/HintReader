package com.hintreader.app.reader.position

import com.hintreader.app.reader.layout.Anchor
import com.hintreader.app.reader.style.BlockStyle
import com.hintreader.app.reader.style.BlockStyler
import com.hintreader.app.reader.style.ImageBlock
import com.hintreader.app.reader.style.LayoutBlock
import com.hintreader.app.reader.style.Role
import com.hintreader.app.reader.style.SpacerBlock
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.app.reader.style.TextBlock
import com.hintreader.fb2.PullFb2Parser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class PositionIndexTest {

    private fun text(s: String, role: Role = Role.Paragraph) = TextBlock(s, emptyList(), role, BlockStyle())
    private fun image() = ImageBlock("img", null, Role.Image, BlockStyle())
    private fun book(vararg blocks: LayoutBlock) = StyledBook(blocks.toList(), emptyList(), emptyMap(), emptyMap())

    /** Text from [anchor] to the end of its block (what the reader sees first on the page). */
    private fun StyledBook.textAt(anchor: Anchor) = (blocks[anchor.blockIndex] as TextBlock).text.substring(anchor.charOffset)

    @Test
    fun roundTripKeepsAnchorsAtWordStarts() {
        val b = book(text("Глава 1", Role.SectionTitle), text("Первый абзац, в котором — много слов."), text("Второй абзац."))
        val index = PositionIndex(b)
        for (anchor in listOf(Anchor(0, 0), Anchor(1, 0), Anchor(1, 7), Anchor(1, 26), Anchor(2, 7))) {
            assertEquals(anchor, index.anchorOf(index.positionOf(anchor)))
        }
    }

    @Test
    fun anchorOnSpaceOrPunctuationMovesToTheNextWord() {
        val b = book(text("Один, два — три."))
        val index = PositionIndex(b)
        assertEquals(Anchor(0, 6), index.anchorOf(index.positionOf(Anchor(0, 4)))) // ", " → "два"
        assertEquals(Anchor(0, 12), index.anchorOf(index.positionOf(Anchor(0, 9)))) // " — " → "три"
    }

    @Test
    fun positionSurvivesJoinedParagraphsAndTypography() {
        // Before: a line-by-line conversion, "--" dashes. After: re-joined paragraph, em dashes.
        val before = book(text("Title", Role.SectionTitle), text("Он сказал --"), text("и ушёл. Потом"), text("вернулся домой."))
        val after = book(text("Title", Role.SectionTitle), text("Он сказал — и ушёл. Потом вернулся домой."))
        val saved = PositionIndex(before).positionOf(Anchor(3, 0)) // "вернулся"
        val restored = PositionIndex(after).anchorOf(saved)
        assertTrue(after.textAt(restored), after.textAt(restored).startsWith("вернулся"))
    }

    @Test
    fun contextReanchorsWhenTextWasAddedBefore() {
        val before = book(text("Начало."), text("Здесь читатель остановился вчера вечером."))
        val after = book(text("Начало."), text("Новое примечание редактора, которого раньше не было."), text("Здесь читатель остановился вчера вечером."))
        val saved = PositionIndex(before).positionOf(Anchor(1, 6)) // "читатель"
        assertEquals(Anchor(2, 6), PositionIndex(after).anchorOf(saved))
    }

    @Test
    fun nearestContextOccurrenceWins() {
        val repeated = "Припев повторяется здесь много раз подряд и снова."
        val b = book(text(repeated), text("Середина."), text(repeated), text("Конец."), text(repeated))
        val index = PositionIndex(b)
        for (i in listOf(0, 2, 4)) assertEquals(Anchor(i, 0), index.anchorOf(index.positionOf(Anchor(i, 0))))
    }

    @Test
    fun unknownContextFallsBackToTheOffset() {
        val b = book(text("Абв где"), text("жзи клм"))
        val index = PositionIndex(b)
        assertEquals(Anchor(1, 0), index.anchorOf(BookPosition(offset = 6, context = "нетТакогоТекста", progress = 0.5f)))
    }

    @Test
    fun pageStartingWithAnImageIsFoundAgain() {
        val b = book(text("До картинки."), SpacerBlock(1f), image(), text("После картинки."))
        val index = PositionIndex(b)
        assertEquals(Anchor(2, 0), index.anchorOf(index.positionOf(Anchor(2, 0))))
        assertEquals("cover first", Anchor(0, 0), PositionIndex(book(image(), text("Текст"))).anchorOf(BookPosition(0, "текст", 0f)))
    }

    @Test
    fun endOfBookAndEmptyBook() {
        val b = book(text("Конец."), image())
        val index = PositionIndex(b)
        assertEquals(Anchor(1, 0), index.anchorOf(index.positionOf(Anchor(1, 0))))
        assertEquals(Anchor.START, PositionIndex(book()).anchorOf(BookPosition(5, "abc", 1f)))
        assertEquals(0f, PositionIndex(book(image())).positionOf(Anchor(0, 0)).progress)
    }

    @Test
    fun progressGrowsThroughTheBook() {
        val b = book(text("aaaa"), text("bbbb"))
        val index = PositionIndex(b)
        assertEquals(0f, index.positionOf(Anchor(0, 0)).progress)
        assertEquals(0.5f, index.positionOf(Anchor(1, 0)).progress)
        assertEquals("bbbb", index.positionOf(Anchor(1, 0)).context)
    }

    @Test
    fun progressCountsTheTextUpToThePageEnd() {
        val index = PositionIndex(book(text("aaaa"), text("bbbb")))
        val onFirstPage = index.positionOf(Anchor(0, 0), readTo = Anchor(1, 2))
        assertEquals(0, onFirstPage.offset)
        assertEquals(0.75f, onFirstPage.progress)
        assertEquals(1f, index.positionOf(Anchor(1, 0), readTo = Anchor(2, 0)).progress)
    }

    @Test
    fun notesDoNotCountTowardsProgress() {
        val b = StyledBook(listOf(text("aaaa"), text("bbbb"), text("note")), emptyList(), emptyMap(), emptyMap(), notesStart = 2)
        val index = PositionIndex(b)
        assertEquals(0.5f, index.positionOf(Anchor(0, 0), readTo = Anchor(1, 0)).progress)
        assertEquals("finished at the end of the main text", 1f, index.positionOf(Anchor(1, 0), readTo = Anchor(2, 0)).progress)
        assertEquals("reading the notes", 1f, index.positionOf(Anchor(2, 0), readTo = Anchor(3, 0)).progress)
    }

    /** Every block start and a mid-block point of every corpus book survive a round trip. */
    @Test
    fun corpusRoundTrip() {
        val books = File("../testdata/corpus").listFiles { f -> f.name.endsWith(".fb2") || f.name.endsWith(".fb2.zip") }.orEmpty()
        assumeTrue("corpus not fetched", books.isNotEmpty())
        for (file in books) {
            val styled = file.inputStream().buffered().use { BlockStyler().style(PullFb2Parser().parse(it)) }
            val index = PositionIndex(styled)
            for ((i, block) in styled.blocks.withIndex()) {
                val anchors = if (block is TextBlock) listOf(Anchor(i, 0), Anchor(i, block.text.length / 2)) else listOf(Anchor(i, 0))
                for (anchor in anchors) {
                    val restored = index.anchorOf(index.positionOf(anchor))
                    assertTrue("${file.name} $anchor → $restored", sameReadingPoint(styled, anchor, restored))
                }
            }
        }
    }

    /**
     * [restored] shows the same text as [anchor]: equal, or later only by characters that are
     * not letters/digits (and spacers), or earlier only by blocks without letters/digits.
     */
    private fun sameReadingPoint(book: StyledBook, anchor: Anchor, restored: Anchor): Boolean {
        val (from, to) = if (anchor <= restored) anchor to restored else restored to anchor
        for (b in from.blockIndex..to.blockIndex) {
            val text = (book.blocks.getOrNull(b) as? TextBlock)?.text ?: continue
            val start = if (b == from.blockIndex) from.charOffset else 0
            val end = if (b == to.blockIndex) to.charOffset else text.length
            if ((start until end).any { text[it].isLetterOrDigit() }) return false
        }
        return true
    }
}
