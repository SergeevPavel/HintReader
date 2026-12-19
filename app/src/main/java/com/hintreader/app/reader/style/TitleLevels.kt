package com.hintreader.app.reader.style

/**
 * Levels for books whose file lists volumes, parts and chapters side by side (B-29): they are
 * inferred from the titles ("ТОМ ПЕРВЫЙ", "ЧАСТЬ ПЕРВАЯ.", "I.").
 *
 * [toc]: the entries of the main text. Returned unchanged unless the pattern is clear:
 * - the file itself gives no levels;
 * - at least two kinds of numbered titles are present, and the first one is of the highest kind.
 *
 * A title of no kind (foreword, index) stays at the top level, except between a part and one of
 * its chapters, where it is a chapter too. Only depths change, never titles or their order.
 */
internal fun inferLevels(toc: List<TocEntry>): List<TocEntry> {
    val depth = toc.firstOrNull()?.depth ?: return toc
    if (toc.any { it.depth != depth }) return toc
    val titles = toc.map { normalizeTitle(it.title) }
    val kinds = titles.map(::titleKind).toMutableList()
    val found = kinds.filterNotNull()
    if (found.distinct().size < 2 || found.first() != found.min()) return toc

    // "Эпилог" holds parts or its own chapters I, II when they follow it.
    for (i in 0 until titles.lastIndex) {
        if (!EPILOGUE.matches(titles[i])) continue
        when {
            kinds[i + 1] == TitleKind.Part -> kinds[i] = TitleKind.Volume
            kinds[i + 1] == TitleKind.Chapter && FIRST_CHAPTER.containsMatchIn(titles[i + 1]) && TitleKind.Part in found ->
                kinds[i] = TitleKind.Part
        }
    }

    // The kind of the next numbered title after each entry.
    val next = arrayOfNulls<TitleKind>(kinds.size)
    for (i in kinds.lastIndex - 1 downTo 0) next[i] = kinds[i + 1] ?: next[i + 1]

    val open = mutableListOf<TitleKind>() // the volume and part we are in
    return toc.mapIndexed { i, entry ->
        val kind = kinds[i] ?: TitleKind.Chapter.takeIf { open.isNotEmpty() && next[i] == TitleKind.Chapter }
        if (kind == null) {
            open.clear()
            entry
        } else {
            open.removeAll { it >= kind }
            entry.copy(depth = depth + open.size).also { if (kind != TitleKind.Chapter) open += kind }
        }
    }
}

/** Highest first. */
private enum class TitleKind { Volume, Part, Chapter }

private fun titleKind(title: String): TitleKind? = when {
    VOLUME.containsMatchIn(title) -> TitleKind.Volume
    PART.containsMatchIn(title) -> TitleKind.Part
    CHAPTER.containsMatchIn(title) || BARE_NUMBER.containsMatchIn(title) -> TitleKind.Chapter
    else -> null
}

/**
 * Lower case, single plain spaces, and Roman numerals typed with Cyrillic letters ("Х.", "ХVІІІ")
 * as Latin ones. Spelled out rather than `\s`, which differs between Android and the JVM.
 */
private fun normalizeTitle(title: String): String {
    val text = title.lowercase().map { if (it.isWhitespace() || it == '\u00A0') ' ' else it }.joinToString("")
        .replace(Regex(" +"), " ").trim()
    val first = text.takeWhile { it.isLetter() }
    val latin = first.map { CYRILLIC_NUMERALS[it] ?: it }.joinToString("")
    return if (latin != first && latin.all { it in "ivxlc" }) latin + text.drop(first.length) else text
}

private val CYRILLIC_NUMERALS = mapOf('х' to 'x', 'і' to 'i', 'с' to 'c')

private const val END = "(?![\\p{L}\\p{N}])"
private const val ROMAN = "(?=[ivxlc])(?:xc|xl|l?x{0,3})(?:ix|iv|v?i{0,3})"
private const val NUMBER = "(?:\\d{1,3}(?:-?(?:я|й|ая|ый|st|nd|rd|th))?|$ROMAN)$END"
private const val ORDINAL_RU =
    "(?:перв|втор|трет|четв[её]рт|пят|шест|седьм|восьм|девят|десят|(?:один|две|три|четыр|пят|шест|сем|восем|девят)надцат|двадцат)(?:ый|ой|ий|ая|ья)$END"
private const val ORDINAL_EN =
    "(?:the )?(?:one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen|sixteen|seventeen|eighteen|nineteen|twenty|" +
        "first|second|third|fourth|fifth|sixth|seventh|eighth|ninth|tenth|eleventh|twelfth|last)$END"
private const val ANY_NUMBER = "(?:$NUMBER|$ORDINAL_RU|$ORDINAL_EN)"

/** "Part one", "Часть 1-я", "Первая часть": the word alone ("Part of the plan") is not enough. */
private fun numbered(words: String) = Regex("^(?:(?:$words) ?$ANY_NUMBER|(?:$ORDINAL_RU|$ORDINAL_EN) (?:$words)$END)")

private val VOLUME = numbered("том|книга|volume|vol\\.|book")
private val PART = numbered("часть|part")
private val CHAPTER = numbered("глава|chapter")
private val BARE_NUMBER = Regex("^$NUMBER")
private val FIRST_CHAPTER = Regex("^(?:(?:глава|chapter) )?(?:1|i|первая|one|the first)$END")
private val EPILOGUE = Regex("^(?:эпилог|epilogue)[. ]*$")
