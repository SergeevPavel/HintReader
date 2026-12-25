package com.hintreader.ai

/**
 * The request behind "Translate" (B-61): translate one word of an English book and the sentence
 * it is in, and explain it, for a Russian-speaking reader. [ExplainAnswer] reads the answer.
 */
object ExplainPrompt {
    val SYSTEM = """
        You help a Russian-speaking reader understand an English book. One word of a sentence is marked with **.
        Answer in Russian, without any preamble, labels or quotation marks added around the lines, in this form:
        First line: the Russian translation of the marked word as it is used in this sentence (one to four words).
        Second line: a natural literary Russian translation of the whole sentence, all on one line. In it, put ** before and after the Russian word or words that render the marked word; if the marked word is part of a phrasal verb or idiom, mark what renders the whole expression. Mark nothing else.
        Then, on a new line, one or two short sentences on what the word means here: a phrasal verb or idiom it is part of, a figurative, ironic, archaic or dialect use, a name or an invented word — whatever helps to understand the sentence.
        Use no Markdown other than the ** in the second line.
    """.trimIndent()

    /**
     * @param sentence the sentence the word was read in.
     * @param wordStart start of the word in [sentence]; [wordEnd] its end, exclusive. The word
     *   is marked with `**` so a word that occurs twice is not ambiguous.
     */
    fun messages(sentence: String, wordStart: Int, wordEnd: Int, title: String, authors: String): List<ChatMessage> {
        val word = sentence.substring(wordStart, wordEnd)
        val marked = sentence.substring(0, wordStart) + "**" + word + "**" + sentence.substring(wordEnd)
        val book = listOf(title, authors).filter { it.isNotBlank() }.joinToString(", ")
        val user = buildString {
            if (book.isNotEmpty()) append("Book: ").append(book).append('\n')
            append("Sentence: ").append(marked).append('\n')
            append("Word: ").append(word)
        }
        return listOf(ChatMessage(ChatMessage.Role.System, SYSTEM), ChatMessage(ChatMessage.Role.User, user))
    }

    /**
     * The answer without the Markdown models add anyway (`**bold**`, `# headings`, list bullets),
     * except the `**` around the word's counterpart in the second line, the translated sentence.
     * When the model forgot those, they are added if the first line occurs in the sentence as is.
     */
    fun clean(answer: String): String {
        val lines = answer.lines()
            .map { it.replace(Regex("^\\s*#+\\s*"), "").replace(Regex("^\\s*[-•]\\s+|^\\s*\\*\\s+"), "").trim() }
            .filter { it.replace("**", "").isNotBlank() }
        val translation = lines.firstOrNull()?.let(::plain) ?: return ""
        return lines.mapIndexed { i, line ->
            when (i) {
                0 -> translation
                1 -> markedSentence(line, translation)
                else -> plain(line)
            }
        }.joinToString("\n")
    }

    private fun markedSentence(line: String, translation: String): String {
        val parts = line.split("**")
        // Marks come in pairs (an odd number of parts); a line that is bold as a whole marks nothing.
        val unmarked = parts.filterIndexed { i, _ -> i % 2 == 0 }.joinToString("")
        val marked = parts.filterIndexed { i, _ -> i % 2 == 1 }
        if (parts.size >= 3 && parts.size % 2 == 1 && unmarked.any { it.isLetter() } && marked.all { it.isNotBlank() }) {
            return parts.joinToString("**") { withoutItalics(it) }
        }
        val text = plain(line)
        val word = translation.trimEnd('.', ',', ';', '!', '?')
        if (word.isEmpty()) return text
        val at = Regex("(?<!\\p{L})" + Regex.escape(word) + "(?!\\p{L})", RegexOption.IGNORE_CASE).find(text)?.range
        if (at == null || at.count() == text.length) return text
        return text.replaceRange(at, "**" + text.substring(at) + "**")
    }

    private fun plain(line: String): String = withoutItalics(line.replace("**", "")).trim()

    private fun withoutItalics(text: String): String =
        text.replace(Regex("(?<![\\w*])[*_](\\S(?:.*?\\S)?)[*_](?![\\w*])"), "$1") // *italics*, _italics_
}

/**
 * A cleaned answer ([ExplainPrompt.clean]) in parts.
 *
 * @property translation the word's translation in this sentence.
 * @property sentence the translated sentence; null when the answer has none with the word marked
 *   (the model did not follow the form, or the answer was saved without a sentence).
 * @property marks the ranges of [sentence] that correspond to the word.
 * @property notes the rest; may be empty.
 */
data class ExplainAnswer(val translation: String, val sentence: String?, val marks: List<IntRange>, val notes: String) {
    companion object {
        fun parse(text: String): ExplainAnswer {
            val lines = text.lines()
            val parts = lines.getOrNull(1)?.split("**").orEmpty()
            if (parts.size < 3 || parts.size % 2 == 0) {
                return ExplainAnswer(lines.first(), null, emptyList(), lines.drop(1).joinToString("\n"))
            }
            val marks = mutableListOf<IntRange>()
            val sentence = StringBuilder()
            for ((i, part) in parts.withIndex()) {
                if (i % 2 == 1) marks += sentence.length until sentence.length + part.length
                sentence.append(part)
            }
            return ExplainAnswer(lines.first(), sentence.toString(), marks, lines.drop(2).joinToString("\n"))
        }
    }
}
