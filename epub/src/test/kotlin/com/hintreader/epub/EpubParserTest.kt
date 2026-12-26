package com.hintreader.epub

import com.hintreader.book.Block
import com.hintreader.book.Book
import com.hintreader.book.BookParseException
import com.hintreader.book.Cite
import com.hintreader.book.EmptyLine
import com.hintreader.book.Image
import com.hintreader.book.ImagePolicy
import com.hintreader.book.Inline
import com.hintreader.book.Link
import com.hintreader.book.Paragraph
import com.hintreader.book.ParseOptions
import com.hintreader.book.Poem
import com.hintreader.book.ProtectedBookException
import com.hintreader.book.Section
import com.hintreader.book.Styled
import com.hintreader.book.Text
import com.hintreader.book.Title
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EpubParserTest {

    private fun <T> withFile(data: ByteArray, block: (File) -> T): T {
        val file = File.createTempFile("test", ".epub")
        try {
            file.writeBytes(data)
            return block(file)
        } finally {
            file.delete()
        }
    }

    private fun parse(data: ByteArray, options: ParseOptions = ParseOptions()): Book = withFile(data) { EpubParser().parse(it, options) }

    /** Content of the only section of a book with one chapter. */
    private fun blocks(body: String, css: String? = null): List<Block> =
        parse(epubOf(chapter(body), css = css)).mainBody!!.sections.single().content

    private fun List<Inline>.text(): String = joinToString("") {
        when (it) {
            is Text -> it.text
            is Styled -> it.children.text()
            is Link -> it.children.text()
            else -> ""
        }
    }

    private fun Title?.text() = this?.paragraphs?.joinToString("|") { it.inlines.text() }

    /** "title or name(children, text)" of every section. */
    private fun outline(sections: List<Block>): String = sections.joinToString(" ") {
        when (it) {
            is Section -> "${it.title.text() ?: "~${it.contentsName}"}(${outline(it.content)})"
            is Paragraph -> it.inlines.text()
            else -> it::class.simpleName!!
        }
    }

    private fun links(book: Book): List<Link> {
        val found = mutableListOf<Link>()
        fun inline(list: List<Inline>): Unit = list.forEach {
            if (it is Link) found += it
            if (it is Styled) inline(it.children)
        }
        fun walk(block: Block): Unit = when (block) {
            is Section -> block.content.forEach(::walk)
            is Paragraph -> inline(block.inlines)
            else -> Unit
        }
        book.mainBody!!.sections.forEach(::walk)
        return found
    }

    // ---- description, cover, protection -------------------------------------------------

    @Test
    fun descriptionIsRead() {
        val d = parse(
            epubOf(
                chapter("<p>x</p>"),
                metadata = """<dc:title id="s">Sub</dc:title><dc:title id="t">Main</dc:title><meta refines="#t" property="title-type">main</meta>
                    <dc:creator id="a">Stevenson, Robert Louis</dc:creator><dc:creator opf:role="trl">Anna Hansen</dc:creator>
                    <dc:contributor opf:role="ill">Louis Rhead</dc:contributor><dc:subject>Pirates -- Fiction</dc:subject>
                    <dc:language>en</dc:language><dc:publisher>P</dc:publisher><dc:date>1883-05-01</dc:date>
                    <dc:description>&lt;p&gt;One &amp;amp; two.&lt;/p&gt;&lt;p&gt;Three.&lt;/p&gt;</dc:description>
                    <meta name="calibre:series" content="Sea"/><meta name="calibre:series_index" content="2.0"/>""",
            ),
        ).description
        assertEquals("Main", d.title)
        assertEquals(listOf("Robert Louis Stevenson"), d.authors.map { it.displayName })
        assertEquals(listOf("Anna Hansen"), d.translators.map { it.displayName })
        assertEquals(listOf("Pirates -- Fiction"), d.genres)
        assertEquals("en", d.language)
        assertEquals("1883", d.publishYear)
        assertEquals("Sea" to 2, d.sequence!!.name to d.sequence!!.number)
        assertEquals("One & two. Three.", outline(d.annotation))
    }

    @Test
    fun coverIsReadWithoutTheText() = withFile(epubOf(chapter("<p>x</p>"), cover = byteArrayOf(1, 2), files = mapOf("a.png" to byteArrayOf(3)))) { file ->
        val book = EpubParser().parse(file, ParseOptions(readText = false, images = ImagePolicy.CoverOnly))
        assertEquals(emptyList<Any>(), book.bodies)
        assertEquals(setOf("OEBPS/images/cover.jpg"), book.images.keys)
        assertArrayEquals(byteArrayOf(1, 2), book.coverImage!!.read())
    }

    @Test
    fun pictureOnTheFirstPageIsTheCoverIfNoneIsNamed() = withFile(
        epubOf(chapter("""<div><svg xmlns:xlink="http://www.w3.org/1999/xlink"><image xlink:href="a.png"/></svg></div>"""), chapter("<p>x</p>"), files = mapOf("a.png" to byteArrayOf(3))),
    ) { file ->
        for (readText in listOf(true, false)) {
            assertArrayEquals(byteArrayOf(3), EpubParser().parse(file, ParseOptions(readText)).coverImage!!.read())
        }
    }

    @Test
    fun coverPageIsNotRepeatedInTheText() {
        val book = parse(epubOf(chapter("""<img src="images/cover.jpg"/>"""), chapter("<p>x</p>"), cover = byteArrayOf(1)))
        assertEquals("~null(x)", outline(book.mainBody!!.sections))
    }

    @Test
    fun protectedBookIsRefusedAndObfuscatedFontsAreNot() {
        assertThrows(ProtectedBookException::class.java) { parse(epubOf(chapter("<p>x</p>"), encryption = "http://www.w3.org/2001/04/xmlenc#aes128-cbc")) }
        parse(epubOf(chapter("<p>x</p>"), encryption = "http://www.idpf.org/2008/embedding"))
    }

    @Test
    fun filesThatAreNotEpubAreRefused() {
        assertThrows(BookParseException::class.java) { parse("not a zip".toByteArray()) }
        assertFalse(withFile("not a zip".toByteArray(), EpubParser::accepts))
        assertTrue(withFile(epubOf(chapter("<p>x</p>")), EpubParser::accepts))
    }

    // ---- chapters -----------------------------------------------------------------------

    @Test
    fun chaptersFollowTheContentsWithTheirLevels() {
        val book = parse(
            epubOf(
                chapter("<p>Imprint</p>"),
                chapter("""<h1 id="p">Part One</h1><h2 id="a">I</h2><h3>The Sea</h3><p>a</p>"""),
                chapter("<p>a2</p>"),
                chapter("""<p>b</p><h2>Inner</h2><p>b2</p>"""),
                nav = """<ol><li><a href="c2.xhtml#p">Part One</a><ol><li><a href="c2.xhtml#a">I The Sea</a></li><li><a href="c4.xhtml">Two</a></li></ol></li></ol>""",
            ),
        )
        // c3 is not in the contents: it continues the chapter before it. c4 has a name but no heading.
        assertEquals("~null(Imprint) Part One(I|The Sea(a a2) ~Two(b Title b2))", outline(book.mainBody!!.sections))
    }

    @Test
    fun ncxIsUsedWithoutNav() {
        val book = parse(
            epubOf(
                chapter("<h1>One</h1><p>a</p>"), chapter("<h1>Two</h1><p>b</p>"),
                ncx = """<navPoint><navLabel><text>1</text></navLabel><content src="c1.xhtml"/><navPoint><navLabel><text>2</text></navLabel><content src="c2.xhtml"/></navPoint></navPoint>""",
            ),
        )
        assertEquals("One(a Two(b))", outline(book.mainBody!!.sections))
    }

    @Test
    fun headingsMakeChaptersWithoutContents() {
        val book = parse(epubOf(chapter("<h1>Book</h1><h2>One</h2><p>a</p><h2>Two</h2><p>b</p>")))
        assertEquals("Book(One(a) Two(b))", outline(book.mainBody!!.sections))
    }

    // ---- text ---------------------------------------------------------------------------

    @Test
    fun textOutsideParagraphsIsKept() {
        assertEquals("a b c d", outline(blocks("a<div>b<p>c</p>d</div>")))
        assertEquals("a b c", outline(blocks("<span>a<p>b</p>c</span>")))
        assertEquals("x • one • two 3. three", outline(blocks("<p>x</p><ul><li>one</li><li><p>two</p></li></ul><ol start=\"3\"><li>three</li></ol>")))
    }

    @Test
    fun printedPageNumbersAndHiddenPartsAreNotText() {
        assertEquals("one two", outline(blocks("""<p>one <span epub:type="pagebreak" id="p2">172</span>two</p><div role="doc-pagebreak">173</div>""")))
        assertEquals("One Two", outline(blocks("""<nav><ol><li>One</li><li>Two</li></ol></nav><nav hidden="hidden"><ol><li>1</li></ol></nav>""")))
    }

    @Test
    fun emphasisFromTagsAndClasses() {
        val css = ".it, p.x { font-style: italic } .b { font-weight: 700 } h1 .big { font-weight: bold }"
        val p = blocks("""<p>a <i>b</i> <span class="it">c</span> <span class="b">d</span> <span style="font-style:italic">e</span></p>""", css).single() as Paragraph
        assertEquals(
            listOf("b" to Styled.Style.Emphasis, "c" to Styled.Style.Emphasis, "d" to Styled.Style.Strong, "e" to Styled.Style.Emphasis),
            p.inlines.filterIsInstance<Styled>().map { it.children.text() to it.style },
        )
    }

    @Test
    fun quotesVerseAndBreaks() {
        val quote = blocks("<blockquote><p>q</p></blockquote>").single() as Cite
        assertEquals("q", outline(quote.content))
        val poem = blocks("""<div class="poem"><div class="stanza"><div>a</div><div>b</div></div><div class="stanza"><div>c</div></div></div>""").single() as Poem
        assertEquals(listOf("a|b", "c"), poem.stanzas.map { s -> s.verses.joinToString("|") { it.inlines.text() } })
        assertEquals("one two", outline(blocks("<p>one<br/>two</p>")))
        assertEquals(4, (blocks("<p>a<br/>b<br/>c<br/>d</p>").single() as Poem).stanzas.single().verses.size)
        assertEquals(listOf("Paragraph", "EmptyLine", "Paragraph"), blocks("<p>a</p><hr/><p>b</p>").map { it::class.simpleName })
        assertTrue(EmptyLine in blocks("<p>a</p><hr/><p>b</p>"))
    }

    @Test
    fun brokenMarkupAndUndeclaredEntitiesKeepTheText() {
        assertEquals("a\u00A0b — c", outline(blocks("<p>a&nbsp;b &mdash; c</p>")))
        val text = outline(blocks("<p>one <b>two</p><p>three</p>"))
        assertTrue(text, listOf("one", "two", "three").all { it in text })
    }

    // ---- pictures -----------------------------------------------------------------------

    @Test
    fun bookOfOnePictureIsShown() {
        val book = parse(epubOf(chapter("""<img src="a.png"/>"""), files = mapOf("a.png" to byteArrayOf(1))))
        assertEquals("~null(Image)", outline(book.mainBody!!.sections))
    }

    @Test
    fun enlargedCopiesOfPicturesAreNotPages() {
        val pictures = mapOf("a.png" to byteArrayOf(1), "big.png" to byteArrayOf(2))
        val book = parse(epubOf(chapter("""<p>t</p><div><a href="c2.xhtml"><img src="a.png"/></a></div>"""), chapter("""<img src="big.png"/>"""), files = pictures))
        assertEquals("~null(t Image)", outline(book.mainBody!!.sections))
    }

    @Test
    fun drawnInitialIsALetterOfTheText() {
        assertEquals("Once", outline(blocks("""<p><img src="o.png" alt="O"/>nce</p>""")))
        val image = blocks("""<p><img src="a.png" alt="A ship"/></p><p>x</p>""").first() as Image
        assertEquals("OEBPS/a.png" to "A ship", image.imageId to image.alt)
        assertNull(image.title)
    }

    // ---- links and notes ----------------------------------------------------------------

    @Test
    fun footnoteMarksAreRecognisedAndWaysBackAreNot() {
        val book = parse(
            epubOf(
                chapter("""<p id="r1">a<a href="c2.xhtml#n1"><sup>1</sup></a> b<a href="c2.xhtml#n2">[2]</a> c<a epub:type="noteref" href="c2.xhtml#n3">note</a> see <a href="c2.xhtml#n1">there</a></p>"""),
                chapter("""<p id="n1"><a href="c1.xhtml#r1">[1]</a> N1</p><p id="n2">N2</p><p><a id="n3"/>N3</p>"""),
            ),
        )
        assertEquals(listOf(true, true, true, false, false), links(book).map { it.isNote })
        val ids = book.mainBody!!.sections.flatMap { it.content }.filterIsInstance<Paragraph>().mapNotNull { it.id }.map { "#$it" }
        assertTrue(links(book).all { it.href in ids })
    }

    @Test
    fun noteMarksAreNotRaisedTwice() {
        val book = parse(epubOf(chapter("""<p>a<a href="#n"><sup>1</sup></a> b<sup><a href="#n">1</a></sup> c<sup>2</sup></p><p id="n">N</p>""")))
        val inlines = (book.mainBody!!.sections.single().content.first() as Paragraph).inlines
        assertEquals(listOf(listOf(Text("1")), listOf(Text("1"))), inlines.filterIsInstance<Link>().map { it.children })
        assertEquals("2", inlines.filterIsInstance<Styled>().single().children.text())
    }

    @Test
    fun pageNumbersOfAnIndexAreNotNotes() {
        val book = parse(epubOf(chapter("""<p>Ships, <a href="c2.xhtml#page_12">[12]</a></p>"""), chapter("""<p id="page_12">x</p>""")))
        assertEquals(listOf(false), links(book).map { it.isNote })
    }

    @Test
    fun externalLinksAreKept() {
        val link = links(parse(epubOf(chapter("""<p><a href="https://example.org/">x</a></p>""")))).single()
        assertEquals("https://example.org/" to false, link.href to link.isNote)
    }
}
