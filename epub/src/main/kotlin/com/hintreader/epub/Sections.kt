package com.hintreader.epub

import com.hintreader.book.Block
import com.hintreader.book.EmptyLine
import com.hintreader.book.Image
import com.hintreader.book.Section
import com.hintreader.book.Title

/**
 * Cuts the flat text into chapters where the file's table of contents points, or, without one, at
 * the headings. Pages before the first chapter (title page, imprint) become sections of their own.
 * Text that follows a chapter in another file belongs to it: converters split long chapters.
 */
internal object Sections {

    private class Start(val index: Int, val depth: Int, val name: String?)

    private class Open(val depth: Int, val title: Title?, val name: String?, val content: MutableList<Block> = mutableListOf()) {
        fun close() = Section(null, title, emptyList(), null, emptyList(), content.toList(), name)
    }

    fun build(documents: List<Document>, contents: List<ContentsEntry>): List<Section> {
        val items = documents.flatMap { it.items }
        val starts = fromContents(items, documents, contents).ifEmpty { fromHeadings(items) }.groupBy { it.index }
        val documentStarts = documents.runningFold(0) { sum, d -> sum + d.items.size }.toSet()

        val result = mutableListOf<Section>()
        val open = ArrayDeque<Open>()
        fun closeTo(depth: Int) {
            while (open.isNotEmpty() && open.last().depth >= depth) {
                val section = open.removeLast().close()
                if (section.title == null && section.content.isEmpty()) continue
                if (open.isEmpty()) result += section else open.last().content += section
            }
        }

        var i = 0
        var beforeFirst = true
        while (i < items.size) {
            val here = starts[i]
            if (here != null) {
                beforeFirst = false
                val (title, lead, next) = titleAt(items, i) { it in starts }
                here.forEachIndexed { n, start ->
                    closeTo(start.depth)
                    // Several entries at one place (a part and its first chapter): the last has the title.
                    open += Open(start.depth, title.takeIf { n == here.lastIndex }, start.name)
                }
                open.last().content += lead
                i = next
                continue
            }
            if (open.isEmpty() || beforeFirst && i in documentStarts) {
                closeTo(1)
                open += Open(1, null, null)
            }
            open.last().content += items[i].block
            i++
        }
        closeTo(1)
        return result
    }

    /** The headings at [from], pictures before them, and the index after both; without a heading, the one block at [from]. */
    private fun titleAt(items: List<Item>, from: Int, isStart: (Int) -> Boolean): Triple<Title?, List<Block>, Int> {
        var i = from
        while (i < items.size && (items[i].block is Image || items[i].block is EmptyLine) && (i == from || !isStart(i))) i++
        val lead = items.subList(from, i).map { it.block }
        val lines = mutableListOf<Title>()
        while (i < items.size && items[i].block is Title && (i == from || !isStart(i))) lines += items[i++].block as Title
        if (lines.isEmpty()) return Triple(null, listOf(items[from].block), from + 1)
        return Triple(Title(lines.flatMap { it.paragraphs }), lead, i)
    }

    private fun fromContents(items: List<Item>, documents: List<Document>, contents: List<ContentsEntry>): List<Start> {
        if (contents.isEmpty()) return emptyList()
        val byId = HashMap<String, Int>()
        items.forEachIndexed { i, item -> item.ids.forEach { byId.putIfAbsent(it, i) } }
        val paths = documents.mapTo(mutableSetOf()) { it.path }
        val found = contents.mapNotNull { e ->
            val target = byId[e.target] ?: byId[e.target.substringBefore('#')].takeIf { e.target.substringBefore('#') in paths }
            target?.let { Start(it, e.depth, e.title) }
        }
        // Entries out of reading order (a list of maps after the chapters) would cut chapters apart.
        var last = -1
        return found.filter { (it.index >= last).also { ok -> if (ok) last = it.index } }
    }

    private fun fromHeadings(items: List<Item>): List<Start> {
        val levels = items.mapNotNull { it.level }.distinct().sorted().take(MAX_DEPTH)
        return items.withIndex().filter { (i, item) -> item.level in levels && (i == 0 || items[i - 1].level == null || items[i - 1].level!! < item.level!!) }
            .map { (i, item) -> Start(i, levels.indexOf(item.level) + 1, null) }
    }

    private const val MAX_DEPTH = 3
}
