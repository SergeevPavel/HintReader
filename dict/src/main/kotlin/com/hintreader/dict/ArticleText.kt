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

    /**
     * A short translation for lists (the lookup history): the first translation in the article,
     * up to the first `;` (*dwindle*: "уменьшаться, сокращаться"), parentheses and sense markers
     * left out, at most [maxLength]
     * characters, cut after a comma; null when the article has no Cyrillic text. Starts at
     * paragraph [from]: the block the looked-up form belongs to (`DictEntry.focus`).
     */
    fun shortTranslation(from: Int = 0, maxLength: Int = 60): String? {
        for (paragraph in paragraphs.drop(from)) {
            // Without parentheses (notes such as "(полная форма)") and sense markers ("а) "),
            // which phrase entries carry inside their text.
            val plain = paragraph.runs.filter { it.style == RunStyle.Plain }.joinToString("") { it.text }
                .replace(Regex("""\([^)]*\)"""), "")
                .replace(Regex("""(?<![\p{L}])[а-я]\)\s*"""), "")
            val start = plain.indexOfFirst { it in 'а'..'я' || it in 'А'..'Я' || it == 'ё' || it == 'Ё' }
            if (start < 0) continue
            var text = plain.substring(start).substringBefore(';').substringBefore('(').trim().trimEnd(',', ':', '.', ' ')
            if (text.length > maxLength) {
                val comma = text.lastIndexOf(',', maxLength)
                text = if (comma > 0) text.substring(0, comma) else text.substring(0, maxLength).trimEnd() + "…"
            }
            if (text.isNotEmpty()) return text
        }
        return null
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
    /** Set on an entry of the phrasal-verb or idiom section: the English phrase it explains. */
    val phrase: Phrase? = null,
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

/**
 * A multi-word expression an article explains in an entry of its own: *give up* (a phrasal
 * verb), *to give smb. the slip* (an idiom), as the dictionary writes it.
 */
data class Phrase(val text: String, val kind: PhraseKind)

enum class PhraseKind {
    /** Verb + particle(s): the words may be separated by an object (*gave it up*). */
    PhrasalVerb,

    /** A fixed expression: its words come together (*far and away*). */
    Idiom,
}
