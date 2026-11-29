package com.hintreader.ai

/**
 * The request behind "Explain" (B-61): translate and explain one word of an English book in
 * its sentence, for a Russian-speaking reader.
 */
object ExplainPrompt {
    val SYSTEM = """
        You help a Russian-speaking reader understand an English book.
        Answer in Russian, without any preamble and without Markdown.
        First line: the Russian translation of the marked word as it is used in this sentence (one to four words).
        Then one to three short sentences on what it means here: a phrasal verb or idiom it is part of, a figurative, ironic, archaic or dialect use, a name or an invented word — whatever helps to understand the sentence.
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

    /** The answer without the Markdown models add anyway (`**bold**`, `# headings`, list bullets). */
    fun clean(answer: String): String =
        answer.lines()
            .map {
                it.replace("**", "")
                    .replace(Regex("^\\s*#+\\s*"), "")
                    .replace(Regex("^\\s*[-*•]\\s+"), "")
                    .replace(Regex("(?<![\\w*])[*_](\\S(?:.*?\\S)?)[*_](?![\\w*])"), "$1") // *italics*, _italics_
                    .trim()
            }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
}
