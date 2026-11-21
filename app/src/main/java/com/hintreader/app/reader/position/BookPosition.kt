package com.hintreader.app.reader.position

import com.hintreader.app.reader.layout.Anchor
import com.hintreader.app.reader.style.SpacerBlock
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.app.reader.style.TextBlock

/**
 * A reading position that survives changes to how a book is parsed and styled (B-2).
 *
 * Block indices shift whenever the parser or styler splits a book differently (paragraphs
 * re-joined, titles detected, typography), so positions are stored in terms of the book's
 * text only: [offset] = number of letters and digits before the position, in reading order.
 * Whitespace, punctuation, dashes and block boundaries do not count, so they may change
 * freely. [context] (the next letters and digits, lower-cased) re-anchors the position
 * exactly when the count itself has drifted (text added or removed before it).
 */
data class BookPosition(
    val offset: Int,
    val context: String,
    /** [offset] relative to all letters and digits of the book, 0..1 (library progress). */
    val progress: Float,
)

/**
 * Maps between [Anchor]s of one styled book and [BookPosition]s. Immutable after
 * construction and thread-safe; building it scans the book's text once (a few ms per MB).
 */
class PositionIndex(private val book: StyledBook) {

    /** Letters and digits of the whole book, lower-cased, in reading order. */
    private val normalized: String

    /** `blockStart[i]` = letters and digits before block `i`; `blockStart[size]` = total. */
    private val blockStart: IntArray

    init {
        val blocks = book.blocks
        val text = StringBuilder()
        blockStart = IntArray(blocks.size + 1)
        for ((i, block) in blocks.withIndex()) {
            blockStart[i] = text.length
            if (block is TextBlock) for (c in block.text) if (c.isLetterOrDigit()) text.append(c.lowercaseChar())
        }
        blockStart[blocks.size] = text.length
        normalized = text.toString()
    }

    val total: Int get() = normalized.length

    fun positionOf(anchor: Anchor): BookPosition {
        val blockIndex = anchor.blockIndex.coerceIn(0, book.blocks.size)
        var offset = blockStart[blockIndex]
        val block = book.blocks.getOrNull(blockIndex)
        if (block is TextBlock) {
            val end = anchor.charOffset.coerceIn(0, block.text.length)
            for (i in 0 until end) if (block.text[i].isLetterOrDigit()) offset++
        }
        val context = normalized.substring(offset, minOf(total, offset + CONTEXT_LENGTH))
        return BookPosition(offset, context, if (total == 0) 0f else offset.toFloat() / total)
    }

    fun anchorOf(position: BookPosition): Anchor {
        if (book.blocks.isEmpty()) return Anchor.START
        return anchorAt(locate(position))
    }

    /**
     * Offset in [normalized] of [position]: the occurrence of its context nearest to the stored
     * offset, or the stored offset itself when the context no longer occurs in the book.
     */
    private fun locate(position: BookPosition): Int {
        val expected = position.offset.coerceIn(0, total)
        val context = position.context
        if (context.isEmpty()) return expected
        var best = -1
        var i = normalized.indexOf(context)
        while (i >= 0) {
            if (best < 0 || kotlin.math.abs(i - expected) < kotlin.math.abs(best - expected)) best = i
            if (i > expected) break // later occurrences are only farther away
            i = normalized.indexOf(context, i + 1)
        }
        return if (best >= 0) best else expected
    }

    /**
     * The anchor just before the [offset]-th letter or digit. When that character is the first
     * one of its block, the anchor moves back to the first non-spacer block after the previous
     * text, so a page starting with an image (or a title before it) is found again.
     */
    private fun anchorAt(offset: Int): Anchor {
        val blocks = book.blocks
        // Block holding character `offset` (the first block whose range ends after it).
        val holder = blockOf(offset)
        // Block holding the character before it, or -1 at the start of the book.
        val previous = if (offset == 0) -1 else blockOf(offset - 1)
        if (holder == previous) return Anchor(holder, charIndex(holder, offset - blockStart[holder]))
        var start = previous + 1
        while (start < holder && blocks[start] is SpacerBlock) start++
        return Anchor(minOf(start, blocks.lastIndex), 0)
    }

    /** Index of the block containing letter/digit number [offset]; past the end: block count. */
    private fun blockOf(offset: Int): Int {
        // Last block with blockStart <= offset whose range is non-empty and contains offset.
        var lo = 0
        var hi = book.blocks.size
        while (lo < hi) { // first i with blockStart[i + 1] > offset
            val mid = (lo + hi) / 2
            if (blockStart[mid + 1] > offset) hi = mid else lo = mid + 1
        }
        return lo
    }

    /** Char index in text block [blockIndex] of its [n]-th letter or digit. */
    private fun charIndex(blockIndex: Int, n: Int): Int {
        val text = (book.blocks[blockIndex] as TextBlock).text
        var seen = 0
        for ((i, c) in text.withIndex()) {
            if (c.isLetterOrDigit()) {
                if (seen == n) return i
                seen++
            }
        }
        return text.length
    }

    companion object {
        /** Long enough to be unique in a book, short enough to survive small edits nearby. */
        const val CONTEXT_LENGTH = 32
    }
}
