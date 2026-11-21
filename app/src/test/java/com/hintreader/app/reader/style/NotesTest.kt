package com.hintreader.app.reader.style

import com.hintreader.fb2.PullFb2Parser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class NotesTest {

    private fun style(xml: String) = BlockStyler().style(PullFb2Parser().parse(xml.byteInputStream()))

    private val book = style(
        """<FictionBook xmlns:l="http://www.w3.org/1999/xlink"><description><title-info><book-title>T</book-title></title-info></description>""" +
            """<body><section><p>Text<a l:href="#n1" type="note">1</a> and more<a l:href="#n2" type="note">2</a>.</p></section></body>""" +
            """<body name="notes"><section id="n1"><title><p>1</p></title><p>First note.</p><p>Its second paragraph.</p></section>""" +
            """<section id="n2"><title><p>2</p></title><p>Second note.</p></section></body></FictionBook>""",
    )

    @Test
    fun noteSectionsEndAtTheNextNote() {
        assertEquals(listOf("1", "First note.", "Its second paragraph."), book.note("#n1")!!.map { it.text })
        assertEquals(listOf("2", "Second note."), book.note("#n2")!!.map { it.text })
    }

    @Test
    fun unknownTargetsHaveNoNote() {
        assertNull(book.note("#n9"))
        assertNull(book.note("#"))
    }

    @Test
    fun linksInTheTextAreMarkedAsNotes() {
        val links = book.blocks.filterIsInstance<TextBlock>().flatMap { b -> b.spans.map { it.style } }.filterIsInstance<SpanStyle.Link>()
        assertEquals(listOf("#n1", "#n2"), links.map { it.href })
        assertTrue(links.all { it.isNote })
    }

    /** War and Peace (plain-text notes linked by the parser): every note mark opens its note. */
    @Test
    fun warAndPeaceNotesResolve() {
        val file = File("../testdata/corpus").listFiles()?.firstOrNull { it.name.startsWith("br_ru_war_and_peace_1") }
        assumeTrue("corpus not fetched", file != null)
        val wp = file!!.inputStream().buffered().use { BlockStyler().style(PullFb2Parser().parse(it)) }
        val hrefs = wp.blocks.filterIsInstance<TextBlock>().flatMap { b -> b.spans.map { it.style } }
            .filterIsInstance<SpanStyle.Link>().filter { it.isNote }.map { it.href }
        assertTrue(hrefs.size > 300)
        for (href in hrefs) {
            val note = wp.note(href)
            assertTrue("$href resolves", note != null)
            assertTrue("$href starts with its number: ${note!!.first().text.take(30)}", note.first().text.startsWith(href.removePrefix("#note-")))
        }
        assertEquals("one paragraph each", 1, wp.note(hrefs[0])!!.size)
    }
}
