package com.hintreader.fb2

import com.hintreader.fb2.model.EmptyLine
import com.hintreader.fb2.model.Paragraph
import com.hintreader.fb2.model.Styled
import com.hintreader.fb2.model.Text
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

    @Test(expected = Fb2ParseException::class)
    fun rejectsNonFb2Xml() {
        PullFb2Parser().parse("<html/>".byteInputStream())
    }
}
