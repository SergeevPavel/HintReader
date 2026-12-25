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

    @Test
    fun wordIsMarkedInTheTranslatedSentence() {
        val answer = ExplainAnswer.parse(ExplainPrompt.clean("**бросила**\n\nОна **бросила** курить.\n\n**Gave up** — фразовый глагол."))
        assertEquals("бросила", answer.translation)
        assertEquals("Она бросила курить.", answer.sentence)
        assertEquals(listOf("бросила"), answer.marks.map { answer.sentence!!.substring(it) })
        assertEquals("Gave up — фразовый глагол.", answer.notes)
    }

    @Test
    fun severalPartsOfTheTranslationCanBeMarked() {
        val answer = ExplainAnswer.parse(ExplainPrompt.clean("ни … ни\n**Ни** он, **ни** она не знали."))
        assertEquals(listOf(0..1, 7..8), answer.marks)
        assertEquals("Ни он, ни она не знали.", answer.sentence)
        assertEquals("", answer.notes)
    }

    @Test
    fun forgottenMarkIsAddedWhenTheTranslationIsInTheSentence() {
        val answer = ExplainAnswer.parse(ExplainPrompt.clean("Кот.\nКоторый кот спал?"))
        assertEquals("Который кот спал?", answer.sentence)
        assertEquals(listOf(8..10), answer.marks)
    }

    @Test
    fun sentenceWithoutUsableMarksIsKeptAsText() {
        for (line in listOf("Она бросила курить.", "**Она бросила курить.**", "Она **бросила курить.")) {
            val answer = ExplainAnswer.parse(ExplainPrompt.clean("отказаться\n$line"))
            assertEquals(null, answer.sentence)
            assertEquals("Она бросила курить.", answer.notes)
        }
    }

    @Test
    fun answersWithoutASentenceStillRead() {
        assertEquals(ExplainAnswer("пошёл", null, emptyList(), "Прошедшее время от go."), ExplainAnswer.parse("пошёл\nПрошедшее время от go."))
        assertEquals(ExplainAnswer("пошёл", null, emptyList(), ""), ExplainAnswer.parse("пошёл"))
    }
}
