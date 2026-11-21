package com.bookreader.fb2

import com.bookreader.fb2.model.Block
import com.bookreader.fb2.model.EmptyLine
import com.bookreader.fb2.model.Inline
import com.bookreader.fb2.model.InlineImage
import com.bookreader.fb2.model.Link
import com.bookreader.fb2.model.Paragraph
import com.bookreader.fb2.model.Poem
import com.bookreader.fb2.model.Stanza
import com.bookreader.fb2.model.Styled
import com.bookreader.fb2.model.Text

/**
 * Recovers structure from "preformatted" paragraphs: plain-text editions (common on lib.ru)
 * converted to FB2 by wrapping the whole text in one `<p>`, where line breaks and indentation
 * carry the structure. In FB2 such line breaks are just whitespace, so verse would collapse
 * into one wall of text.
 *
 * Detection: a paragraph with at least [MIN_LINES] non-blank lines. Normal FB2 paragraphs
 * are on one line, or wrapped by an XML pretty-printer (handled: see paragraph rule below).
 *
 * Rebuilding, chunk by chunk (chunks are separated by blank lines):
 * - a chunk whose lines are all indented by at least [VERSE_INDENT] and at most
 *   [VERSE_MAX_LENGTH] long is a stanza (one verse per line); consecutive stanzas form a poem;
 * - any other chunk is prose: a line indented more than the chunk's base indentation starts a
 *   new paragraph, other lines continue the current one (hard-wrapped text is re-joined);
 * - two or more blank lines in a row become an empty line.
 * Inline styles (emphasis etc.) are kept, split at line breaks.
 */
internal object Preformatted {
    const val MIN_LINES = 8
    const val VERSE_INDENT = 6
    const val VERSE_MAX_LENGTH = 70

    fun detect(inlines: List<Inline>): Boolean =
        plain(inlines).split('\n').count { it.isNotBlank() } >= MIN_LINES

    private class Line(val inlines: List<Inline>, val text: String) {
        val blank get() = text.isBlank()
        val indent: Int = text.takeWhile { it == ' ' || it == '\t' }.fold(0) { acc, c -> acc + if (c == '\t') 4 else 1 }
        val length get() = text.trim().length
    }

    fun toBlocks(inlines: List<Inline>): List<Block> {
        val lines = splitLines(inlines).map { Line(it, plain(it)) }
        val blocks = mutableListOf<Block>()
        val stanzas = mutableListOf<Stanza>()
        fun flushPoem() {
            if (stanzas.isNotEmpty()) blocks += Poem(null, emptyList(), stanzas.toList(), emptyList(), null)
            stanzas.clear()
        }

        var i = 0
        var blankRun = 0
        while (i < lines.size) {
            if (lines[i].blank) { blankRun++; i++; continue }
            if (blankRun >= 2 && blocks.isNotEmpty() || blankRun >= 2 && stanzas.isNotEmpty()) {
                flushPoem()
                blocks += EmptyLine
            }
            blankRun = 0
            val start = i
            while (i < lines.size && !lines[i].blank) i++
            val chunk = lines.subList(start, i)
            val isStanza = chunk.all { it.indent >= VERSE_INDENT && it.length <= VERSE_MAX_LENGTH }
            if (isStanza) {
                stanzas += Stanza(null, null, chunk.map { Paragraph(null, normalizeWhitespace(it.inlines)) })
            } else {
                flushPoem()
                blocks += prose(chunk, isFirstChunk = start == 0)
            }
        }
        flushPoem()
        return blocks
    }

    /** Re-joins hard-wrapped lines; an extra-indented line starts a new paragraph. */
    private fun prose(chunk: List<Line>, isFirstChunk: Boolean): List<Paragraph> {
        // The very first line follows "<p>" directly, so its indentation is meaningless.
        val measured = if (isFirstChunk) chunk.drop(1) else chunk
        val base = measured.minOfOrNull { it.indent } ?: 0
        val paragraphs = mutableListOf<Paragraph>()
        var current = mutableListOf<Inline>()
        chunk.forEachIndexed { index, line ->
            val startsParagraph = index > 0 && line.indent > base + 1
            if (startsParagraph && current.isNotEmpty()) {
                paragraphs += Paragraph(null, normalizeWhitespace(current))
                current = mutableListOf()
            }
            if (current.isNotEmpty()) current += Text(" ")
            current += line.inlines
        }
        if (current.isNotEmpty()) paragraphs += Paragraph(null, normalizeWhitespace(current))
        return paragraphs.filter { it.inlines.isNotEmpty() }
    }

    /** Splits inline content at '\n', duplicating style wrappers across line breaks. */
    private fun splitLines(inlines: List<Inline>): List<List<Inline>> {
        val lines = mutableListOf(mutableListOf<Inline>())
        for (node in inlines) {
            when (node) {
                is Text -> node.text.split('\n').forEachIndexed { k, part ->
                    if (k > 0) lines += mutableListOf<Inline>()
                    if (part.isNotEmpty()) lines.last() += Text(part)
                }
                is Styled -> splitLines(node.children).forEachIndexed { k, sub ->
                    if (k > 0) lines += mutableListOf<Inline>()
                    if (sub.isNotEmpty()) lines.last() += node.copy(children = sub)
                }
                is Link -> splitLines(node.children).forEachIndexed { k, sub ->
                    if (k > 0) lines += mutableListOf<Inline>()
                    if (sub.isNotEmpty()) lines.last() += node.copy(children = sub)
                }
                is InlineImage -> lines.last() += node
            }
        }
        return lines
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
