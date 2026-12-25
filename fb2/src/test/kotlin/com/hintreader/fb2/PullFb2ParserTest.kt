package com.hintreader.fb2

import com.hintreader.book.BookParseException
import com.hintreader.book.EmptyLine
import com.hintreader.book.Paragraph
import com.hintreader.book.Styled
import com.hintreader.book.Text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PullFb2ParserTest {

    private fun parse(resource: String) =
        PullFb2Parser().parse(javaClass.classLoader!!.getResourceAsStream(resource)!!)

    @Test
    fun parsesTitleInfo() {
        val book = parse("minimal.fb2")
        assertEquals("Test Book", book.description.title)
        assertEquals("Lev Tolstoy", book.description.authors.single().displayName)
        assertEquals("ru", book.description.language)
    }

    @Test
    fun parsesSectionContent() {
        val section = parse("minimal.fb2").bodies.single().sections.single()
        assertEquals(Text("Chapter 1"), section.title!!.paragraphs.single().inlines.single())

        val blocks = section.content
        assertEquals(4, blocks.size) // unknown-block is skipped
        val first = blocks[0] as Paragraph
        assertEquals(Styled(Styled.Style.Strong, listOf(Text("bold"))), first.inlines[1])
        assertEquals(EmptyLine, blocks[1])
        assertEquals(Paragraph.Kind.Subtitle, (blocks[2] as Paragraph).kind)
        assertTrue((blocks[3] as Paragraph).inlines.contains(Text("flattened")))
    }

    @Test
    fun parsesTranslatorsAndPublishInfo() {
        val xml = """<?xml version="1.0" encoding="UTF-8"?>
            <FictionBook xmlns="http://www.gribuser.ru/xml/fictionbook/2.0">
            <description>
              <title-info><book-title>T</book-title>
                <translator><first-name>Нора</first-name><last-name>Галь</last-name></translator>
                <translator><nickname></nickname></translator>
              </title-info>
              <publish-info><book-name>Ignored</book-name><publisher>Наука</publisher><city>М.</city><year> 1984 </year></publish-info>
            </description>
            <body><section><p>x</p></section></body></FictionBook>"""
        val description = PullFb2Parser().parse(xml.byteInputStream()).description
        assertEquals(listOf("Нора Галь"), description.translators.map { it.displayName })
        assertEquals("Наука", description.publisher)
        assertEquals("1984", description.publishYear)
        val minimal = parse("minimal.fb2").description
        assertTrue(minimal.translators.isEmpty())
        assertEquals(null, minimal.publisher)
    }

    @Test(expected = BookParseException::class)
    fun rejectsNonFb2Xml() {
        PullFb2Parser().parse("<html/>".byteInputStream())
    }
}
