package com.hintreader.dict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WordsTest {

    private fun wordAt(text: String, index: Int) = Words.at(text, index)?.let { Words.text(text, it) }

    @Test
    fun wordUnderAnyOfItsLetters() {
        val text = "Mr. Holmes smiled."
        assertEquals("Holmes", wordAt(text, 4))
        assertEquals("Holmes", wordAt(text, 9))
        assertEquals("smiled", wordAt(text, 13))
    }

    @Test
    fun spacesAndPunctuationAreNoWord() {
        assertNull(wordAt("one, two", 3))
        assertNull(wordAt("one, two", 4))
        assertNull(wordAt("", 0))
        assertNull(wordAt("abc", 5))
    }

    @Test
    fun innerApostrophesAndHyphensBelongToTheWord() {
        val text = "“I’ll go,” said the well-made man."
        assertEquals("I’ll", wordAt(text, 1))
        assertEquals("I’ll", wordAt(text, 2)) // on the apostrophe
        assertEquals("well-made", wordAt(text, 20))
        assertEquals("well-made", wordAt(text, 24)) // on the hyphen
    }

    @Test
    fun trailingApostropheIsKept() {
        assertEquals("goin'", wordAt("I'm goin' home", 6))
        assertEquals("dogs’", wordAt("the dogs’ bones", 5))
    }

    @Test
    fun softHyphensAreIgnored() {
        val text = "con­temp­tu­ous­ly smiled"
        assertEquals("contemptuously", wordAt(text, 0))
        assertEquals("contemptuously", wordAt(text, 6))
    }

    @Test
    fun dashesAndQuotesSplitWords() {
        assertEquals(listOf("one", "two", "three"), Words.all("one—two -three").map { Words.text("one—two -three", it) }.toList())
    }

    @Test
    fun allWordsOfAText() {
        val text = "“Don’t,” she said—‘it’s well-known.’"
        assertEquals(listOf("Don’t", "she", "said", "it’s", "well-known"),
            Words.all(text).map { Words.text(text, it) }.toList())
    }
}
