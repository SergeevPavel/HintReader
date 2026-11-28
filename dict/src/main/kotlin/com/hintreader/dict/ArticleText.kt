package com.hintreader.dict

/**
 * A dictionary article in a source-neutral form: what the UI renders. Each source converts its
 * own markup into this (for Mueller: [MuellerFormatter]), so a new source or a better-looking
 * article never touches the UI.
 */
data class ArticleText(val paragraphs: List<ArticleParagraph>) {
    /** The text without styles, paragraphs on separate lines (tests, debugging). */
    val plainText: String get() = paragraphs.joinToString("\n") { p -> p.runs.joinToString("") { it.text } }

    /**
     * The paragraph opening the block of [part] that the word [form] (lowercase) belongs to:
     * the one listing [form] among its forms (*led*: lead II, "2. v. (led)"), else the only one
     * outside uncommon homonyms (*tired*: tire III, not the obsolete II). Null when several
     * remain (*peering*: peer I "make a peer" or II "peer at" — a wrong mark is worse than
     * none), or when it is the article's first tagged block: the article already starts there.
     */
    fun blockOf(part: PartOfSpeech, form: String? = null): Int? {
        val blocks = paragraphs.indices.filter { paragraphs[it].partOfSpeech == part }
        val index = blocks.firstOrNull { form != null && form in paragraphs[it].forms }
            ?: blocks.filter { !paragraphs[it].uncommon }.ifEmpty { blocks }.singleOrNull()
            ?: return null
        return index.takeIf { paragraphs.subList(0, index).any { it.partOfSpeech != null } }
    }

    /** End (exclusive) of the block opened by paragraph [start]: the next one not nested in it. */
    fun blockEnd(start: Int): Int {
        val indent = paragraphs[start].indent
        return (start + 1 until paragraphs.size).firstOrNull { paragraphs[it].indent <= indent } ?: paragraphs.size
    }
}

/**
 * @property indent nesting level, 0 = top (homonyms, then parts of speech, then senses).
 * @property partOfSpeech set on a paragraph that opens a block of one part of speech (a
 *   homonym or a numbered part of speech).
 * @property forms word forms the block lists for itself, lowercase (*go*, verb: went, gone).
 * @property uncommon the block belongs to an obsolete, archaic, poetic or dialect homonym.
 */
data class ArticleParagraph(
    val indent: Int,
    val runs: List<ArticleRun>,
    val partOfSpeech: PartOfSpeech? = null,
    val forms: Set<String> = emptySet(),
    val uncommon: Boolean = false,
)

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
