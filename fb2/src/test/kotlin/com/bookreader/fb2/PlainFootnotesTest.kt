package com.bookreader.fb2

import com.bookreader.fb2.model.Link
import com.bookreader.fb2.model.Paragraph
import com.bookreader.fb2.model.Styled
import com.bookreader.fb2.model.Text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Footnotes kept as plain text, modelled on az.lib.ru's "Война и мир". */
class PlainFootnotesTest {

    private fun parse(sections: String) = PullFb2Parser().parse(
        """<FictionBook><body>$sections</body></FictionBook>""".byteInputStream(),
    )

    private val notes = """
        <section><title><empty-line/><p><strong>Примечания</strong></p><empty-line/></title>
        <p> 1 Ну, князь</p><p> 2 Я вижу</p><p> 3 Прелестно,</p><p> 4 Виконт</p></section>"""

    private fun links(p: Paragraph): List<String> = p.inlines.flatMap { n ->
        when (n) {
            is Link -> listOf("${n.href}:${n.children.plain()}")
            is Styled -> n.children.filterIsInstance<Link>().map { "${it.href}:${it.children.plain()}" }
            else -> emptyList()
        }
    }

    @Test
    fun gluedNumbersBecomeNoteLinksInOrder() {
        val book = parse(
            """<section><p>-- Eh bien, mon prince.1 Я вижу.2 В 1805 году, в 1805-1812.</p>
               <p>-- Charmant,3 -- сказала она. <emphasis>Vicomte</emphasis>4 пришёл.</p></section>$notes""",
        )
        val text = book.mainBody!!.sections[0].content.map { it as Paragraph }
        assertEquals(listOf("#note-1:1", "#note-2:2"), links(text[0]))
        assertTrue("years untouched", text[0].plain().contains("В 1805 году, в 1805-1812."))
        assertEquals(listOf("#note-3:3", "#note-4:4"), links(text[1]))
        assertEquals("-- Charmant,3 -- сказала она. Vicomte4 пришёл.", text[1].plain())
    }

    @Test
    fun notesGetIds() {
        val notesSection = parse("<section><p>Mot.1</p></section>$notes").mainBody!!.sections.last()
        assertEquals(listOf("note-1", "note-2", "note-3", "note-4"), notesSection.content.map { (it as Paragraph).id })
    }

    @Test
    fun missingReferencesAreSkipped() {
        val book = parse("<section><p>a.1 b.3 c.4 d.99</p></section>$notes")
        assertEquals(listOf("#note-1:1", "#note-3:3", "#note-4:4"), links(book.mainBody!!.sections[0].content[0] as Paragraph))
    }

    @Test
    fun bookWithoutNotesSectionIsUnchanged() {
        val book = parse("<section><p>H2O and mot.1</p></section><section><title><p>Глава 2</p></title><p> 1 text</p></section>")
        val p = book.mainBody!!.sections[0].content[0] as Paragraph
        assertEquals(listOf(Text("H2O and mot.1")), p.inlines)
    }

    @Test
    fun realNoteLinksAreLeftAlone() {
        val xml = """<FictionBook xmlns:l="http://www.w3.org/1999/xlink"><body><section><p>Mot<a l:href="#n1" type="note">[1]</a>, 2 x.3</p></section>
            $notes</body></FictionBook>"""
        val p = PullFb2Parser().parse(xml.byteInputStream()).mainBody!!.sections[0].content[0] as Paragraph
        assertEquals(listOf("#n1:[1]"), links(p))
        assertTrue((p.inlines.last() as Text).text.endsWith("x.3"))
    }

    @Test
    fun libRuStyleWithNonBreakingSpaces() {
        // az.lib.ru starts every paragraph with a non-breaking space (U+00A0).
        val nb = "\u00A0"
        val book = parse(
            "<section><p>$nb-- Charmant,1 -- сказала она.</p></section>" +
                "<section><title><p>Примечания</p></title><p>${nb}1 Прелестно,</p></section>",
        )
        val p = book.mainBody!!.sections[0].content[0] as Paragraph
        assertEquals(listOf("#note-1:1"), links(p))
        assertEquals("-- Charmant,1 -- сказала она.", p.plain()) // leading NBSP trimmed
        assertEquals("note-1", (book.mainBody!!.sections[1].content[0] as Paragraph).id)
    }

    @Test
    fun numberingMayStartAboveOne() {
        // War and Peace vol. 4 continues the numbering of earlier volumes.
        val book = parse(
            "<section><p>Sire!917 Он сказал 1 слово.918 Год 1812.</p></section>" +
                "<section><title><p>Примечания</p></title><p> 917 Государь!</p><p> 918 x</p></section>",
        )
        assertEquals(listOf("#note-917:917", "#note-918:918"), links(book.mainBody!!.sections[0].content[0] as Paragraph))
    }

    @Test
    fun referenceAfterTypewriterDashButNotAfterHyphen() {
        val book = parse("<section><p>heureuse... --1 послышались, 1805-2 годы</p></section>$notes")
        assertEquals(listOf("#note-1:1"), links(book.mainBody!!.sections[0].content[0] as Paragraph))
    }
}
