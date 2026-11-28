package com.hintreader.dict

/**
 * Looks up a word as it appears in a book. The only dictionary type the app's UI depends on:
 * which dictionaries exist, how their articles are stored and how words are normalised stay
 * behind it.
 *
 * Blocking (reads storage): call off the main thread.
 */
fun interface WordLookup {
    fun lookup(word: String): LookupResult
}

/**
 * @property word the word as it was looked up.
 * @property entries articles found, best first; empty when nothing was found.
 * @property tried every dictionary form that was tried, in order (for debugging the
 *   normaliser; not meant for readers).
 */
data class LookupResult(
    val word: String,
    val entries: List<DictEntry>,
    val tried: List<TriedForm>,
) {
    val found: Boolean get() = entries.isNotEmpty()
}

/**
 * One dictionary article.
 *
 * @property headword the headword as the dictionary spells it.
 * @property via how the looked-up word led here when it is not the headword itself, e.g.
 *   "went → go"; null for a direct match.
 * @property article the article, independent of the source's own markup.
 * @property source the dictionary's display name.
 * @property focus the paragraph opening the block the looked-up word belongs to (the homonym
 *   or part of speech of its form: *minutest* → *minute*, III, adjective; see
 *   [ArticleText.blockEnd]); null when the article is shown from its top.
 */
data class DictEntry(
    val headword: String,
    val via: String?,
    val article: ArticleText,
    val source: String,
    val focus: Int? = null,
)

/** A form the normaliser proposed, the rule that produced it and whether it had an article. */
data class TriedForm(val form: String, val rule: String, val matched: Boolean)
