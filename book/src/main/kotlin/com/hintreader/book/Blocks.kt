package com.hintreader.book

/** Block-level elements. */
sealed interface Block

data class Section(
    val id: String?,
    val title: Title?,
    val epigraphs: List<Epigraph>,
    val image: Image?,
    val annotation: List<Block>,
    /** Content blocks and nested [Section]s, in reading order. */
    val content: List<Block>,
    /** Name in the table of contents; null = the title. A section may have a name and no title. */
    val contentsName: String? = null,
) : Block

/** Title lines; an empty line inside a title is a paragraph with no inlines. */
data class Title(val paragraphs: List<Paragraph>) : Block

data class Paragraph(val id: String?, val inlines: List<Inline>, val kind: Kind = Kind.Normal) : Block {
    enum class Kind { Normal, Subtitle, TextAuthor }
}

data object EmptyLine : Block

/** [imageId]: the key in [Book.images]; null = not in the book (an external address). */
data class Image(val imageId: String?, val alt: String?, val title: String?) : Block

data class Epigraph(val content: List<Block>, val textAuthors: List<Paragraph>) : Block

data class Cite(val id: String?, val content: List<Block>, val textAuthors: List<Paragraph>) : Block

data class Poem(
    val title: Title?,
    val epigraphs: List<Epigraph>,
    val stanzas: List<Stanza>,
    val textAuthors: List<Paragraph>,
    val date: String?,
) : Block

data class Stanza(val title: Title?, val subtitle: Paragraph?, val verses: List<Paragraph>)

/** Shown as plain paragraphs, cell by cell. */
data class Table(val rows: List<List<Paragraph>>) : Block
