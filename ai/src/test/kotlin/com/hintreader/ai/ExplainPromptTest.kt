package com.hintreader.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExplainPromptTest {

    @Test
    fun wordIsMarkedInItsSentenceWithTheBook() {
        val sentence = "She gave up smoking, and then she gave up hope."
        val start = sentence.lastIndexOf("gave")
        val messages = ExplainPrompt.messages(sentence, start, start + 4, "Middlemarch", "George Eliot")
        assertEquals(ChatMessage.Role.System, messages[0].role)
        assertTrue(messages[0].content.contains("Russian"))
        assertEquals(
            "Book: Middlemarch, George Eliot\nSentence: She gave up smoking, and then she **gave** up hope.\nWord: gave",
            messages[1].content,
        )
    }

    @Test
    fun noBookLineWithoutTitleAndAuthor() {
        val messages = ExplainPrompt.messages("Hello there.", 0, 5, "", " ")
        assertEquals("Sentence: **Hello** there.\nWord: Hello", messages[1].content)
    }

    @Test
    fun markdownIsRemoved() {
        assertEquals(
            "бросить\nЗдесь «gave up» — фразовый глагол.",
            ExplainPrompt.clean("## **бросить**\n\n- Здесь «gave up» — фразовый глагол.\n"),
        )
        assertEquals("Глагол dwindle значит give_up и 2*3", ExplainPrompt.clean("Глагол *dwindle* значит give_up и 2*3"))
    }
}
