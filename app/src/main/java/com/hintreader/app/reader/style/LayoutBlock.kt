package com.hintreader.app.reader.style

import com.hintreader.fb2.model.Binary

/**
 * Output of [BlockStyler]: the book as a flat list of blocks ready for pagination.
 *
 * Pure Kotlin (no Android types) so styling is unit-tested on the JVM. Lengths are in `em`
 * (multiples of the base font size); the paginator converts them to pixels.
 * A reading position is `(index in [blocks], char offset in the block's text)`.
 */
data class StyledBook(
    val blocks: List<LayoutBlock>,
    /** Section titles, in reading order. */
    val toc: List<TocEntry>,
    /** FB2 `id` (sections, paragraphs, cites) → block index, for links/notes. */
    val anchors: Map<String, Int>,
    /** Images referenced by [ImageBlock]s, keyed by binary id. */
    val images: Map<String, Binary>,
    /** Book language (`<lang>`, e.g. "ru"), used for hyphenation; null if unknown. */
    val language: String? = null,
    /** First block of the notes bodies (end of the main text); `blocks.size` without notes. */
    val notesStart: Int = blocks.size,
)

data class TocEntry(val title: String, val depth: Int, val blockIndex: Int)

/** What a block is, independent of how it looks. Used by tests, the paginator and the reader UI. */
enum class Role {
    Cover, BookTitle, SectionTitle, Subtitle, Paragraph, EpigraphText, TextAuthor,
    PoemTitle, StanzaTitle, Verse, PoemDate, CiteText, Image, TableCell, EmptyLine,
}

enum class Align { Start, Center, End, Justify }

data class BlockStyle(
    val fontScale: Float = 1f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val align: Align = Align.Justify,
    val firstLineIndentEm: Float = 0f,
    /** Indent of every line after the first (verse continuations), relative to the block. */
    val hangingIndentEm: Float = 0f,
    /** Line spacing inside the block; null = the page's (1.35). */
    val lineSpacing: Float? = null,
    val marginStartEm: Float = 0f,
    val marginEndEm: Float = 0f,
    val spaceBeforeEm: Float = 0f,
    val spaceAfterEm: Float = 0f,
    /** Start a new page before this block (unless the page is empty). */
    val pageBreakBefore: Boolean = false,
    /** Do not leave this block as the last thing on a page (titles, subtitles). */
    val keepWithNext: Boolean = false,
)

sealed interface LayoutBlock {
    val role: Role
    val style: BlockStyle
    fun withStyle(style: BlockStyle): LayoutBlock
}

data class TextBlock(
    val text: String,
    val spans: List<Span>,
    override val role: Role,
    override val style: BlockStyle,
) : LayoutBlock {
    override fun withStyle(style: BlockStyle) = copy(style = style)
}

data class ImageBlock(
    val binaryId: String,
    val alt: String?,
    override val role: Role,
    override val style: BlockStyle,
) : LayoutBlock {
    override fun withStyle(style: BlockStyle) = copy(style = style)
}

/** Vertical gap (`<empty-line/>`); dropped by the paginator at the top of a page. */
data class SpacerBlock(
    val heightEm: Float,
    override val style: BlockStyle = BlockStyle(),
) : LayoutBlock {
    override val role: Role get() = Role.EmptyLine
    override fun withStyle(style: BlockStyle) = copy(style = style)
}

/** Inline style applied to `text[start, end)` of a [TextBlock]. */
data class Span(val start: Int, val end: Int, val style: SpanStyle)

sealed interface SpanStyle {
    data object Bold : SpanStyle
    data object Italic : SpanStyle
    data object Strikethrough : SpanStyle
    data object Subscript : SpanStyle
    data object Superscript : SpanStyle
    data object Monospace : SpanStyle
    /** Links render as plain text in M1; kept for footnotes later. */
    data class Link(val href: String, val isNote: Boolean) : SpanStyle
}

/** Title of the chapter containing [blockIndex]: the last TOC entry at or before it (null before the first). */
fun StyledBook.chapterAt(blockIndex: Int): String? {
    var lo = 0
    var hi = toc.lastIndex
    var found: TocEntry? = null
    while (lo <= hi) {
        val mid = (lo + hi) / 2
        if (toc[mid].blockIndex <= blockIndex) { found = toc[mid]; lo = mid + 1 } else hi = mid - 1
    }
    return found?.title
}
