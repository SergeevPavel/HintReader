package com.hintreader.epub

import com.hintreader.book.Inline
import com.hintreader.book.Link
import com.hintreader.book.Paragraph
import com.hintreader.book.Section
import com.hintreader.book.Styled
import com.hintreader.book.Text
import com.hintreader.book.Title
import com.hintreader.book.mapParagraphs

/**
 * Points links at the ids the paragraphs have (`#id`) and marks the footnote ones: those the file
 * says are (`epub:type="noteref"`), and short marks ([1], ¹, *) that lead to a later paragraph.
 * The way back from the note leads to an earlier one, so it is not taken for a mark.
 */
internal object Links {

    private val BRACKETED = Regex("^[\\[({]\\s*([0-9]{1,4}|[a-zA-Z]|[ivxlc]+|[*†‡§]+)\\s*[])}]$")
    private val SYMBOL = Regex("^[*†‡§]+$")
    private val NUMBER = Regex("^([0-9]{1,4}|[a-z])$")
    /** Anchors of printed pages: an index or a list of plates leads to them, not to notes. */
    private val PAGE = Regex("#(p|pg|page)[_-]?[0-9ivxlc]+$", RegexOption.IGNORE_CASE)

    fun resolve(sections: List<Section>, documents: List<Document>): List<Section> {
        val aliases = HashMap<String, String>().apply { documents.forEach { putAll(it.aliases) } }
        val order = HashMap<String, Int>()
        var n = 0
        sections.forEach { s -> s.mapParagraphs { p -> p.also { p.id?.let { order[it] = n }; n++ } } }
        val titles = mutableSetOf<String>()
        fun collect(section: Section) {
            section.title?.paragraphs?.mapNotNullTo(titles) { it.id }
            section.content.forEach { b ->
                if (b is Section) collect(b) else if (b is Title) b.paragraphs.mapNotNullTo(titles) { it.id }
            }
        }
        sections.forEach(::collect)

        n = 0
        fun convert(list: List<Inline>, raised: Boolean): List<Inline> = list.flatMap { node ->
            when (node) {
                is Styled -> {
                    val sup = node.style == Styled.Style.Sup
                    val children = convert(node.children, raised || sup)
                    // Note marks are raised by the reader: raised twice, they would be tiny.
                    if (sup && children.any(::isNoteLink) && children.all { isNoteLink(it) || it is Text && it.text.isBlank() }) children
                    else listOf(node.copy(children = children))
                }
                is Link -> {
                    val target = aliases[node.href]
                    val children = convert(node.children, raised)
                    if (target == null) {
                        // External, or to a place that is not in the book: then only the text is left.
                        if (isExternal(node.href)) listOf(Link(node.href, isNote = false, children)) else children
                    } else {
                        val later = order.getValue(target) > n && target !in titles
                        val isNote = later && (node.isNote || isMark(node, raised)) && !PAGE.containsMatchIn(node.href)
                        listOf(Link("#$target", isNote, if (isNote) children.flatMap(::lowered) else children))
                    }
                }
                else -> listOf(node)
            }
        }
        return sections.map { s ->
            s.mapParagraphs { p: Paragraph -> p.copy(inlines = convert(p.inlines, raised = false)).also { n++ } } as Section
        }
    }

    private fun isNoteLink(node: Inline) = node is Link && node.isNote

    private fun lowered(node: Inline): List<Inline> = if (node is Styled && node.style == Styled.Style.Sup) node.children else listOf(node)

    private fun isMark(link: Link, raised: Boolean): Boolean {
        val text = plain(link.children).trim()
        val sup = raised || link.children.all { it is Styled && it.style == Styled.Style.Sup }
        return BRACKETED.matches(text) || SYMBOL.matches(text) || sup && NUMBER.matches(text)
    }
}
