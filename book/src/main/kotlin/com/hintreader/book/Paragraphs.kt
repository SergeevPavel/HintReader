package com.hintreader.book

/** Applies [f] to every paragraph in reading order. */
fun Block.mapParagraphs(f: (Paragraph) -> Paragraph): Block = when (this) {
    is Paragraph -> f(this)
    is Section -> copy(
        title = title?.let { mapTitle(it, f) },
        epigraphs = epigraphs.map { it.mapParagraphs(f) as Epigraph },
        annotation = annotation.map { it.mapParagraphs(f) },
        content = content.map { it.mapParagraphs(f) },
    )
    is Title -> mapTitle(this, f)
    is Epigraph -> copy(content = content.map { it.mapParagraphs(f) }, textAuthors = textAuthors.map(f))
    is Cite -> copy(content = content.map { it.mapParagraphs(f) }, textAuthors = textAuthors.map(f))
    is Poem -> copy(
        title = title?.let { mapTitle(it, f) },
        epigraphs = epigraphs.map { it.mapParagraphs(f) as Epigraph },
        stanzas = stanzas.map { s -> Stanza(s.title?.let { mapTitle(it, f) }, s.subtitle?.let(f), s.verses.map(f)) },
        textAuthors = textAuthors.map(f),
    )
    is Table -> copy(rows = rows.map { row -> row.map(f) })
    is EmptyLine, is Image -> this
}

private fun mapTitle(title: Title, f: (Paragraph) -> Paragraph) = Title(title.paragraphs.map(f))
