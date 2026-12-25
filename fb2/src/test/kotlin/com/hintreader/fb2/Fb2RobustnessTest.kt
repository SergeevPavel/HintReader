package com.hintreader.fb2

import com.hintreader.book.BookParseException
import com.hintreader.book.Paragraph
import com.hintreader.book.Poem
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Fb2RobustnessTest {

    private val parser = PullFb2Parser()

    private fun parse(xml: String, charset: Charset = Charsets.UTF_8) = parser.parse(xml.toByteArray(charset).inputStream())

    private fun firstSection(xml: String) = parse(xml).mainBody!!.sections.first()

    // ---- encodings -------------------------------------------------------------------

    private val russian = "Война и мир — «тест»"

    @Test
    fun windows1251() {
        assertEquals(russian, parse(fb2("", "windows-1251", russian), Charset.forName("windows-1251")).description.title)
    }

    @Test
    fun koi8R() {
        val title = "Война и мир" // KOI8-R has no typographic dashes/quotes
        assertEquals(title, parse(fb2("", "KOI8-R", title), Charset.forName("KOI8-R")).description.title)
    }

    @Test
    fun utf16WithBOM() {
        // Charsets.UTF_16 writes a big-endian BOM.
        assertEquals(russian, parse(fb2("", "UTF-16", russian), Charsets.UTF_16).description.title)
    }

    @Test
    fun utf8WithoutDeclaration() {
        val xml = fb2("", title = russian).substringAfter("?>")
        assertEquals(russian, parse(xml).description.title)
    }

    // ---- zip -------------------------------------------------------------------------

    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, content) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun fb2ZipPicksTheFb2Entry() {
        val bytes = zip("readme.txt" to "hello", "dir/book.FB2" to fb2("<p>Zipped</p>", title = "Zip"))
        val book = parser.parse(bytes.inputStream())
        assertEquals("Zip", book.description.title)
        assertEquals("Zipped", (book.mainBody!!.sections.single().content.single() as Paragraph).plain())
    }

    @Test(expected = BookParseException::class)
    fun zipWithoutFb2Fails() {
        parser.parse(zip("readme.txt" to "hello").inputStream())
    }

    // ---- lenient markup --------------------------------------------------------------

    @Test
    fun htmlEntitiesAreResolved() {
        val p = firstSection(fb2("<p>a&nbsp;b &mdash; &laquo;c&raquo;&hellip;</p>")).content.single() as Paragraph
        assertEquals("a b — «c»…", p.plain())
    }

    @Test
    fun strayTextInSectionBecomesAParagraph() {
        val content = firstSection(fb2("Loose text <p>Para</p>")).content
        assertEquals(listOf("Loose text", "Para"), content.map { (it as Paragraph).plain() })
    }

    @Test
    fun looseVersesInPoemFormAStanza() {
        val poem = firstSection(fb2("<poem><v>One</v><v>Two</v></poem>")).content.single() as Poem
        assertEquals(listOf("One", "Two"), poem.stanzas.single().verses.map { it.plain() })
    }

    @Test
    fun unknownInlineTagsKeepContentAndStyle() {
        val p = firstSection(fb2("<p>a <style name='x'><strong>b</strong> c</style></p>")).content.single() as Paragraph
        assertEquals("a b c", p.plain())
    }

    @Test
    fun whitespaceCollapsesAcrossSpansAndIsTrimmed() {
        val p = firstSection(fb2("<p>\n  one  <emphasis> two </emphasis>  three \n</p>")).content.single() as Paragraph
        assertEquals("one two three", p.plain())
    }

    @Test
    fun paragraphsDirectlyInBodyGoToAnImplicitSection() {
        val xml = fb2("").replace("<body><section></section></body>", "<body><p>Direct</p><section><p>S</p></section></body>")
        val sections = parse(xml).mainBody!!.sections
        assertEquals(2, sections.size)
        assertEquals("Direct", (sections[0].content.single() as Paragraph).plain())
    }

    @Test
    fun missingDescriptionGivesEmptyTitle() {
        val xml = """<FictionBook><body><section><p>x</p></section></body></FictionBook>"""
        val book = parse(xml)
        assertEquals("", book.description.title)
        assertTrue(book.bodies.isNotEmpty())
    }

    @Test
    fun corruptBinaryIsSkipped() {
        val xml = fb2("").replace("</FictionBook>", """<binary id="x" content-type="image/png">!!!not base64!!!</binary></FictionBook>""")
        assertTrue(parse(xml).images.isEmpty())
    }

    // ---- invalid input ---------------------------------------------------------------

    @Test(expected = BookParseException::class)
    fun truncatedDocumentFails() {
        parse(fb2("<p>never closed").substringBefore("</section>"))
    }

    @Test(expected = BookParseException::class)
    fun notXmlFails() {
        parse("not xml at all")
    }

    @Test(expected = BookParseException::class)
    fun emptyInputFails() {
        parse("")
    }

    @Test
    fun nonBreakingSpacesTrimmedAtParagraphEdgesOnly() {
        val p = firstSection(fb2("<p>\u00A0\u00A0a\u00A0b\u00A0</p>")).content.single() as Paragraph
        assertEquals("a\u00A0b", p.plain())
    }
}
