package com.hintreader.app.library

import com.hintreader.fb2.model.Block
import com.hintreader.fb2.model.Cite
import com.hintreader.fb2.model.Description
import com.hintreader.fb2.model.Epigraph
import com.hintreader.fb2.model.Inline
import com.hintreader.fb2.model.InlineImage
import com.hintreader.fb2.model.Link
import com.hintreader.fb2.model.Paragraph
import com.hintreader.fb2.model.Poem
import com.hintreader.fb2.model.Styled
import com.hintreader.fb2.model.Text
import com.hintreader.fb2.model.Title
import java.util.Locale

/**
 * What the book details screen shows beyond the library row (M2 T13), read from the stored
 * file's `<description>` when the screen opens (not kept in the database).
 */
data class BookDetails(
    /** Plain-text paragraphs of the annotation. */
    val annotation: List<String>,
    /** Genre names in English (FB2 codes translated, unknown ones made readable). */
    val genres: List<String>,
    /** Language name in English, e.g. "Russian". */
    val language: String?,
    val translators: List<String>,
    val publisher: String?,
    val year: String?,
) {
    companion object {
        fun of(d: Description) = BookDetails(
            annotation = d.annotation.paragraphs(),
            genres = d.genres.map(::genreName).distinct(),
            language = d.language?.trim()?.takeIf { it.isNotEmpty() }?.let(::languageName),
            translators = d.translators.map { it.displayName },
            publisher = d.publisher,
            year = d.publishYear,
        )
    }
}

/** File size for people, in English: "850 KB", "2.9 MB". */
fun fileSizeText(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.ENGLISH, "%d KB", (bytes + 512) / 1024)
    else -> String.format(Locale.ENGLISH, "%.1f MB", bytes / (1024.0 * 1024.0))
}

/** English name of a language code ("ru" → "Russian"); the code itself if unknown. */
fun languageName(code: String): String {
    val name = Locale.forLanguageTag(code.replace('_', '-')).getDisplayLanguage(Locale.ENGLISH)
    return name.ifBlank { code }
}

private fun List<Block>.paragraphs(): List<String> = flatMap { block ->
    when (block) {
        is Paragraph -> listOf(block.inlines.plain())
        is Poem -> listOfNotNull(block.title?.plain()) + block.stanzas.flatMap { s -> s.verses.map { it.inlines.plain() } }
        is Cite -> block.content.paragraphs() + block.textAuthors.map { it.inlines.plain() }
        is Epigraph -> block.content.paragraphs() + block.textAuthors.map { it.inlines.plain() }
        is Title -> listOf(block.plain())
        else -> emptyList()
    }
}.map { it.replace(WHITESPACE, " ").trim() }.filter { it.isNotEmpty() }

private fun Title.plain() = paragraphs.joinToString(" ") { it.inlines.plain() }

private fun List<Inline>.plain(): String = joinToString("") {
    when (it) {
        is Text -> it.text
        is Styled -> it.children.plain()
        is Link -> it.children.plain()
        is InlineImage -> ""
    }
}

private val WHITESPACE = Regex("\\s+")
