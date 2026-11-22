package com.hintreader.app.reader.style

import com.hintreader.fb2.PullFb2Parser
import com.hintreader.fb2.model.Fb2Book
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockStylerTest {

    private fun parse(xml: String): Fb2Book = PullFb2Parser().parse(xml.byteInputStream())
    private fun parseResource(name: String): Fb2Book =
        PullFb2Parser().parse(javaClass.classLoader!!.getResourceAsStream(name)!!)

    private fun doc(body: String, extra: String = "") =
        """<FictionBook xmlns:l="http://www.w3.org/1999/xlink"><description><title-info><book-title>T</book-title></title-info></description>""" +
            """<body>$body</body>$extra</FictionBook>"""

    private val constructs: StyledBook = BlockStyler().style(parseResource("constructs.fb2"))

    private fun StyledBook.texts(role: Role) = blocks.filter { it.role == role }.map { (it as TextBlock).text }

    // ---- reading order of the full fixture --------------------------------------------

    @Test
    fun readingOrderOfConstructsFixture() {
        val summary = constructs.blocks.map { b ->
            when (b) {
                is TextBlock -> "${b.role}:${b.text.take(20)}"
                is ImageBlock -> "${b.role}:#${b.binaryId}"
                is SpacerBlock -> "${b.role}"
            }
        }
        assertEquals(
            listOf(
                "Cover:#cover.jpg",
                "Image:#body.png",
                "BookTitle:Book Title",
                "EmptyLine",
                "BookTitle:Second line",
                "EpigraphText:Body epigraph",
                "TextAuthor:Someone",
                "SectionTitle:Chapter One",
                "EpigraphText:Section epigraph",
                "Verse:Epigraph verse",
                "TextAuthor:Poet",
                "Paragraph:Text with bold, ital",
                "Subtitle:A subtitle",
                "EmptyLine",
                "PoemTitle:Poem Title",
                "Verse:First verse",
                "Verse:Second verse",
                "StanzaTitle:II",
                "Verse:Third verse",
                "TextAuthor:A. Poet",
                "PoemDate:1830",
                "CiteText:Quoted text",
                "TextAuthor:Quoted author",
                "Image:#pic.png",
                "TableCell:H",
                "TableCell:D",
                "SectionTitle:Nested",
                "Paragraph:Nested text",
                "SectionTitle:1",
                "Paragraph:Note text",
            ),
            summary,
        )
    }

    @Test
    fun pageBreaks() {
        val breaks = constructs.blocks.withIndex().filter { it.value.style.pageBreakBefore }.map { it.index }
        // after the cover page, before chapter 1, before the notes body
        assertEquals(listOf(1, 7, 28), breaks)
        assertFalse(constructs.blocks.first().style.pageBreakBefore)
    }

    @Test
    fun tocAndAnchors() {
        assertEquals(
            listOf(TocEntry("Chapter One", 1, 7), TocEntry("Nested", 2, 26), TocEntry("1", 2, 28)),
            constructs.toc,
        )
        assertEquals(7, constructs.anchors["ch1"])
        assertEquals(26, constructs.anchors["ch1.1"])
        assertEquals(21, constructs.anchors["c1"])
        assertEquals(28, constructs.anchors["n1"])
    }

    // ---- styles -------------------------------------------------------------------------

    @Test
    fun paragraphIsJustifiedWithIndent() {
        val p = constructs.blocks.first { it.role == Role.Paragraph }.style
        assertEquals(Align.Justify, p.align)
        assertEquals(1.5f, p.firstLineIndentEm)
        assertEquals(0f, p.marginStartEm)
    }

    @Test
    fun titlesAreCenteredBoldAndKeptWithNext() {
        val title = constructs.blocks.first { it.role == Role.SectionTitle }.style
        assertEquals(Align.Center, title.align)
        assertTrue(title.bold)
        assertTrue(title.keepWithNext)
        assertTrue(title.fontScale > 1f)
        val nested = constructs.blocks.filter { it.role == Role.SectionTitle }[1].style
        assertTrue("nested title is smaller", nested.fontScale < title.fontScale)
    }

    @Test
    fun epigraphIsIndentedItalicWithRightAlignedAuthor() {
        val text = constructs.blocks.first { it.role == Role.EpigraphText }.style
        assertTrue(text.italic)
        assertEquals(Stylesheet.EPIGRAPH_INDENT_EM, text.marginStartEm)
        val author = constructs.blocks.first { it.role == Role.TextAuthor }.style
        assertEquals(Align.End, author.align)
        assertEquals(Stylesheet.EPIGRAPH_INDENT_EM, author.marginStartEm)
        assertEquals("space after the whole epigraph", Stylesheet.EPIGRAPH_SPACE_AFTER_EM, author.spaceAfterEm)
    }

    @Test
    fun poemInsideEpigraphAccumulatesIndent() {
        val verse = constructs.blocks.first { it is TextBlock && it.text == "Epigraph verse" }.style
        assertEquals(Stylesheet.EPIGRAPH_INDENT_EM + Stylesheet.POEM_INDENT_EM, verse.marginStartEm)
        assertTrue(verse.italic)
    }

    @Test
    fun poemVersesIndentedAndStanzasSeparated() {
        val verses = constructs.blocks.filter { it is TextBlock && it.role == Role.Verse && !it.style.italic }
        assertEquals(3, verses.size)
        verses.forEach {
            assertEquals(Stylesheet.POEM_INDENT_EM, it.style.marginStartEm)
            assertEquals(Align.Start, it.style.align)
            assertEquals(0f, it.style.firstLineIndentEm)
        }
        assertEquals("gap after first stanza", Stylesheet.STANZA_GAP_EM, verses[1].style.spaceAfterEm)
        assertEquals("space before poem", Stylesheet.POEM_SPACE_EM, constructs.blocks.first { it.role == Role.PoemTitle }.style.spaceBeforeEm)
        assertEquals("space after poem", Stylesheet.POEM_SPACE_EM, constructs.blocks.first { it.role == Role.PoemDate }.style.spaceAfterEm)
    }

    @Test
    fun citeIndentedOnBothSides() {
        val cite = constructs.blocks.first { it.role == Role.CiteText }.style
        assertEquals(Stylesheet.CITE_INDENT_EM, cite.marginStartEm)
        assertEquals(Stylesheet.CITE_INDENT_EM, cite.marginEndEm)
        assertFalse(cite.italic)
    }

    @Test
    fun multiLineTitleSpacingOnlyAtEnds() {
        val lines = constructs.blocks.subList(2, 5)
        assertEquals(Stylesheet.bookTitle.spaceAfterEm, lines.last().style.spaceAfterEm)
        assertEquals(0f, lines.first().style.spaceAfterEm)
    }

    // ---- inline spans -------------------------------------------------------------------

    @Test
    fun inlineSpans() {
        val p = constructs.blocks.first { it.role == Role.Paragraph } as TextBlock
        fun spanText(style: SpanStyle) = p.spans.filter { it.style == style }.map { p.text.substring(it.start, it.end) }
        assertEquals(listOf("bold", "nested"), spanText(SpanStyle.Bold))
        assertEquals(listOf("italic", "nested"), spanText(SpanStyle.Italic))
        assertEquals(listOf("struck"), spanText(SpanStyle.Strikethrough))
        assertEquals(listOf("2"), spanText(SpanStyle.Subscript))
        assertEquals(listOf("2"), spanText(SpanStyle.Superscript))
        assertEquals(listOf("code()"), spanText(SpanStyle.Monospace))
        assertEquals(listOf("[1]"), spanText(SpanStyle.Link("#n1", isNote = true)))
    }

    @Test
    fun flattenOrdersOuterSpanFirst() {
        val book = parse(doc("<section><p><emphasis>a <strong>b</strong></emphasis></p></section>"))
        val p = BlockStyler().style(book).blocks.single() as TextBlock
        assertEquals("a b", p.text)
        assertEquals(listOf(Span(0, 3, SpanStyle.Italic), Span(2, 3, SpanStyle.Bold)), p.spans)
    }

    // ---- edge cases ---------------------------------------------------------------------

    @Test
    fun noCoverNoLeadingPageBreak() {
        val book = parse(doc("<section><title><p>One</p></title><p>a</p></section><section><title><p>Two</p></title><p>b</p></section>"))
        val styled = BlockStyler().style(book)
        assertEquals(listOf("One", "a", "Two", "b"), styled.blocks.map { (it as TextBlock).text })
        assertEquals(listOf(false, false, true, false), styled.blocks.map { it.style.pageBreakBefore })
    }

    @Test
    fun coverWithoutBinaryIsSkipped() {
        val xml = """<FictionBook xmlns:l="http://www.w3.org/1999/xlink"><description><title-info><book-title>T</book-title>""" +
            """<coverpage><image l:href="#missing"/></coverpage></title-info></description><body><section><p>a</p></section></body></FictionBook>"""
        val styled = BlockStyler().style(parse(xml))
        assertEquals(listOf(Role.Paragraph), styled.blocks.map { it.role })
    }

    @Test
    fun emptyParagraphBecomesSpacerAndExternalImageIsDropped() {
        val styled = BlockStyler().style(parse(doc("""<section><p>a</p><p> </p><image l:href="http://x/y.png"/><p>b</p></section>""")))
        assertEquals(listOf(Role.Paragraph, Role.EmptyLine, Role.Paragraph), styled.blocks.map { it.role })
    }

    @Test
    fun notesBodyWithoutTitleStillStartsNewPage() {
        val styled = BlockStyler().style(
            parse(doc("<section><p>main</p></section>", extra = """<body name="notes"><section id="n1"><p>note</p></section></body>""")),
        )
        assertEquals(listOf("main", "note"), styled.texts(Role.Paragraph))
        assertTrue(styled.blocks[1].style.pageBreakBefore)
        assertEquals(1, styled.anchors["n1"])
    }

    @Test
    fun notesStartMarksTheEndOfTheMainText() {
        val withNotes = BlockStyler().style(
            parse(doc("<section><p>main</p></section>", extra = """<body name="notes"><section id="n1"><p>note</p></section></body>""")),
        )
        assertEquals(1, withNotes.notesStart)
        val without = BlockStyler().style(parse(doc("<section><p>a</p><p>b</p></section>")))
        assertEquals(without.blocks.size, without.notesStart)
    }

    @Test
    fun noTextIsLost() {
        // Every non-empty paragraph/verse of the fixture appears in exactly one text block.
        val all = constructs.blocks.filterIsInstance<TextBlock>().joinToString("\n") { it.text }
        for (expected in listOf("Body epigraph", "Section epigraph", "Epigraph verse", "A subtitle", "Third verse", "Quoted author", "Nested text", "Note text", "1830")) {
            assertEquals(expected, 1, Regex(Regex.escape(expected)).findAll(all).count())
        }
    }

    @Test
    fun emptyLinesAroundTitleAreDropped() {
        val styled = BlockStyler().style(parse(doc("<section><title><empty-line/><p>I.</p><empty-line/></title><p>text</p></section>")))
        assertEquals(listOf(Role.SectionTitle, Role.Paragraph), styled.blocks.map { it.role })
        assertEquals(0, styled.toc.single().blockIndex)
    }

    // ---- chapter names for placeholder titles (B-3) -----------------------------------

    private fun story(title: String, lead: String) =
        "<section><title><p>$title</p></title><empty-line/><p></p><empty-line/>$lead<empty-line/><p>Текст рассказа.</p></section>"

    @Test
    fun repeatedPlaceholderTitlesAreNamedByTheBoldLeadParagraph() {
        val book = BlockStyler().style(parse(doc(
            story("Примечания", "<p><strong>САПОГИ</strong></p>") +
                story("Примечания", "<p><strong>Стража под стражей. <emphasis>(Сценка)</emphasis></strong></p>") +
                story("Примечания", "<p><strong>НЕРВЫ</strong></p>"),
        )))
        assertEquals(listOf("САПОГИ", "Стража под стражей. (Сценка)", "НЕРВЫ"), book.toc.map { it.title })
        assertEquals("the page still shows the file's title", 3, book.texts(Role.SectionTitle).count { it == "Примечания" })
        assertEquals("НЕРВЫ", book.chapterAt(book.blocks.lastIndex))
    }

    @Test
    fun distinctTitlesOrNonBoldLeadsAreKept() {
        val two = BlockStyler().style(parse(doc(story("Примечания", "<p><strong>А</strong></p>") + story("Примечания", "<p><strong>Б</strong></p>"))))
        assertEquals("fewer than 3 equal titles", listOf("Примечания", "Примечания"), two.toc.map { it.title })
        val plain = BlockStyler().style(parse(doc((1..3).joinToString("") { story("* * *", "<p>Обычный абзац $it.</p>") })))
        assertEquals("lead paragraph not bold", List(3) { "* * *" }, plain.toc.map { it.title })
        val mixed = BlockStyler().style(parse(doc((1..3).joinToString("") { story("* * *", "<p><strong>Жирное</strong> и обычное.</p>") })))
        assertEquals("lead paragraph only partly bold", List(3) { "* * *" }, mixed.toc.map { it.title })
    }
}
