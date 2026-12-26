package com.hintreader.app.reader.style

import com.hintreader.book.Block
import com.hintreader.book.Body
import com.hintreader.book.Book
import com.hintreader.book.Cite
import com.hintreader.book.EmptyLine
import com.hintreader.book.Epigraph
import com.hintreader.book.Image
import com.hintreader.book.Inline
import com.hintreader.book.InlineImage
import com.hintreader.book.Link
import com.hintreader.book.Paragraph
import com.hintreader.book.Poem
import com.hintreader.book.Section
import com.hintreader.book.Styled
import com.hintreader.book.Table
import com.hintreader.book.Text
import com.hintreader.book.Title

/**
 * Turns the document tree of a book into a flat list of styled [LayoutBlock]s (see [StyledBook]).
 *
 * Reading order: cover (own page) → main body (image, title, epigraphs, sections; each
 * top-level section starts a new page) → notes bodies (new page). Containers (epigraph, poem,
 * cite) are flattened; their indentation and spacing are folded into the child blocks' styles.
 */
class BlockStyler(private val sheet: Stylesheet = Stylesheet) {

    fun style(book: Book): StyledBook = Run(book).apply { emitBook() }.result()

    /** Inherited container context (margins and italics accumulate when containers nest). */
    private data class Context(
        val marginStartEm: Float = 0f,
        val marginEndEm: Float = 0f,
        val italic: Boolean = false,
    )

    private inner class Run(private val book: Book) {
        private val blocks = mutableListOf<LayoutBlock>()
        private val toc = mutableListOf<TocEntry>()
        private val anchors = mutableMapOf<String, Int>()
        private var context = Context()
        private var pageBreakPending = false

        private var notesStart = -1

        fun result(): StyledBook {
            val end = if (notesStart < 0) blocks.size else notesStart
            val (main, notes) = toc.partition { it.blockIndex < end }
            return StyledBook(
                blocks.toList(), inferLevels(main) + notes, anchors.toMap(), book.images, book.description.language,
                notesStart = end,
            )
        }

        fun emitBook() {
            book.description.coverImageId?.takeIf { it in book.images }?.let { id ->
                emit(ImageBlock(id, null, Role.Cover, sheet.cover))
                pageBreakPending = true
            }
            book.mainBody?.let { emitBody(it, isNotes = false) }
            for (notes in book.noteBodies) {
                breakPage()
                if (notesStart < 0) notesStart = blocks.size
                emitBody(notes, isNotes = true)
            }
        }

        // ---- structure --------------------------------------------------------------

        private fun emitBody(body: Body, isNotes: Boolean) {
            body.image?.let(::emitImage)
            body.title?.let { title ->
                // The main body's title is the book title; a notes body's title ("Notes") is a chapter.
                val style = if (isNotes) sheet.sectionTitle(1) else sheet.bookTitle
                val role = if (isNotes) Role.SectionTitle else Role.BookTitle
                val index = emitTitle(title, style, role)
                if (isNotes && index != null) toc += TocEntry(title.plainText(), 1, index)
            }
            body.epigraphs.forEach(::emitEpigraph)
            // In a notes body, notes are short sections: no page break between them.
            val sectionDepth = if (isNotes) 2 else 1
            val names = chapterNames(body.sections)
            for (section in body.sections) emitSection(section, sectionDepth, breakBefore = !isNotes, names[section])
        }

        /** [name]: the chapter name for the TOC and footer when it is not the title (see [chapterNames]). */
        private fun emitSection(section: Section, depth: Int, breakBefore: Boolean, name: String? = null) {
            if (breakBefore && depth == 1) breakPage()
            val start = blocks.size
            section.title?.let { title ->
                val index = emitTitle(title, sheet.sectionTitle(depth), Role.SectionTitle)
                if (index != null) toc += TocEntry(name ?: section.contentsName ?: title.plainText(), depth, index)
            }
            // A chapter named only in the file's contents: the entry points at its first block.
            val contentsName = section.contentsName
            if (section.title == null && contentsName != null) toc += TocEntry(contentsName, depth, start)
            section.epigraphs.forEach(::emitEpigraph)
            section.image?.let(::emitImage)
            section.annotation.forEach(::emitBlock)
            val names = chapterNames(section.content.filterIsInstance<Section>())
            for (block in section.content) {
                if (block is Section) emitSection(block, depth + 1, breakBefore, names[block]) else emitBlock(block)
            }
            section.id?.let { id -> if (blocks.size > start) anchors.putIfAbsent(id, start) }
        }

        /** Emits title lines; returns the index of the first emitted block (null if empty). */
        private fun emitTitle(title: Title, style: BlockStyle, role: Role): Int? {
            val start = blocks.size
            // Leading/trailing <empty-line/>s only add space (titles have their own spacing) and
            // would make TOC entries and anchors point at a spacer instead of the title text.
            val lines = title.paragraphs.dropWhile { it.inlines.isEmpty() }.dropLastWhile { it.inlines.isEmpty() }
            for (line in lines) {
                if (line.inlines.isEmpty()) emit(SpacerBlock(sheet.EMPTY_LINE_EM / 2)) else emitText(line, role, style)
            }
            if (blocks.size == start) return null
            // Space before applies to the first line only, space after to the last one.
            patchRange(start) { i, s ->
                s.copy(
                    spaceBeforeEm = if (i == start) s.spaceBeforeEm else 0f,
                    spaceAfterEm = if (i == blocks.lastIndex) s.spaceAfterEm else 0f,
                )
            }
            return start
        }

        private fun emitBlock(block: Block) {
            when (block) {
                is Paragraph -> emitParagraph(block)
                is EmptyLine -> emit(SpacerBlock(sheet.EMPTY_LINE_EM))
                is Image -> emitImage(block)
                is Epigraph -> emitEpigraph(block)
                is Cite -> emitCite(block)
                is Poem -> emitPoem(block)
                is Table -> emitTable(block)
                is Title -> emitTitle(block, sheet.subtitle, Role.Subtitle)
                is Section -> emitSection(block, depth = 3, breakBefore = false) // only via section content
            }
        }

        private fun emitParagraph(p: Paragraph) {
            when {
                p.inlines.isEmpty() -> emit(SpacerBlock(sheet.EMPTY_LINE_EM))
                p.kind == Paragraph.Kind.Subtitle -> emitText(p, Role.Subtitle, sheet.subtitle)
                p.kind == Paragraph.Kind.TextAuthor -> emitText(p, Role.TextAuthor, sheet.textAuthor)
                else -> emitText(p, Role.Paragraph, sheet.paragraph)
            }
        }

        private fun emitImage(image: Image) {
            val id = image.imageId ?: return // external images are not supported
            emit(ImageBlock(id, image.alt, Role.Image, sheet.image))
        }

        private fun emitEpigraph(epigraph: Epigraph) = group(spaceAfterEm = sheet.EPIGRAPH_SPACE_AFTER_EM) {
            within(Context(context.marginStartEm + sheet.EPIGRAPH_INDENT_EM, context.marginEndEm, italic = true)) {
                for (block in epigraph.content) {
                    if (block is Paragraph && block.kind == Paragraph.Kind.Normal && block.inlines.isNotEmpty()) {
                        emitText(block, Role.EpigraphText, sheet.epigraphText)
                    } else {
                        emitBlock(block)
                    }
                }
                epigraph.textAuthors.forEach { emitText(it, Role.TextAuthor, sheet.textAuthor) }
            }
        }

        private fun emitCite(cite: Cite) = group(sheet.CITE_SPACE_EM, sheet.CITE_SPACE_EM) {
            val start = blocks.size
            within(Context(context.marginStartEm + sheet.CITE_INDENT_EM, context.marginEndEm + sheet.CITE_INDENT_EM, context.italic)) {
                for (block in cite.content) {
                    if (block is Paragraph && block.kind == Paragraph.Kind.Normal && block.inlines.isNotEmpty()) {
                        emitText(block, Role.CiteText, sheet.citeText)
                    } else {
                        emitBlock(block)
                    }
                }
                cite.textAuthors.forEach { emitText(it, Role.TextAuthor, sheet.textAuthor) }
            }
            cite.id?.let { if (blocks.size > start) anchors.putIfAbsent(it, start) }
        }

        private fun emitPoem(poem: Poem) = group(sheet.POEM_SPACE_EM, sheet.POEM_SPACE_EM) {
            within(context.copy(marginStartEm = context.marginStartEm + sheet.POEM_INDENT_EM)) {
                poem.title?.let { emitTitle(it, sheet.poemTitle, Role.PoemTitle) }
                poem.epigraphs.forEach(::emitEpigraph)
                poem.stanzas.forEachIndexed { i, stanza ->
                    val gap = if (i < poem.stanzas.lastIndex) sheet.STANZA_GAP_EM else 0f
                    group(spaceAfterEm = gap) {
                        stanza.title?.let { emitTitle(it, sheet.stanzaTitle, Role.StanzaTitle) }
                        stanza.subtitle?.let { emitText(it, Role.StanzaTitle, sheet.stanzaTitle) }
                        stanza.verses.forEach { v ->
                            if (v.inlines.isEmpty()) emit(SpacerBlock(sheet.EMPTY_LINE_EM)) else emitText(v, Role.Verse, sheet.verse)
                        }
                    }
                }
                poem.textAuthors.forEach { emitText(it, Role.TextAuthor, sheet.textAuthor) }
                poem.date?.takeIf { it.isNotBlank() }?.let {
                    emit(TextBlock(it, emptyList(), Role.PoemDate, sheet.poemDate))
                }
            }
        }

        /** Tables are out of M1 scope: cells are shown as plain paragraphs so no text is lost. */
        private fun emitTable(table: Table) {
            for (row in table.rows) for (cell in row) {
                if (cell.inlines.isNotEmpty()) emitText(cell, Role.TableCell, sheet.tableCell)
            }
        }

        // ---- emission helpers -------------------------------------------------------

        private fun emitText(p: Paragraph, role: Role, style: BlockStyle) {
            val (text, spans) = flatten(p.inlines)
            if (text.isEmpty()) return
            val index = blocks.size
            emit(TextBlock(text, spans, role, style))
            p.id?.let { anchors.putIfAbsent(it, index) }
        }

        /** Adds a block, applying the inherited context and a pending page break. */
        private fun emit(block: LayoutBlock) {
            var style = block.style.copy(
                marginStartEm = block.style.marginStartEm + context.marginStartEm,
                marginEndEm = block.style.marginEndEm + context.marginEndEm,
                italic = block.style.italic || context.italic,
            )
            if (pageBreakPending) {
                style = style.copy(pageBreakBefore = true)
                pageBreakPending = false
            }
            blocks += block.withStyle(style)
        }

        /** The next emitted block starts a new page (no-op at the very start of the book). */
        private fun breakPage() {
            if (blocks.isNotEmpty()) pageBreakPending = true
        }

        private inline fun within(ctx: Context, body: () -> Unit) {
            val saved = context
            context = ctx
            try { body() } finally { context = saved }
        }

        /** Runs [body]; adds space before its first and after its last emitted block. */
        private inline fun group(spaceBeforeEm: Float = 0f, spaceAfterEm: Float = 0f, body: () -> Unit) {
            val start = blocks.size
            body()
            if (blocks.size == start) return
            if (spaceBeforeEm != 0f) patch(start) { it.copy(spaceBeforeEm = it.spaceBeforeEm + spaceBeforeEm) }
            if (spaceAfterEm != 0f) patch(blocks.lastIndex) { it.copy(spaceAfterEm = it.spaceAfterEm + spaceAfterEm) }
        }

        private inline fun patch(index: Int, change: (BlockStyle) -> BlockStyle) {
            blocks[index] = blocks[index].withStyle(change(blocks[index].style))
        }

        private inline fun patchRange(from: Int, change: (Int, BlockStyle) -> BlockStyle) {
            for (i in from..blocks.lastIndex) blocks[i] = blocks[i].withStyle(change(i, blocks[i].style))
        }
    }
}

/**
 * Flattens inline content into plain text plus style spans, applying [typography].
 * Inline images are dropped (M1).
 */
internal fun flatten(inlines: List<Inline>): Pair<String, List<Span>> {
    val text = StringBuilder()
    val spans = mutableListOf<Span>()
    fun walk(list: List<Inline>) {
        for (node in list) when (node) {
            is Text -> text.append(typography(node.text))
            is Styled -> {
                val start = text.length
                walk(node.children)
                if (text.length > start) spans += Span(start, text.length, node.style.toSpanStyle())
            }
            is Link -> {
                val start = text.length
                walk(node.children)
                if (text.length > start) spans += Span(start, text.length, SpanStyle.Link(node.href, node.isNote))
            }
            is InlineImage -> Unit
        }
    }
    walk(inlines)
    return text.toString() to spans.sortedWith(compareBy({ it.start }, { -it.end }))
}

/**
 * Chapter names for sibling sections whose titles are a converter's placeholder (B-3): when 3+
 * siblings share one title (az.lib.ru's Chekhov: every story is titled "Примечания") and a
 * section starts with a short all-bold paragraph (the real title, "САПОГИ"), that paragraph names
 * the chapter in the table of contents and the footer. The page itself is unchanged.
 */
internal fun chapterNames(sections: List<Section>): Map<Section, String> {
    val titles = sections.map { it.title?.plainText()?.trim().orEmpty() }
    val repeated = titles.filter { it.isNotEmpty() }.groupingBy { it }.eachCount().filterValues { it >= 3 }.keys
    if (repeated.isEmpty()) return emptyMap()
    val names = java.util.IdentityHashMap<Section, String>()
    for ((section, title) in sections.zip(titles)) {
        if (title !in repeated) continue
        val lead = section.content.asSequence()
            .takeWhile { it is EmptyLine || it is Paragraph }
            .filterIsInstance<Paragraph>()
            .firstOrNull { flatten(it.inlines).first.isNotBlank() } ?: continue
        val bold = lead.inlines.all { it is Styled && it.style == Styled.Style.Strong || it is Text && it.text.isBlank() }
        val text = flatten(lead.inlines).first.replace(Regex("[\\s\u00A0]+"), " ").trim()
        if (bold && text.length <= MAX_CHAPTER_NAME) names[section] = text
    }
    return names
}

private const val MAX_CHAPTER_NAME = 120

// NBSP spelled out in the patterns: `\s` matches it on Android (ICU regex) but not on the JVM.

/** Entity names whose `&` was lost by a broken converter ("MISDEEDS amp; REDRESS"); not inside words. */
private val BROKEN_ENTITY = Regex("(?<![\\p{L}\\p{N}&])(amp|quot|apos|lt|gt|nbsp);")
private val BROKEN_ENTITY_CHARS = mapOf("amp" to "&", "quot" to "\"", "apos" to "'", "lt" to "<", "gt" to ">", "nbsp" to "\u00A0")

/**
 * Book typography, as e-book converters do:
 * - a stand-alone `--` / `---` (typewriter dash, common in lib.ru texts) becomes an em dash `—`;
 * - a dash is bound to the preceding word with a no-break space, so a line never starts with it;
 * - entity names left without their `&` by broken converters (`amp;`, `quot;`, …) become the
 *   characters they stand for (M1 finding F8).
 * A dialogue dash at a paragraph start is not bound to the next word: Android stretches no-break
 * spaces when justifying, which made "— Word," a wide unbreakable unit; a break right after the
 * opening dash practically never happens.
 */
internal fun typography(text: String): String {
    // Regexes only where their trigger characters occur: typography ran on every paragraph and
    // took ~80 % of styling time (B-1).
    val hasEntity = ';' in text && BROKEN_ENTITY_CHARS.keys.any { "$it;" in text }
    val s = if (hasEntity) text.replace(BROKEN_ENTITY) { BROKEN_ENTITY_CHARS.getValue(it.groupValues[1]) } else text
    return bindDashesToPreviousWord(asciiDashes(s))
}

private fun Char.isSpaceOrNbsp() = isWhitespace() || this == '\u00A0'

/** A stand-alone `--` / `---` (between spaces or text ends) → `—`. */
private fun asciiDashes(s: String): String {
    var i = s.indexOf("--")
    if (i < 0) return s
    val out = StringBuilder(s.length)
    var copied = 0
    while (i >= 0) {
        var end = i
        while (end < s.length && s[end] == '-') end++
        val run = end - i
        val standAlone = (i == 0 || s[i - 1].isSpaceOrNbsp()) && (end == s.length || s[end].isSpaceOrNbsp())
        if (run in 2..3 && standAlone) {
            out.append(s, copied, i).append('—')
            copied = end
        }
        i = s.indexOf("--", end)
    }
    return if (copied == 0) s else out.append(s, copied, s.length).toString()
}

/** `word —` → `word\u00A0—` for a stand-alone em/en dash (followed by a space or the end). */
private fun bindDashesToPreviousWord(s: String): String {
    var chars: CharArray? = null
    for (i in 1 until s.length) {
        val c = s[i]
        if (c != '—' && c != '–') continue
        val before = s[i - 1]
        if (before != ' ' && before != '\u00A0') continue
        val after = s.getOrNull(i + 1)
        if (after != null && !after.isSpaceOrNbsp()) continue
        if (before == ' ') (chars ?: s.toCharArray().also { chars = it })[i - 1] = '\u00A0'
    }
    return chars?.let(::String) ?: s
}

private fun Styled.Style.toSpanStyle(): SpanStyle = when (this) {
    Styled.Style.Strong -> SpanStyle.Bold
    Styled.Style.Emphasis -> SpanStyle.Italic
    Styled.Style.Strikethrough -> SpanStyle.Strikethrough
    Styled.Style.Sub -> SpanStyle.Subscript
    Styled.Style.Sup -> SpanStyle.Superscript
    Styled.Style.Code -> SpanStyle.Monospace
}

private fun Title.plainText(): String =
    paragraphs.map { flatten(it.inlines).first }.filter { it.isNotBlank() }.joinToString(" ")
