package com.hintreader.dict

/**
 * A dictionary article in a source-neutral form: what the UI renders. Each source converts its
 * own markup into this (for Mueller: [MuellerFormatter]), so a new source or a better-looking
 * article never touches the UI.
 */
data class ArticleText(val paragraphs: List<ArticleParagraph>) {
    /** The text without styles, paragraphs on separate lines (tests, debugging). */
    val plainText: String get() = paragraphs.joinToString("\n") { p -> p.runs.joinToString("") { it.text } }
}

/** @property indent nesting level, 0 = top (homonyms, then parts of speech, then senses). */
data class ArticleParagraph(val indent: Int, val runs: List<ArticleRun>)

data class ArticleRun(val text: String, val style: RunStyle)

enum class RunStyle {
    /** Ordinary text: translations, examples. */
    Plain,

    /** Numbering of homonyms, parts of speech and senses: "I", "1.", "1)", "а)". */
    Marker,

    /** Phonetic transcription, e.g. "[bæŋk]". */
    Transcription,

    /** Grammatical and usage labels: "n.", "разг.", "амер.". */
    Label,
}
