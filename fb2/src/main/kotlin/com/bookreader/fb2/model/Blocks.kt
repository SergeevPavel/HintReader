package com.bookreader.fb2.model

/** Block-level FB2 elements. */
sealed interface Block

data class Section(
    val id: String?,
    val title: Title?,
    val epigraphs: List<Epigraph>,
    val image: Image?,
    val annotation: List<Block>,
    /** Either nested [Section]s or content blocks — FB2 allows one or the other. */
    val content: List<Block>,
) : Block

/** Title lines; an `<empty-line/>` inside a title is represented by a paragraph with no inlines. */
data class Title(val paragraphs: List<Paragraph>) : Block

data class Paragraph(val id: String?, val inlines: List<Inline>, val kind: Kind = Kind.Normal) : Block {
    enum class Kind { Normal, Subtitle, TextAuthor }
}

data object EmptyLine : Block

data class Image(val href: String, val alt: String?, val title: String?) : Block {
    /** Binary id with the leading '#' stripped (local references only). */
    val binaryId: String? get() = href.takeIf { it.startsWith("#") }?.substring(1)
}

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

/** Parsed but not laid out in M1 (out of scope); cells are paragraphs. */
data class Table(val rows: List<List<Paragraph>>) : Block
