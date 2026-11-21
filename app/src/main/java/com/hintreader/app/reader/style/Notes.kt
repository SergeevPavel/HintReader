package com.hintreader.app.reader.style

/**
 * The text of the note a link points to (B-7): blocks from the link target up to the next
 * anchored block (the next note), at most [MAX_NOTE_BLOCKS], stopping at a forced page break
 * (the end of the notes). Works for FB2 note sections (`<section id="n1">`) and for notes
 * recovered from plain text (paragraphs `note-61`). Null if the target is unknown.
 */
fun StyledBook.note(href: String): List<TextBlock>? {
    val start = anchors[href.removePrefix("#")] ?: return null
    val next = anchors.values.filter { it > start }.minOrNull() ?: blocks.size
    val result = mutableListOf<TextBlock>()
    for (i in start until minOf(next, start + MAX_NOTE_BLOCKS, blocks.size)) {
        val block = blocks[i]
        if (i > start && block.style.pageBreakBefore) break
        if (block is TextBlock && block.text.isNotBlank()) result += block
    }
    return result.takeIf { it.isNotEmpty() }
}

private const val MAX_NOTE_BLOCKS = 40
