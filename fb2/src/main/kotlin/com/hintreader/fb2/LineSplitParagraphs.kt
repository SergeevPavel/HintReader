package com.hintreader.fb2

import com.hintreader.fb2.model.Block
import com.hintreader.fb2.model.EmptyLine
import com.hintreader.fb2.model.Fb2Book
import com.hintreader.fb2.model.Inline
import com.hintreader.fb2.model.InlineImage
import com.hintreader.fb2.model.Link
import com.hintreader.fb2.model.Paragraph
import com.hintreader.fb2.model.Section
import com.hintreader.fb2.model.Styled
import com.hintreader.fb2.model.Text

/**
 * Re-joins paragraphs of books converted line by line (e.g. az.lib.ru's Chekhov): every printed
 * line became its own `<p>` and real paragraphs are separated by `<empty-line/>`, so sentences
 * are broken across "paragraphs" ("…с желтым лицом," | "табачным носом…").
 *
 * Detection (whole book): at least [MIN_SPLIT_SHARE] of adjacent paragraph pairs (and at least
 * [MIN_SPLIT_PAIRS]) look split — the first does not end a sentence and the second starts in
 * lower case. In normal books this share is ~0 %; in the line-split Chekhov edition it is 82 %.
 *
 * Repair: in each section, a run of consecutive plain paragraphs becomes one paragraph; a single
 * `<empty-line/>` between paragraphs is dropped (paragraph spacing replaces it); a run of several
 * empty lines becomes one.
 */
internal object LineSplitParagraphs {
    const val MIN_SPLIT_SHARE = 0.3
    const val MIN_SPLIT_PAIRS = 20
    private const val SENTENCE_END = ".!?…:;»\"')*"

    fun join(book: Fb2Book): Fb2Book {
        val main = book.mainBody ?: return book
        var pairs = 0
        var splits = 0
        fun count(blocks: List<Block>) {
            blocks.filterIsInstance<Section>().forEach { count(it.content) }
            for ((a, b) in blocks.zipWithNext()) {
                if (a !is Paragraph || b !is Paragraph || a.kind != Paragraph.Kind.Normal || b.kind != Paragraph.Kind.Normal) continue
                val end = plain(a.inlines).trimEnd(' ', '\u00A0')
                val start = plain(b.inlines).trimStart(' ', '\u00A0')
                if (end.isEmpty() || start.isEmpty()) continue
                pairs++
                if (end.last() !in SENTENCE_END && start.first().isLowerCase()) splits++
            }
        }
        count(main.sections)
        if (splits < MIN_SPLIT_PAIRS || splits < pairs * MIN_SPLIT_SHARE) return book

        val sections = main.sections.map { joinSection(it) }
        return book.copy(bodies = book.bodies.map { if (it === main) main.copy(sections = sections) else it })
    }

    private fun joinSection(section: Section): Section = section.copy(content = joinBlocks(section.content))

    private fun joinBlocks(blocks: List<Block>): List<Block> {
        val out = mutableListOf<Block>()
        val run = mutableListOf<Paragraph>()
        var emptyLines = 0
        fun flushRun() {
            if (run.isEmpty()) return
            val inlines = run.flatMapIndexed { i, p -> if (i == 0) p.inlines else listOf(Text(" ")) + p.inlines }
            out += Paragraph(run.firstNotNullOfOrNull { it.id }, normalizeWhitespace(inlines))
            run.clear()
        }
        fun flushEmpty() {
            // One empty line between paragraphs was only a separator; keep one for longer runs.
            if (emptyLines >= 2 || (emptyLines == 1 && out.isNotEmpty() && out.last() !is Paragraph)) out += EmptyLine
            emptyLines = 0
        }
        for (block in blocks) {
            when {
                block is EmptyLine -> { flushRun(); emptyLines++ }
                block is Paragraph && block.kind == Paragraph.Kind.Normal && block.inlines.isNotEmpty() -> {
                    flushEmpty()
                    run += block
                }
                else -> {
                    flushRun()
                    flushEmpty()
                    out += if (block is Section) joinSection(block) else block
                }
            }
        }
        flushRun()
        if (emptyLines >= 2) out += EmptyLine
        return out
    }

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
