package com.hintreader.fb2

import com.hintreader.fb2.model.Block
import com.hintreader.fb2.model.Cite
import com.hintreader.fb2.model.Epigraph
import com.hintreader.fb2.model.Fb2Book
import com.hintreader.fb2.model.Inline
import com.hintreader.fb2.model.InlineImage
import com.hintreader.fb2.model.Link
import com.hintreader.fb2.model.Paragraph
import com.hintreader.fb2.model.Poem
import com.hintreader.fb2.model.Section
import com.hintreader.fb2.model.Stanza
import com.hintreader.fb2.model.Styled
import com.hintreader.fb2.model.Table
import com.hintreader.fb2.model.Text
import com.hintreader.fb2.model.Title

/**
 * Recovers footnotes from books that keep them as plain text (e.g. az.lib.ru's War and Peace):
 * references are digits glued to the preceding word or punctuation (`Charmant,61`) and the notes
 * are the last section, titled "Примечания"/"Notes", with paragraphs like `61 Прелестно,`.
 *
 * References become note links (`Link(type = "note")`, rendered as superscript marks) and note
 * paragraphs get ids (`note-N`) for future note popups. Matching follows reading order and only
 * accepts the next expected note number (allowing a few missing ones), so years, ranges
 * (`1805-1812`) or formulas are not mistaken for references.
 *
 * Books with real FB2 note links (`<a type="note">`) are left untouched.
 */
internal object PlainFootnotes {

    private val NOTES_TITLE = Regex("примечани|комментари|сноск|notes|footnotes|comments|endnotes", RegexOption.IGNORE_CASE)
    // NBSP spelled out: `\s` matches it on Android (ICU) but not on the JVM.
    private val NOTE_PARAGRAPH = Regex("^[\\s\u00A0]*(\\d{1,4})[\\s\u00A0]+[^\\s\u00A0]")

    /**
     * A reference: 1–4 digits right after a letter, punctuation other than a hyphen/bracket, or a
     * typewriter dash `--` (`heureuse... --119`); a single hyphen is a range (`1805-1812`).
     */
    private val REFERENCE = Regex("(?<=[\\p{L}.,;:!?»\"')…]|--)(\\d{1,4})(?!\\d)")

    /** How many note numbers may be skipped (references missing from the text). */
    private const val MAX_SKIP = 3

    fun link(book: Fb2Book): Fb2Book {
        val main = book.mainBody ?: return book
        if (hasNoteLinks(book)) return book
        val notesIndex = main.sections.indexOfLast { isNotesSection(it) }
        if (notesIndex <= 0) return book

        val notes = main.sections[notesIndex]
        // Numbering may not start at 1 (e.g. continued across volumes: War and Peace vol. 4 → 880+).
        val numbers = notes.content.filterIsInstance<Paragraph>()
            .mapNotNull { NOTE_PARAGRAPH.find(plain(it.inlines))?.groupValues?.get(1)?.toInt() }
            .toSortedSet()
        if (numbers.isEmpty()) return book
        var expected = numbers.first()
        var linked = 0
        val linkedText = main.sections.subList(0, notesIndex).map { section ->
            mapParagraphs(section) { p ->
                val (inlines, next, count) = linkReferences(p.inlines, expected, numbers)
                expected = next
                linked += count
                p.copy(inlines = inlines)
            } as Section
        }
        if (linked == 0) return book // no reference found: not this pattern
        val notesWithIds = notes.copy(
            content = notes.content.map { b ->
                if (b is Paragraph && b.id == null) {
                    NOTE_PARAGRAPH.find(plain(b.inlines))?.let { b.copy(id = "note-${it.groupValues[1]}") } ?: b
                } else {
                    b
                }
            },
        )
        val sections = linkedText + notesWithIds + main.sections.drop(notesIndex + 1)
        return book.copy(bodies = book.bodies.map { if (it === main) main.copy(sections = sections) else it })
    }

    private fun isNotesSection(section: Section): Boolean {
        val title = section.title?.paragraphs?.joinToString(" ") { plain(it.inlines) } ?: return false
        if (!NOTES_TITLE.containsMatchIn(title)) return false
        val paragraphs = section.content.filterIsInstance<Paragraph>().filter { it.inlines.isNotEmpty() }
        return paragraphs.isNotEmpty() && paragraphs.count { NOTE_PARAGRAPH.containsMatchIn(plain(it.inlines)) } * 2 >= paragraphs.size
    }

    /**
     * Links the references found in [inlines]: only numbers in [numbers], from the expected one up
     * to [MAX_SKIP] notes further. Returns the new inlines, the next expected number and the count.
     */
    private fun linkReferences(inlines: List<Inline>, firstExpected: Int, numbers: java.util.SortedSet<Int>): Triple<List<Inline>, Int, Int> {
        var expected = firstExpected
        var count = 0
        // The reference may follow text in another node (`<emphasis>Vicomte</emphasis>4`):
        // the previous character is carried across nodes for the look-behind.
        var previous = ""
        fun walk(list: List<Inline>): List<Inline> = list.flatMap { node ->
            when (node) {
                // A reference needs a digit in this node (cheap check: the regex is slow).
                is Text if node.text.none { it in '0'..'9' } -> listOf(node).also {
                    if (node.text.isNotEmpty()) previous = node.text.takeLast(1)
                }
                is Text -> {
                    val probe = previous + node.text
                    val shift = previous.length
                    val out = mutableListOf<Inline>()
                    var last = 0
                    for (m in REFERENCE.findAll(probe)) {
                        if (m.range.first < shift) continue
                        val n = m.value.toInt()
                        if (n !in numbers || n < expected || numbers.subSet(expected, n).size > MAX_SKIP) continue
                        val start = m.range.first - shift
                        if (start > last) out += Text(node.text.substring(last, start))
                        out += Link("#note-$n", "note", listOf(Text(m.value)))
                        last = m.range.last + 1 - shift
                        expected = n + 1
                        count++
                    }
                    if (node.text.isNotEmpty()) previous = node.text.takeLast(1)
                    if (last == 0) listOf(node) else out + listOfNotNull(node.text.substring(last).takeIf { it.isNotEmpty() }?.let(::Text))
                }
                is Styled -> listOf(node.copy(children = walk(node.children)))
                is Link -> listOf(node).also { plain(node.children).takeLast(1).takeIf { it.isNotEmpty() }?.let { previous = it } }
                is InlineImage -> listOf(node)
            }
        }
        val result = walk(inlines)
        return Triple(result, expected, count)
    }

    private fun hasNoteLinks(book: Fb2Book): Boolean {
        var found = false
        book.bodies.forEach { body ->
            body.sections.forEach { s ->
                mapParagraphs(s) { p ->
                    if (!found && containsNoteLink(p.inlines)) found = true
                    p
                }
            }
        }
        return found
    }

    private fun containsNoteLink(inlines: List<Inline>): Boolean = inlines.any {
        when (it) {
            is Link -> it.type == "note"
            is Styled -> containsNoteLink(it.children)
            else -> false
        }
    }

    /** Applies [f] to every paragraph of [block] in reading order. */
    private fun mapParagraphs(block: Block, f: (Paragraph) -> Paragraph): Block = when (block) {
        is Paragraph -> f(block)
        is Section -> block.copy(
            title = block.title?.let { mapTitle(it, f) },
            epigraphs = block.epigraphs.map { mapParagraphs(it, f) as Epigraph },
            annotation = block.annotation.map { mapParagraphs(it, f) },
            content = block.content.map { mapParagraphs(it, f) },
        )
        is Title -> mapTitle(block, f)
        is Epigraph -> block.copy(content = block.content.map { mapParagraphs(it, f) }, textAuthors = block.textAuthors.map(f))
        is Cite -> block.copy(content = block.content.map { mapParagraphs(it, f) }, textAuthors = block.textAuthors.map(f))
        is Poem -> block.copy(
            title = block.title?.let { mapTitle(it, f) },
            epigraphs = block.epigraphs.map { mapParagraphs(it, f) as Epigraph },
            stanzas = block.stanzas.map { s -> Stanza(s.title?.let { mapTitle(it, f) }, s.subtitle?.let(f), s.verses.map(f)) },
            textAuthors = block.textAuthors.map(f),
        )
        is Table -> block.copy(rows = block.rows.map { row -> row.map(f) })
        else -> block
    }

    private fun mapTitle(title: Title, f: (Paragraph) -> Paragraph) = Title(title.paragraphs.map(f))

    private fun plain(inlines: List<Inline>): String = buildString {
        fun walk(list: List<Inline>) {
            for (n in list) when (n) {
                is Text -> append(n.text)
                is Styled -> walk(n.children)
                is Link -> walk(n.children)
                is InlineImage -> Unit
            }
        }
        walk(inlines)
    }
}
