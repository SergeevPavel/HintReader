package com.hintreader.fb2

import com.hintreader.book.Author
import com.hintreader.book.Block
import com.hintreader.book.Body
import com.hintreader.book.Book
import com.hintreader.book.BookImage
import com.hintreader.book.BookParseException
import com.hintreader.book.BookParser
import com.hintreader.book.Cite
import com.hintreader.book.Description
import com.hintreader.book.EmptyLine
import com.hintreader.book.Epigraph
import com.hintreader.book.Image
import com.hintreader.book.ImagePolicy
import com.hintreader.book.Inline
import com.hintreader.book.InlineImage
import com.hintreader.book.Link
import com.hintreader.book.Paragraph
import com.hintreader.book.ParseOptions
import com.hintreader.book.Poem
import com.hintreader.book.Section
import com.hintreader.book.Sequence
import com.hintreader.book.Stanza
import com.hintreader.book.Styled
import com.hintreader.book.Table
import com.hintreader.book.Text
import com.hintreader.book.Title
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Base64
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Streaming recursive-descent FB2 parser built on [XmlPullParser]
 * (built into Android; provided by kxml2 in JVM tests).
 *
 * Robustness rules (real-world FB2 files are often non-conforming):
 * - unknown block elements are skipped; unknown inline elements keep their content;
 * - stray text directly inside a section/body becomes a paragraph;
 * - `<v>` outside a stanza and `<p>` inside a stanza are accepted as verses;
 * - common HTML entities (`&nbsp;`, `&mdash;`, ...) are resolved;
 * - whitespace inside paragraphs is collapsed as in HTML, except in "preformatted" paragraphs
 *   (plain-text editions wrapped in one `<p>`), which are rebuilt into paragraphs and poems;
 * - footnotes kept as plain text (glued digits + a "Notes" section) become note links;
 * - books converted line by line (one `<p>` per printed line) get their paragraphs re-joined.
 */
class PullFb2Parser(
    private val factory: XmlPullParserFactory = XmlPullParserFactory.newInstance().apply {
        isNamespaceAware = true
    },
) : BookParser {

    override fun parse(file: File, options: ParseOptions): Book =
        try {
            file.inputStream().buffered().use { parse(it, options) }
        } catch (e: IOException) {
            throw BookParseException("Cannot read FB2: ${e.message}", e)
        }

    /** Plain or zipped (`.fb2.zip`) FB2. Images are kept in memory: base64 text has no random access. */
    fun parse(input: InputStream, options: ParseOptions = ParseOptions()): Book {
        val xml = factory.newPullParser()
        try {
            // null encoding => detect from BOM / XML declaration (FB2 is often windows-1251).
            xml.setInput(Fb2Input.unwrap(input), null)
            defineHtmlEntities(xml)
            xml.nextTag()
            if (xml.name != "FictionBook") {
                throw BookParseException("Root element is <${xml.name}>, expected <FictionBook>")
            }
            return PlainFootnotes.link(LineSplitParagraphs.join(Session(xml, options).readFictionBook()))
        } catch (e: XmlPullParserException) {
            throw BookParseException("Malformed FB2: ${e.message}", e)
        } catch (e: IOException) {
            throw BookParseException("Cannot read FB2: ${e.message}", e)
        }
    }

    private fun defineHtmlEntities(xml: XmlPullParser) {
        for ((name, value) in HTML_ENTITIES) {
            try {
                xml.defineEntityReplacementText(name, value)
            } catch (_: XmlPullParserException) {
                return // parser does not support custom entities; well-formed files still work
            }
        }
    }

    /** State of one parse run. */
    private class Session(private val xml: XmlPullParser, private val options: ParseOptions) {
        private var coverImageId: String? = null

        fun readFictionBook(): Book {
            var description = Description(title = "")
            val bodies = mutableListOf<Body>()
            val images = linkedMapOf<String, BookImage>()
            forEachChild { tag ->
                when (tag) {
                    "description" -> description = readDescription()
                    "body" -> if (options.readText) bodies += readBody() else skip()
                    "binary" -> readBinary()?.let { images[it.id] = it }
                    else -> skip()
                }
            }
            return Book(description, bodies, images)
        }

        // ---- description ------------------------------------------------------------

        private fun readDescription(): Description {
            var result = Description(title = "")
            var publisher: String? = null
            var year: String? = null
            forEachChild { tag ->
                when (tag) {
                    "title-info" -> result = readTitleInfo()
                    "publish-info" -> forEachChild { inner ->
                        when (inner) {
                            "publisher" -> publisher = readPlainText().ifBlank { null }
                            "year" -> year = readPlainText().ifBlank { null }
                            else -> skip()
                        }
                    }
                    else -> skip()
                }
            }
            return result.copy(publisher = publisher, publishYear = year)
        }

        private fun readTitleInfo(): Description {
            var title = ""
            val authors = mutableListOf<Author>()
            val translators = mutableListOf<Author>()
            val genres = mutableListOf<String>()
            var lang: String? = null
            var annotation = emptyList<Block>()
            var sequence: Sequence? = null
            forEachChild { tag ->
                when (tag) {
                    "book-title" -> title = readPlainText()
                    "author" -> authors += readAuthor()
                    "translator" -> translators += readAuthor()
                    "genre" -> genres += readPlainText()
                    "lang" -> lang = readPlainText()
                    "annotation" -> annotation = readBlocks()
                    "coverpage" -> forEachChild { inner ->
                        if (inner == "image" && coverImageId == null) coverImageId = readImage().imageId else skip()
                    }
                    "sequence" -> {
                        if (sequence == null) {
                            sequence = attr("name")?.takeIf { it.isNotBlank() }
                                ?.let { Sequence(it.trim(), attr("number")?.trim()?.toIntOrNull()) }
                        }
                        skip()
                    }
                    else -> skip()
                }
            }
            return Description(
                title = title,
                authors = authors,
                genres = genres,
                language = lang,
                annotation = annotation,
                coverImageId = coverImageId,
                sequence = sequence,
                translators = translators.filter { it.displayName.isNotBlank() },
            )
        }

        private fun readAuthor(): Author {
            var author = Author()
            forEachChild { tag ->
                when (tag) {
                    "first-name" -> author = author.copy(firstName = readPlainText())
                    "middle-name" -> author = author.copy(middleName = readPlainText())
                    "last-name" -> author = author.copy(lastName = readPlainText())
                    "nickname" -> author = author.copy(nickname = readPlainText())
                    else -> skip()
                }
            }
            return author
        }

        // ---- body / sections --------------------------------------------------------

        private fun readBody(): Body {
            val name = attr("name")
            val isNotes = name == "notes" || name == "comments"
            var image: Image? = null
            var title: Title? = null
            val epigraphs = mutableListOf<Epigraph>()
            val sections = mutableListOf<Section>()
            val loose = mutableListOf<Block>() // content outside sections (non-conforming files)
            fun flushLoose() {
                if (loose.isNotEmpty()) {
                    sections += Section(null, null, emptyList(), null, emptyList(), loose.toList())
                    loose.clear()
                }
            }
            forEachChild(onText = { strayParagraph(it)?.let(loose::add) }) { tag ->
                when (tag) {
                    "image" -> if (image == null && sections.isEmpty() && loose.isEmpty()) image = readImage() else loose += readImage()
                    "title" -> if (title == null && sections.isEmpty() && loose.isEmpty()) title = readTitle() else loose += readTitle()
                    "epigraph" -> if (sections.isEmpty() && loose.isEmpty()) epigraphs += readEpigraph() else loose += readEpigraph()
                    "section" -> { flushLoose(); sections += readSection() }
                    else -> loose += readBlocksFor(tag)
                }
            }
            flushLoose()
            return Body(isNotes, image, title, epigraphs, sections)
        }

        private fun readSection(): Section {
            val id = attr("id")
            var title: Title? = null
            val epigraphs = mutableListOf<Epigraph>()
            var image: Image? = null
            var annotation = emptyList<Block>()
            val content = mutableListOf<Block>()
            forEachChild(onText = { strayParagraph(it)?.let(content::add) }) { tag ->
                when (tag) {
                    "title" -> if (title == null && content.isEmpty()) title = readTitle() else content += readTitle()
                    "epigraph" -> if (content.isEmpty() && image == null) epigraphs += readEpigraph() else content += readEpigraph()
                    "image" -> if (image == null && content.isEmpty()) image = readImage() else content += readImage()
                    "annotation" -> annotation = readBlocks()
                    "section" -> content += readSection()
                    else -> content += readBlocksFor(tag)
                }
            }
            return Section(id, title, epigraphs, image, annotation, content)
        }

        /**
         * Reads a block element at the current START_TAG as zero or more blocks: a `<p>` holding a
         * preformatted plain-text edition expands into many blocks (see [Preformatted]).
         */
        private fun readBlocksFor(tag: String): List<Block> =
            if (tag == "p") readParagraphBlocks() else listOfNotNull(readBlock(tag))

        private fun readParagraphBlocks(): List<Block> {
            val id = attr("id")
            val raw = readInlines()
            if (Preformatted.detect(raw)) return Preformatted.toBlocks(raw)
            return listOf(Paragraph(id, normalizeWhitespace(raw)))
        }

        /** Reads a block element at the current START_TAG; returns null (and skips it) if unsupported. */
        private fun readBlock(tag: String): Block? = when (tag) {
            "p" -> readParagraph()
            "subtitle" -> readParagraph(Paragraph.Kind.Subtitle)
            "text-author" -> readParagraph(Paragraph.Kind.TextAuthor)
            "empty-line" -> EmptyLine.also { skip() }
            "poem" -> readPoem()
            "cite" -> readCite()
            "epigraph" -> readEpigraph()
            "image" -> readImage()
            "table" -> readTable()
            "title" -> readTitle()
            "v" -> readParagraph() // verse outside a poem: treat as a paragraph
            else -> null.also { skip() }
        }

        /** Reads child blocks of the current element (annotation, cite, epigraph, ...). */
        private fun readBlocks(): List<Block> {
            val blocks = mutableListOf<Block>()
            forEachChild(onText = { strayParagraph(it)?.let(blocks::add) }) { tag ->
                blocks += readBlocksFor(tag)
            }
            return blocks
        }

        private fun readTitle(): Title {
            val paragraphs = mutableListOf<Paragraph>()
            forEachChild(onText = { strayParagraph(it)?.let(paragraphs::add) }) { tag ->
                when (tag) {
                    "p" -> paragraphs += readParagraph()
                    "empty-line" -> { paragraphs += Paragraph(null, emptyList()); skip() }
                    else -> skip()
                }
            }
            return Title(paragraphs)
        }

        private fun readEpigraph(): Epigraph {
            val blocks = readBlocks()
            val (authors, content) = blocks.partition { it is Paragraph && it.kind == Paragraph.Kind.TextAuthor }
            return Epigraph(content, authors.filterIsInstance<Paragraph>())
        }

        private fun readCite(): Cite {
            val id = attr("id")
            val blocks = readBlocks()
            val (authors, content) = blocks.partition { it is Paragraph && it.kind == Paragraph.Kind.TextAuthor }
            return Cite(id, content, authors.filterIsInstance<Paragraph>())
        }

        private fun readPoem(): Poem {
            var title: Title? = null
            val epigraphs = mutableListOf<Epigraph>()
            val stanzas = mutableListOf<Stanza>()
            val textAuthors = mutableListOf<Paragraph>()
            var date: String? = null
            val looseVerses = mutableListOf<Paragraph>() // <v> directly in <poem> (non-conforming)
            fun flushLoose() {
                if (looseVerses.isNotEmpty()) {
                    stanzas += Stanza(null, null, looseVerses.toList())
                    looseVerses.clear()
                }
            }
            forEachChild { tag ->
                when (tag) {
                    "title" -> title = readTitle()
                    "epigraph" -> epigraphs += readEpigraph()
                    "stanza" -> { flushLoose(); stanzas += readStanza() }
                    "v", "p" -> looseVerses += readParagraph()
                    "text-author" -> textAuthors += readParagraph(Paragraph.Kind.TextAuthor)
                    "date" -> date = readPlainText()
                    else -> skip()
                }
            }
            flushLoose()
            return Poem(title, epigraphs, stanzas, textAuthors, date)
        }

        private fun readStanza(): Stanza {
            var title: Title? = null
            var subtitle: Paragraph? = null
            val verses = mutableListOf<Paragraph>()
            forEachChild { tag ->
                when (tag) {
                    "title" -> title = readTitle()
                    "subtitle" -> subtitle = readParagraph(Paragraph.Kind.Subtitle)
                    "v", "p" -> verses += readParagraph()
                    else -> skip()
                }
            }
            return Stanza(title, subtitle, verses)
        }

        private fun readTable(): Table {
            val rows = mutableListOf<List<Paragraph>>()
            forEachChild { tag ->
                if (tag == "tr") {
                    val cells = mutableListOf<Paragraph>()
                    forEachChild { cell -> if (cell == "td" || cell == "th") cells += readParagraph() else skip() }
                    rows += cells
                } else {
                    skip()
                }
            }
            return Table(rows)
        }

        private fun readImage(): Image {
            val image = Image(localImageId(), alt = attr("alt"), title = attr("title"))
            skip()
            return image
        }

        private fun readBinary(): BookImage? {
            val id = attr("id")
            val contentType = attr("content-type").orEmpty()
            val wanted = id != null && when (options.images) {
                ImagePolicy.All -> true
                ImagePolicy.CoverOnly -> id == coverImageId
                ImagePolicy.None -> false
            }
            if (!wanted) {
                skip()
                return null
            }
            val base64 = readRawText()
            val data = try {
                Base64.getMimeDecoder().decode(base64)
            } catch (_: IllegalArgumentException) {
                return null // corrupt image data must not break the book
            }
            return BookImage(id!!, contentType) { data }
        }

        // ---- inline content ---------------------------------------------------------

        private fun readParagraph(kind: Paragraph.Kind = Paragraph.Kind.Normal): Paragraph {
            val id = attr("id")
            return Paragraph(id, normalizeWhitespace(readInlines()), kind)
        }

        private fun strayParagraph(text: String): Paragraph? =
            if (text.isBlank()) null else Paragraph(null, normalizeWhitespace(listOf(Text(text))))

        /** Reads mixed content until the END_TAG matching the current START_TAG. */
        private fun readInlines(): List<Inline> {
            val result = mutableListOf<Inline>()
            while (true) {
                when (xml.next()) {
                    XmlPullParser.TEXT -> result += Text(xml.text)
                    XmlPullParser.START_TAG -> when (val tag = xml.name) {
                        "a" -> {
                            val href = href().orEmpty()
                            val isNote = attr("type") == "note"
                            result += Link(href, isNote, readInlines())
                        }
                        "image" -> {
                            result += InlineImage(localImageId(), attr("alt"))
                            skip()
                        }
                        else -> {
                            val style = INLINE_STYLES[tag]
                            val children = readInlines()
                            // Unknown inline tags (e.g. <style>) keep their content.
                            if (style != null) result += Styled(style, children) else result += children
                        }
                    }
                    XmlPullParser.END_TAG -> return result
                    XmlPullParser.END_DOCUMENT -> throw BookParseException("Unexpected end of document")
                }
            }
        }

        // ---- pull-parser helpers ----------------------------------------------------

        private fun attr(name: String): String? = xml.getAttributeValue(null, name)

        /** `l:href` / `xlink:href`, tolerating any namespace prefix (real files vary). */
        private fun href(): String? {
            xml.getAttributeValue(XLINK_NS, "href")?.let { return it }
            for (i in 0 until xml.attributeCount) {
                if (xml.getAttributeName(i).substringAfter(':') == "href") return xml.getAttributeValue(i)
            }
            return null
        }

        /** Id of the `<binary>` an `<image>` refers to (`#id`); null for external images. */
        private fun localImageId(): String? = href()?.takeIf { it.startsWith("#") }?.substring(1)

        /**
         * Invokes [onStart] for each direct child START_TAG ([onStart] must consume the element)
         * and [onText] for text directly inside the current element.
         */
        private inline fun forEachChild(onText: (String) -> Unit = {}, onStart: (String) -> Unit) {
            val depth = xml.depth
            while (true) {
                when (xml.next()) {
                    XmlPullParser.END_DOCUMENT -> throw BookParseException("Unexpected end of document")
                    XmlPullParser.END_TAG -> if (xml.depth == depth) return
                    XmlPullParser.START_TAG -> onStart(xml.name)
                    XmlPullParser.TEXT -> onText(xml.text)
                }
            }
        }

        /** Text content of the current element with all markup removed, whitespace collapsed. */
        private fun readPlainText(): String = buildString { appendPlain(readInlines()) }
            .replace(WHITESPACE, " ")
            .trim()

        /** Raw concatenated text of the current element (for base64 data). */
        private fun readRawText(): String = buildString {
            forEachChild(onText = { append(it) }) { skip() }
        }

        private fun StringBuilder.appendPlain(inlines: List<Inline>) {
            for (inline in inlines) when (inline) {
                is Text -> append(inline.text)
                is Styled -> appendPlain(inline.children)
                is Link -> appendPlain(inline.children)
                is InlineImage -> Unit
            }
        }

        private fun skip() {
            var depth = 1
            while (depth > 0) {
                when (xml.next()) {
                    XmlPullParser.START_TAG -> depth++
                    XmlPullParser.END_TAG -> depth--
                    XmlPullParser.END_DOCUMENT -> throw BookParseException("Unexpected end of document")
                }
            }
        }
    }

    private companion object {
        const val XLINK_NS = "http://www.w3.org/1999/xlink"
        val WHITESPACE = Regex("[ \t\r\n]+")

        val INLINE_STYLES = mapOf(
            "strong" to Styled.Style.Strong,
            "emphasis" to Styled.Style.Emphasis,
            "strikethrough" to Styled.Style.Strikethrough,
            "sub" to Styled.Style.Sub,
            "sup" to Styled.Style.Sup,
            "code" to Styled.Style.Code,
        )

        val HTML_ENTITIES = mapOf(
            "nbsp" to " ", "mdash" to "—", "ndash" to "–", "hellip" to "…",
            "laquo" to "«", "raquo" to "»", "bdquo" to "„", "ldquo" to "“",
            "rdquo" to "”", "lsquo" to "‘", "rsquo" to "’", "copy" to "©",
            "shy" to "­", "middot" to "·", "bull" to "•", "deg" to "°",
        )
    }
}

/**
 * Collapses XML whitespace (space, tab, CR, LF) inside a paragraph to single spaces — across
 * styled spans too — and trims the paragraph's start and end. Non-breaking spaces are kept
 * inside the text but trimmed at the paragraph's edges (lib.ru uses a leading NBSP as indent).
 * Empty text nodes and empty styled spans are dropped.
 */
internal fun normalizeWhitespace(inlines: List<Inline>): List<Inline> {
    var prevSpace = true // true at the start => leading whitespace is dropped
    var atStart = true // nothing visible emitted yet => leading NBSPs are dropped too
    fun collapse(list: List<Inline>): List<Inline> = list.mapNotNull { node ->
        when (node) {
            is Text -> {
                val sb = StringBuilder(node.text.length)
                for (c in node.text) {
                    if (atStart && c == '\u00A0') continue
                    if (c != ' ' && c != '\n' && c != '\t' && c != '\r') atStart = false
                    if (c == ' ' || c == '\n' || c == '\t' || c == '\r') {
                        if (!prevSpace) { sb.append(' '); prevSpace = true }
                    } else {
                        sb.append(c); prevSpace = false
                    }
                }
                if (sb.isEmpty()) null else Text(sb.toString())
            }
            is Styled -> collapse(node.children).takeIf { it.isNotEmpty() }?.let { node.copy(children = it) }
            is Link -> node.copy(children = collapse(node.children))
            is InlineImage -> node.also { prevSpace = false; atStart = false }
        }
    }

    /** Drops a trailing space at the very end of the paragraph (possibly nested in spans). */
    fun trimEnd(list: List<Inline>): List<Inline> {
        val last = list.lastOrNull() ?: return list
        val trimmed: Inline? = when (last) {
            is Text -> last.text.trimEnd(' ', '\u00A0').takeIf { it.isNotEmpty() }?.let(::Text)
            is Styled -> trimEnd(last.children).takeIf { it.isNotEmpty() }?.let { last.copy(children = it) }
            is Link -> last.copy(children = trimEnd(last.children))
            is InlineImage -> last
        }
        return list.dropLast(1) + listOfNotNull(trimmed)
    }

    return trimEnd(collapse(inlines))
}
