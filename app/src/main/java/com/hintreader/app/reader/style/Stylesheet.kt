package com.hintreader.app.reader.style

/**
 * Default look, modelled on common e-reader defaults: justified body text with first-line indent,
 * centered bold titles, indented italic epigraphs, indented poems, right-aligned text authors.
 */
object Stylesheet {
    /**
     * Space between paragraphs. Needed also because Android adds no line spacing
     * after a paragraph's last line, which made paragraph gaps smaller than line gaps.
     */
    const val PARAGRAPH_GAP_EM = 0.5f
    val paragraph = BlockStyle(align = Align.Justify, firstLineIndentEm = 1.5f, spaceBeforeEm = PARAGRAPH_GAP_EM)

    val bookTitle = BlockStyle(fontScale = 1.6f, bold = true, align = Align.Center, spaceAfterEm = 1.5f, keepWithNext = true)

    /** depth 1 = top-level section of the body. */
    fun sectionTitle(depth: Int) = when (depth) {
        1 -> BlockStyle(fontScale = 1.4f, bold = true, align = Align.Center, spaceAfterEm = 1f, keepWithNext = true)
        2 -> BlockStyle(fontScale = 1.25f, bold = true, align = Align.Center, spaceBeforeEm = 1.5f, spaceAfterEm = 0.75f, keepWithNext = true)
        else -> BlockStyle(fontScale = 1.1f, bold = true, align = Align.Center, spaceBeforeEm = 1f, spaceAfterEm = 0.5f, keepWithNext = true)
    }

    val subtitle = BlockStyle(bold = true, align = Align.Center, spaceBeforeEm = 0.75f, spaceAfterEm = 0.5f, keepWithNext = true)

    /** Epigraph container: indented from the start, italic, space after. */
    const val EPIGRAPH_INDENT_EM = 6f
    const val EPIGRAPH_SPACE_AFTER_EM = 1f
    val epigraphText = BlockStyle(italic = true, align = Align.Justify)

    val textAuthor = BlockStyle(italic = true, align = Align.End)

    /** Poem container: indented, space around; stanzas separated. */
    const val POEM_INDENT_EM = 2.5f
    const val POEM_SPACE_EM = 0.75f
    const val STANZA_GAP_EM = 0.75f
    val poemTitle = BlockStyle(bold = true, align = Align.Start, spaceAfterEm = 0.5f, keepWithNext = true)
    val stanzaTitle = BlockStyle(bold = true, align = Align.Start, spaceAfterEm = 0.25f, keepWithNext = true)
    /**
     * A verse longer than the line wraps with its continuation indented and at single spacing,
     * as close as the next verse (one-line verse blocks get no spacing below them) (B-4).
     */
    val verse = BlockStyle(align = Align.Start, hangingIndentEm = 1.5f, lineSpacing = 1f)
    val poemDate = BlockStyle(italic = true, align = Align.End)

    /** Cite container: indented on both sides, space around. */
    const val CITE_INDENT_EM = 2f
    const val CITE_SPACE_EM = 0.75f
    val citeText = BlockStyle(align = Align.Justify, firstLineIndentEm = 1.5f)

    val image = BlockStyle(align = Align.Center, spaceBeforeEm = 0.5f, spaceAfterEm = 0.5f)
    val cover = BlockStyle(align = Align.Center)

    val tableCell = BlockStyle(align = Align.Start)

    const val EMPTY_LINE_EM = 1f
}
