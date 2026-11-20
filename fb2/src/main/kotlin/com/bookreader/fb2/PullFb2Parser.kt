package com.bookreader.fb2

import com.bookreader.fb2.model.Author
import com.bookreader.fb2.model.Block
import com.bookreader.fb2.model.Body
import com.bookreader.fb2.model.Description
import com.bookreader.fb2.model.EmptyLine
import com.bookreader.fb2.model.Fb2Book
import com.bookreader.fb2.model.Inline
import com.bookreader.fb2.model.Paragraph
import com.bookreader.fb2.model.Section
import com.bookreader.fb2.model.Styled
import com.bookreader.fb2.model.Text
import com.bookreader.fb2.model.Title
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream

/**
 * Streaming recursive-descent FB2 parser built on [XmlPullParser]
 * (built into Android; provided by kxml2 in JVM tests).
 *
 * SCAFFOLD: handles description/title-info basics, sections, titles, paragraphs,
 * subtitles, empty lines, strong and emphasis. The remaining constructions
 * (images/binaries, epigraphs, poems, cites, links, notes, tables, ...) are
 * Milestone #1 tasks — see docs/milestones/M1.md (T1). Unknown elements are skipped
 * at block level and flattened to text at inline level, so parsing never fails on them.
 */
class PullFb2Parser(
    private val factory: XmlPullParserFactory = XmlPullParserFactory.newInstance().apply {
        isNamespaceAware = true
    },
) : Fb2Parser {

    override fun parse(input: InputStream): Fb2Book {
        val xml = factory.newPullParser()
        try {
            // null encoding => detect from BOM / XML declaration (FB2 is often windows-1251).
            xml.setInput(input, null)
            xml.nextTag()
            if (xml.name != "FictionBook") throw Fb2ParseException("Root element is <${xml.name}>, expected <FictionBook>")
            return readFictionBook(xml)
        } catch (e: XmlPullParserException) {
            throw Fb2ParseException("Malformed FB2: ${e.message}", e)
        }
    }

    private fun readFictionBook(xml: XmlPullParser): Fb2Book {
        var description = Description(title = "")
        val bodies = mutableListOf<Body>()
        forEachChild(xml) { name ->
            when (name) {
                "description" -> description = readDescription(xml)
                "body" -> bodies += readBody(xml)
                else -> skip(xml)
            }
        }
        return Fb2Book(description, bodies, binaries = emptyMap())
    }

    // ---- description ----------------------------------------------------------------

    private fun readDescription(xml: XmlPullParser): Description {
        var result = Description(title = "")
        forEachChild(xml) { name ->
            if (name == "title-info") result = readTitleInfo(xml) else skip(xml)
        }
        return result
    }

    private fun readTitleInfo(xml: XmlPullParser): Description {
        var title = ""
        val authors = mutableListOf<Author>()
        val genres = mutableListOf<String>()
        var lang: String? = null
        forEachChild(xml) { name ->
            when (name) {
                "book-title" -> title = readText(xml)
                "author" -> authors += readAuthor(xml)
                "genre" -> genres += readText(xml)
                "lang" -> lang = readText(xml)
                else -> skip(xml)
            }
        }
        return Description(title = title, authors = authors, genres = genres, language = lang)
    }

    private fun readAuthor(xml: XmlPullParser): Author {
        var author = Author()
        forEachChild(xml) { name ->
            when (name) {
                "first-name" -> author = author.copy(firstName = readText(xml))
                "middle-name" -> author = author.copy(middleName = readText(xml))
                "last-name" -> author = author.copy(lastName = readText(xml))
                "nickname" -> author = author.copy(nickname = readText(xml))
                else -> skip(xml)
            }
        }
        return author
    }

    // ---- body / sections ------------------------------------------------------------

    private fun readBody(xml: XmlPullParser): Body {
        val name = xml.getAttributeValue(null, "name")
        var title: Title? = null
        val sections = mutableListOf<Section>()
        forEachChild(xml) { tag ->
            when (tag) {
                "title" -> title = readTitle(xml)
                "section" -> sections += readSection(xml)
                else -> skip(xml)
            }
        }
        return Body(name = name, title = title, epigraphs = emptyList(), sections = sections)
    }

    private fun readSection(xml: XmlPullParser): Section {
        val id = xml.getAttributeValue(null, "id")
        var title: Title? = null
        val content = mutableListOf<Block>()
        forEachChild(xml) { tag ->
            when (tag) {
                "title" -> title = readTitle(xml)
                "section" -> content += readSection(xml)
                else -> readBlock(xml, tag)?.let(content::add)
            }
        }
        return Section(id, title, epigraphs = emptyList(), image = null, annotation = emptyList(), content = content)
    }

    private fun readTitle(xml: XmlPullParser): Title {
        val paragraphs = mutableListOf<Paragraph>()
        forEachChild(xml) { tag ->
            if (tag == "p") paragraphs += readParagraph(xml) else skip(xml)
        }
        return Title(paragraphs)
    }

    /** Reads a block element at the current START_TAG; returns null (and skips it) if unsupported. */
    private fun readBlock(xml: XmlPullParser, tag: String): Block? = when (tag) {
        "p" -> readParagraph(xml)
        "subtitle" -> readParagraph(xml, Paragraph.Kind.Subtitle)
        "empty-line" -> EmptyLine.also { skip(xml) }
        else -> null.also { skip(xml) }
    }

    // ---- inline content -------------------------------------------------------------

    private fun readParagraph(xml: XmlPullParser, kind: Paragraph.Kind = Paragraph.Kind.Normal): Paragraph {
        val id = xml.getAttributeValue(null, "id")
        return Paragraph(id, readInlines(xml), kind)
    }

    /** Reads mixed content until the END_TAG matching the current START_TAG. */
    private fun readInlines(xml: XmlPullParser): List<Inline> {
        val result = mutableListOf<Inline>()
        while (true) {
            when (xml.next()) {
                XmlPullParser.TEXT -> result += Text(xml.text)
                XmlPullParser.START_TAG -> {
                    val style = when (xml.name) {
                        "strong" -> Styled.Style.Strong
                        "emphasis" -> Styled.Style.Emphasis
                        else -> null
                    }
                    val children = readInlines(xml)
                    result += if (style != null) Styled(style, children) else children.flattenToText()
                }
                XmlPullParser.END_TAG -> return result
                XmlPullParser.END_DOCUMENT -> throw Fb2ParseException("Unexpected end of document")
            }
        }
    }

    private fun List<Inline>.flattenToText(): Text = Text(buildString { appendPlain(this@flattenToText) })

    private fun StringBuilder.appendPlain(inlines: List<Inline>) {
        for (inline in inlines) when (inline) {
            is Text -> append(inline.text)
            is Styled -> appendPlain(inline.children)
            is com.bookreader.fb2.model.Link -> appendPlain(inline.children)
            is com.bookreader.fb2.model.InlineImage -> Unit
        }
    }

    // ---- pull-parser helpers --------------------------------------------------------

    /** Invokes [onStart] for each direct child START_TAG; [onStart] must consume the element. */
    private inline fun forEachChild(xml: XmlPullParser, onStart: (String) -> Unit) {
        val depth = xml.depth
        while (true) {
            val event = xml.next()
            if (event == XmlPullParser.END_DOCUMENT) throw Fb2ParseException("Unexpected end of document")
            if (event == XmlPullParser.END_TAG && xml.depth == depth) return
            if (event == XmlPullParser.START_TAG) onStart(xml.name)
        }
    }

    private fun readText(xml: XmlPullParser): String = buildString {
        appendPlain(readInlines(xml))
    }.trim()

    private fun skip(xml: XmlPullParser) {
        var depth = 1
        while (depth > 0) {
            when (xml.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> throw Fb2ParseException("Unexpected end of document")
            }
        }
    }
}
