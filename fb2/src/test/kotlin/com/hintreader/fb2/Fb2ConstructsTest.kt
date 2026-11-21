package com.hintreader.fb2

import com.hintreader.fb2.model.Cite
import com.hintreader.fb2.model.EmptyLine
import com.hintreader.fb2.model.Image
import com.hintreader.fb2.model.Link
import com.hintreader.fb2.model.Paragraph
import com.hintreader.fb2.model.Poem
import com.hintreader.fb2.model.Section
import com.hintreader.fb2.model.Sequence
import com.hintreader.fb2.model.Styled
import com.hintreader.fb2.model.Styled.Style
import com.hintreader.fb2.model.Table
import com.hintreader.fb2.model.Text
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Fb2ConstructsTest {

    private val book = PullFb2Parser().parse(resource("constructs.fb2"))
    private val main = book.mainBody!!
    private val chapter = main.sections.single()

    @Test
    fun titleInfo() {
        val d = book.description
        assertEquals("All Constructs", d.title)
        assertEquals(listOf("Alexander S. Pushkin", "Anon"), d.authors.map { it.displayName })
        assertEquals(listOf("poetry"), d.genres)
        assertEquals("en", d.language)
        assertEquals(Sequence("Test Series", 3), d.sequence)
        assertEquals("cover.jpg", d.coverImageId)
        val annotation = d.annotation.single() as Paragraph
        assertEquals(listOf(Text("Short "), Styled(Style.Emphasis, listOf(Text("annotation"))), Text(".")), annotation.inlines)
    }

    @Test
    fun bodyHeader() {
        assertEquals("body.png", main.image!!.binaryId)
        assertEquals(listOf("Book Title", "", "Second line"), main.title!!.paragraphs.map { it.plain() })
        val epigraph = main.epigraphs.single()
        assertEquals("Body epigraph", (epigraph.content.single() as Paragraph).plain())
        assertEquals("Someone", epigraph.textAuthors.single().plain())
    }

    @Test
    fun sectionHeader() {
        assertEquals("ch1", chapter.id)
        assertEquals(
            listOf(Text("Chapter "), Styled(Style.Strong, listOf(Text("One")))),
            chapter.title!!.paragraphs.single().inlines,
        )
        val epigraph = chapter.epigraphs.single()
        assertEquals(2, epigraph.content.size)
        assertTrue(epigraph.content[1] is Poem)
        assertEquals("Poet", epigraph.textAuthors.single().plain())
    }

    @Test
    fun inlineStylesWhitespaceAndLinks() {
        val p = chapter.content[0] as Paragraph
        assertEquals(
            "Text with bold, italic, struck, H2O, x2, code(), nested and a note[1].",
            p.plain(),
        )
        val styles = p.inlines.filterIsInstance<Styled>().map { it.style }
        assertEquals(
            listOf(Style.Strong, Style.Emphasis, Style.Strikethrough, Style.Sub, Style.Sup, Style.Code, Style.Emphasis),
            styles,
        )
        val nested = p.inlines.filterIsInstance<Styled>().last()
        assertEquals(Styled(Style.Strong, listOf(Text("nested"))), nested.children.single())
        val link = p.inlines.filterIsInstance<Link>().single()
        assertEquals("#n1", link.href)
        assertEquals("note", link.type)
    }

    @Test
    fun subtitleAndEmptyLine() {
        val subtitle = chapter.content[1] as Paragraph
        assertEquals(Paragraph.Kind.Subtitle, subtitle.kind)
        assertEquals("A subtitle", subtitle.plain())
        assertEquals(EmptyLine, chapter.content[2])
    }

    @Test
    fun poem() {
        val poem = chapter.content[3] as Poem
        assertEquals("Poem Title", poem.title!!.paragraphs.single().plain())
        assertEquals(2, poem.stanzas.size)
        assertEquals(listOf("First verse", "Second verse"), poem.stanzas[0].verses.map { it.plain() })
        assertEquals("II", poem.stanzas[1].subtitle!!.plain())
        assertEquals(listOf("Third verse"), poem.stanzas[1].verses.map { it.plain() })
        assertEquals("A. Poet", poem.textAuthors.single().plain())
        assertEquals("1830", poem.date)
    }

    @Test
    fun citeImageTableNestedSection() {
        val cite = chapter.content[4] as Cite
        assertEquals("c1", cite.id)
        assertEquals("Quoted text", (cite.content.single() as Paragraph).plain())
        assertEquals("Quoted author", cite.textAuthors.single().plain())

        val image = chapter.content[5] as Image
        assertEquals("pic.png", image.binaryId)
        assertEquals("A picture", image.alt)

        val table = chapter.content[6] as Table
        assertEquals(listOf(listOf("H"), listOf("D")), table.rows.map { row -> row.map { it.plain() } })

        val nested = chapter.content[7] as Section
        assertEquals("ch1.1", nested.id)
        assertEquals("Nested text", (nested.content.single() as Paragraph).plain())
        assertEquals(8, chapter.content.size)
    }

    @Test
    fun notesBodyIsSeparateFromMainText() {
        assertEquals(2, book.bodies.size)
        assertNull(main.name)
        val notes = book.noteBodies.single()
        assertEquals("n1", notes.sections.single().id)
    }

    @Test
    fun binaries() {
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5), book.coverImage!!.data)
        assertEquals("image/jpeg", book.coverImage!!.contentType)
        assertEquals(setOf("cover.jpg", "pic.png"), book.binaries.keys)
    }

    @Test
    fun metadataOnlyParseSkipsBodiesAndNonCoverBinaries() {
        val meta = PullFb2Parser().parse(
            resource("constructs.fb2"),
            Fb2ParseOptions(readBodies = false, binaries = BinaryPolicy.CoverOnly),
        )
        assertEquals("All Constructs", meta.description.title)
        assertTrue(meta.bodies.isEmpty())
        assertEquals(setOf("cover.jpg"), meta.binaries.keys)
    }
}
