package com.hintreader.dict

/**
 * What counts as one word in a text: letters, with apostrophes and hyphens inside it (*I'll*,
 * *well-made*), soft hyphens ignored, and a trailing apostrophe kept (*goin'*: the normaliser
 * decides whether it belongs to the word). Used to find the word under the finger and to
 * measure the dictionary on books.
 */
object Words {
    private const val SOFT_HYPHEN = '­'

    private fun isApostrophe(c: Char) = c == '\'' || c == '’' || c == 'ʼ'
    private fun isHyphen(c: Char) = c == '-' || c == '‐' // ASCII and U+2010
    private fun isLetterLike(c: Char) = c.isLetter() || c == SOFT_HYPHEN

    /** The range of the word containing [index], or null if there is no word there. */
    fun at(text: CharSequence, index: Int): IntRange? {
        if (index !in text.indices) return null
        var i = index
        // On an inner apostrophe or hyphen, or just after a word: step onto a letter.
        if (!isLetterLike(text[i])) {
            if (i > 0 && isLetterLike(text[i - 1]) && (isApostrophe(text[i]) || isHyphen(text[i]))) i--
            else return null
        }
        var start = i
        while (start > 0) {
            val c = text[start - 1]
            if (isLetterLike(c)) start--
            else if ((isApostrophe(c) || isHyphen(c)) && start >= 2 && isLetterLike(text[start - 2])) start--
            else break
        }
        return extend(text, start)
    }

    /** All words of [text], in order. */
    fun all(text: CharSequence): Sequence<IntRange> = sequence {
        var i = 0
        while (i < text.length) {
            if (isLetterLike(text[i]) && text[i] != SOFT_HYPHEN) {
                val range = extend(text, i)
                yield(range)
                i = range.last + 1
            } else {
                i++
            }
        }
    }

    /** The word text without soft hyphens. */
    fun text(text: CharSequence, range: IntRange): String =
        text.subSequence(range.first, range.last + 1).filter { it != SOFT_HYPHEN }.toString()

    /** From [start] (a letter) to the end of its word. */
    private fun extend(text: CharSequence, start: Int): IntRange {
        var end = start
        while (end + 1 < text.length) {
            val c = text[end + 1]
            when {
                isLetterLike(c) -> end++
                (isApostrophe(c) || isHyphen(c)) && end + 2 < text.length && isLetterLike(text[end + 2]) -> end++
                isApostrophe(c) -> { end++; break } // trailing apostrophe: goin'
                else -> break
            }
        }
        return start..end
    }
}
