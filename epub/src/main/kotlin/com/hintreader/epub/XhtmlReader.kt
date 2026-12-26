package com.hintreader.epub

import com.hintreader.book.Block
import com.hintreader.book.Cite
import com.hintreader.book.EmptyLine
import com.hintreader.book.Image
import com.hintreader.book.Inline
import com.hintreader.book.Link
import com.hintreader.book.Paragraph
import com.hintreader.book.Poem
import com.hintreader.book.Stanza
import com.hintreader.book.Styled
import com.hintreader.book.Styled.Style
import com.hintreader.book.Text
import com.hintreader.book.Title
import com.hintreader.book.normalizeWhitespace
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

/** A top-level block of a document. [ids]: link targets at or inside it. [level]: 1–6 for a heading. */
internal class Item(val block: Block, val ids: Set<String>, val level: Int?)

internal class Document(
    val path: String,
    val items: List<Item>,
    /** Documents that a picture (not text) links to. */
    val imageLinks: Set<String>,
    /** Several ids may name one paragraph; id → the id the paragraph has. */
    val aliases: Map<String, String>,
)

/**
 * One XHTML file as a flat list of blocks. Ids and links are `path#id`, unique in the book.
 *
 * Text is gathered into runs until a block element begins or ends, so inline elements around
 * block ones, text outside paragraphs and unknown elements all keep their text.
 */
internal class XhtmlReader(private val path: String, private val css: CssHints) {

    private class Run(val text: String, val styles: Set<Style>, val link: String?, val isNote: Boolean, val image: Image? = null)

    private val items = mutableListOf<Item>()
    private var sink: MutableList<Block>? = null // null = top level
    private val runs = mutableListOf<Run>()
    private val imageLinks = mutableSetOf<String>()
    private val aliases = mutableMapOf<String, String>()

    private val blockIds = mutableListOf<String>() // for the next top-level block
    private val paragraphIds = mutableListOf<String>() // for the next paragraph

    private var styles = emptySet<Style>()
    private var link: String? = null
    private var isNote = false
    private var preformatted = false
    private var marker: String? = null // of a list item
    private var inNav = false // contents: entries have their own numbers, if any
    private var stanzas: MutableList<Stanza>? = null // inside a poem
    private var verses = mutableListOf<Paragraph>()

    fun read(data: ByteArray): Document {
        try {
            walk(openXml(data))
        } catch (_: XmlPullParserException) {
            reset()
            try {
                walk(openXml(data, relaxed = true))
            } catch (_: XmlPullParserException) {
                // Broken beyond repair: keep the text up to here rather than refuse the book.
            }
            sink = null
            stanzas = null
            flush()
        }
        return Document(path, items, imageLinks, aliases)
    }

    private fun reset() {
        items.clear(); runs.clear(); imageLinks.clear(); aliases.clear(); blockIds.clear(); paragraphIds.clear(); verses.clear()
        sink = null; stanzas = null; styles = emptySet(); link = null; isNote = false; preformatted = false; marker = null; inNav = false
    }

    private fun walk(xml: XmlPullParser) {
        addId(path)
        while (xml.next() != XmlPullParser.END_DOCUMENT) {
            if (xml.eventType == XmlPullParser.START_TAG && xml.name.lowercase() in ROOTS) element(xml)
        }
        flush()
    }

    private fun children(xml: XmlPullParser) {
        while (true) when (xml.next()) {
            XmlPullParser.TEXT -> text(xml.text)
            XmlPullParser.START_TAG -> element(xml)
            XmlPullParser.END_TAG, XmlPullParser.END_DOCUMENT -> return
        }
    }

    private fun text(s: String) {
        if (!preformatted) {
            runs += Run(s, styles, link, isNote)
        } else {
            s.split('\n').forEachIndexed { i, line ->
                if (i > 0) runs += Run(BREAK, styles, null, false)
                runs += Run(line, styles, link, isNote)
            }
        }
    }

    private fun addId(id: String) {
        blockIds += id
        paragraphIds += id
    }

    private fun element(xml: XmlPullParser) {
        val tag = xml.name.lowercase()
        if (tag in SKIPPED || xml.getAttributeValue(null, "hidden") != null) return skip(xml)
        val classes = xml.attr("class")
        val isBlock = tag !in INLINE
        if (isBlock) flush()
        (xml.getAttributeValue(null, "id") ?: xml.attr("id"))?.let { addId("$path#$it") }
        if (tag == "a") xml.getAttributeValue(null, "name")?.let { addId("$path#$it") }
        // The number of a page of the printed edition, in the middle of a sentence: only a link target.
        if (xml.attr("type").orEmpty().split(' ').contains("pagebreak") || xml.getAttributeValue(null, "role") == "doc-pagebreak") return skip(xml)

        val saved = styles
        if (tag !in HEADINGS) styles = styles + css.styles(classes, xml.attr("style"))
        STYLES[tag]?.let { styles = styles + it }
        when (tag) {
            "br" -> { runs += Run(BREAK, styles, null, false); children(xml) }
            "hr" -> { children(xml); add(EmptyLine) }
            "img", "image" -> {
                val src = xml.getAttributeValue(null, "src") ?: xml.attr("href")
                val alt = xml.getAttributeValue(null, "alt")?.trim()
                val decoration = xml.getAttributeValue(null, "role") == "presentation"
                if (src != null) {
                    link?.let { imageLinks += it.substringBefore('#') }
                    // A decorated initial replaces a letter of the text.
                    if (alt != null && alt.length in 1..2 && alt.all(Char::isLetter)) runs += Run(alt, styles, link, false)
                    else runs += Run("", styles, link, false, Image(resolve(path, src), alt?.ifEmpty { null }, if (decoration) DECORATION else null))
                }
                children(xml)
            }
            "a" -> {
                val outer = link to isNote
                xml.attr("href")?.let { href ->
                    link = resolve(path, href) ?: href // else external
                    isNote = "noteref" in xml.attr("type").orEmpty() || xml.getAttributeValue(null, "role") == "doc-noteref"
                }
                children(xml)
                link = outer.first
                isNote = outer.second
            }
            in HEADINGS -> {
                children(xml)
                heading(tag[1].digitToInt())
            }
            "blockquote" -> nested(xml) { Cite(null, it, emptyList()) }
            "pre" -> {
                val outer = preformatted
                preformatted = true
                children(xml)
                flush()
                preformatted = outer
            }
            "td", "th" -> {
                // The cells of a row stay on one line, unless they hold blocks.
                if (runs.any { it.text.isNotBlank() }) runs += Run("\u2003", emptySet(), null, false)
                children(xml)
            }
            "ul", "ol" -> if (inNav) children(xml) else list(xml, ordered = tag == "ol")
            "nav" -> { inNav = true; children(xml); flush(); inNav = false }
            else -> if (stanzas == null && isBlock && POEM.containsMatchIn(classes.orEmpty())) poem(xml) else {
                children(xml)
                if (isBlock) flush()
                if (stanzas != null && STANZA.containsMatchIn(classes.orEmpty())) endStanza()
            }
        }
        styles = saved
    }

    private fun list(xml: XmlPullParser, ordered: Boolean) {
        var number = xml.getAttributeValue(null, "start")?.toIntOrNull() ?: 1
        while (true) when (xml.next()) {
            XmlPullParser.TEXT -> text(xml.text)
            XmlPullParser.START_TAG -> {
                if (xml.name.lowercase() == "li") {
                    flush()
                    marker = if (ordered) "${number++}. " else "• "
                }
                element(xml)
                marker = null
            }
            XmlPullParser.END_TAG, XmlPullParser.END_DOCUMENT -> { flush(); return }
        }
    }

    private fun nested(xml: XmlPullParser, wrap: (List<Block>) -> Block) {
        val outer = sink
        val content = mutableListOf<Block>()
        sink = content
        children(xml)
        flush()
        sink = outer
        if (content.isNotEmpty()) add(wrap(content))
    }

    private fun poem(xml: XmlPullParser) {
        val outer = sink
        val beside = mutableListOf<Block>() // pictures inside the poem, shown after it
        sink = beside
        stanzas = mutableListOf()
        children(xml)
        flush()
        endStanza()
        val result = stanzas.orEmpty()
        stanzas = null
        sink = outer
        if (result.isNotEmpty()) add(Poem(null, emptyList(), result, emptyList(), null))
        beside.forEach(::add)
    }

    private fun endStanza() {
        if (verses.isNotEmpty()) stanzas?.add(Stanza(null, null, verses.toList()))
        verses = mutableListOf()
    }

    private fun skip(xml: XmlPullParser) {
        var depth = 1
        while (depth > 0) when (xml.next()) {
            XmlPullParser.START_TAG -> depth++
            XmlPullParser.END_TAG -> depth--
            XmlPullParser.END_DOCUMENT -> return
        }
    }

    // ---- runs → blocks ------------------------------------------------------------------

    private fun add(block: Block, level: Int? = null) {
        val nested = sink
        if (nested != null) {
            nested += block
        } else {
            items += Item(block, blockIds.toSet(), level)
            blockIds.clear()
        }
    }

    private fun paragraph(inlines: List<Inline>): Paragraph {
        val id = paragraphIds.firstOrNull()
        for (other in paragraphIds) aliases[other] = id!!
        paragraphIds.clear()
        return Paragraph(id, inlines)
    }

    /** The lines of the gathered text (split at `<br/>`), without empty ones; clears it. */
    private fun takeLines(): List<List<Inline>> {
        val lines = mutableListOf<MutableList<Run>>(mutableListOf())
        for (run in runs) if (run.text == BREAK) lines += mutableListOf<Run>() else if (run.image == null) lines.last() += run
        runs.clear()
        return lines.map { normalizeWhitespace(inlines(it)) }.filter { line -> length(line) > 0 }
    }

    /** Pictures before and after the text; those between words are decoration and are dropped. */
    private fun takeImages(): Pair<List<Image>, List<Image>> {
        val first = runs.indexOfFirst { it.image == null && it.text.isNotBlank() }
        val last = runs.indexOfLast { it.image == null && it.text.isNotBlank() }
        fun images(part: List<Run>) = part.mapNotNull { it.image }.filter { first < 0 || it.title != DECORATION }.map { it.copy(title = null) }
        return if (first < 0) images(runs) to emptyList() else images(runs.subList(0, first)) to images(runs.subList(last + 1, runs.size))
    }

    private fun flush() {
        if (runs.isEmpty()) return
        val (before, after) = takeImages()
        val lines = takeLines()
        before.forEach { add(it) }
        val poem = stanzas
        when {
            lines.isEmpty() -> Unit
            poem != null -> {
                if (lines.size > 1) endStanza()
                verses += lines.map(::paragraph)
                if (lines.size > 1) endStanza()
            }
            lines.size >= MIN_VERSES && lines.all { length(it) <= MAX_VERSE } ->
                add(Poem(null, emptyList(), listOf(Stanza(null, null, lines.map(::paragraph))), emptyList(), null))
            else -> lines.forEachIndexed { i, line ->
                add(paragraph(if (i == 0 && marker != null) listOf(Text(marker!!)) + line else line))
            }
        }
        if (lines.isNotEmpty()) marker = null
        after.forEach { add(it) }
    }

    private fun heading(level: Int) {
        val (before, after) = takeImages()
        val lines = takeLines()
        before.forEach { add(it) }
        if (lines.isNotEmpty()) {
            endStanza()
            val title = Title(lines.map(::paragraph))
            val poem = stanzas
            if (poem != null) poem += Stanza(title, null, emptyList()) else add(title, level)
        }
        after.forEach { add(it) }
    }

    private fun inlines(runs: List<Run>): List<Inline> {
        val result = mutableListOf<Inline>()
        var i = 0
        while (i < runs.size) {
            var j = i
            while (j < runs.size && runs[j].link == runs[i].link && runs[j].isNote == runs[i].isNote) j++
            val part = styled(runs.subList(i, j))
            val target = runs[i].link
            if (target != null) result += Link(target, runs[i].isNote, part) else result += part
            i = j
        }
        return result
    }

    private fun styled(runs: List<Run>): List<Inline> {
        val result = mutableListOf<Inline>()
        var i = 0
        while (i < runs.size) {
            var j = i
            while (j < runs.size && runs[j].styles == runs[i].styles) j++
            var part: List<Inline> = listOf(Text(runs.subList(i, j).joinToString("") { it.text }))
            for (style in runs[i].styles) part = listOf(Styled(style, part))
            result += part
            i = j
        }
        return result
    }

    private companion object {
        /** A page may also be a drawing on its own. */
        val ROOTS = setOf("body", "svg")
        const val BREAK = "\u0000"
        const val DECORATION = "\u0000decoration"
        const val MIN_VERSES = 4
        const val MAX_VERSE = 80
        val SKIPPED = setOf("script", "style", "head", "title", "template", "audio", "video", "iframe", "object", "math")
        val HEADINGS = setOf("h1", "h2", "h3", "h4", "h5", "h6")
        val STYLES = mapOf(
            "b" to Style.Strong, "strong" to Style.Strong, "i" to Style.Emphasis, "em" to Style.Emphasis, "cite" to Style.Emphasis,
            "dfn" to Style.Emphasis, "var" to Style.Emphasis, "s" to Style.Strikethrough, "del" to Style.Strikethrough,
            "strike" to Style.Strikethrough, "sub" to Style.Sub, "sup" to Style.Sup, "code" to Style.Code, "tt" to Style.Code,
            "kbd" to Style.Code, "samp" to Style.Code,
        )
        val INLINE = STYLES.keys + setOf(
            "a", "span", "br", "img", "image", "svg", "g", "small", "big", "u", "font", "abbr", "acronym", "q", "bdo", "bdi", "ins",
            "label", "mark", "time", "wbr", "ruby", "rb", "rt", "rp", "td", "th", "text", "tspan",
        )
        val POEM = Regex("(^|[\\s_-])(poem|poetry|verse|stanza)", RegexOption.IGNORE_CASE)
        val STANZA = Regex("(^|[\\s_-])stanza", RegexOption.IGNORE_CASE)
    }
}

/** Visible characters. */
internal fun length(inlines: List<Inline>): Int = plain(inlines).count { !it.isWhitespace() && it != '\u00A0' }

internal fun plain(inlines: List<Inline>): String = buildString {
    fun walk(list: List<Inline>) {
        for (n in list) when (n) {
            is Text -> append(n.text)
            is Styled -> walk(n.children)
            is Link -> walk(n.children)
            else -> Unit
        }
    }
    walk(inlines)
}
