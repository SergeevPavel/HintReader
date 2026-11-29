package com.hintreader.dict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SentencesTest {

    /** The context of the first occurrence of [word] in [text], with the word marked [like this]. */
    private fun context(text: String, word: String, occurrence: Int = 1): String {
        var start = -1
        repeat(occurrence) { start = text.indexOf(word, start + 1) }
        require(start >= 0) { "$word not in text" }
        val c = Sentences.around(text, start, start + word.length)
        assertEquals(word, c.word)
        return c.text.substring(0, c.wordStart) + "[" + c.word + "]" + c.text.substring(c.wordEnd)
    }

    @Test
    fun sentenceOfTheWordOnly() {
        val text = "It was a bright cold day in April. The clocks in the tower were striking thirteen. Winston hurried home."
        assertEquals("The [clocks] in the tower were striking thirteen.", context(text, "clocks"))
        assertEquals("It was a bright cold day in [April].", context(text, "April"))
    }

    @Test
    fun lastSentenceWithoutFullStop() {
        val text = "She went out of the room. And then nobody came back for a long time"
        assertEquals("And then nobody came back for a long [time]", context(text, "time"))
    }

    @Test
    fun questionExclamationEllipsisAndClosingQuotes() {
        val text = "“Who is there?” The door opened slowly on its hinges… Somebody coughed in the dark hall!"
        assertEquals("The [door] opened slowly on its hinges…", context(text, "door"))
        assertEquals("Somebody [coughed] in the dark hall!", context(text, "coughed"))
    }

    @Test
    fun speechAttributionStaysWithTheSpeech() {
        val text = "“You are quite wrong about that, my dear fellow!” he said with a laugh. Then he left."
        assertEquals("“You are quite wrong about that, my dear fellow!” he [said] with a laugh.", context(text, "said"))
    }

    @Test
    fun abbreviationsAndInitialsDoNotEndASentence() {
        val text = "Mr. Holmes and Dr. Watson met J. R. R. Tolkien at St. Paul's, e.g. on Sunday morning. It rained."
        assertEquals("[Mr]. Holmes and Dr. Watson met J. R. R. Tolkien at St. Paul's, e.g. on Sunday morning.", context(text, "Mr"))
        assertEquals("Mr. Holmes and Dr. Watson met J. R. R. [Tolkien] at St. Paul's, e.g. on Sunday morning.", context(text, "Tolkien"))
    }

    @Test
    fun numbersAndDotsInsideWordsDoNotEndASentence() {
        val text = "The price rose by 3.5 percent in a single week of trading. Nobody expected it."
        assertEquals("The price rose by 3.5 [percent] in a single week of trading.", context(text, "percent"))
    }

    @Test
    fun shortSentenceTakesThePreviousOne() {
        val text = "He looked at the letter for a long while without moving. “No,” he said. Then he burned it."
        assertEquals("He looked at the letter for a long while without moving. “[No],” he said.", context(text, "No"))
    }

    @Test
    fun shortFirstSentenceTakesTheNextOne() {
        val text = "“Yes.” She smiled at him across the crowded table and nodded."
        assertEquals("“[Yes].” She smiled at him across the crowded table and nodded.", context(text, "Yes"))
    }

    @Test
    fun aParagraphThatIsOneShortSentence() {
        assertEquals("[Stop]!", context("Stop!", "Stop"))
    }

    @Test
    fun longSentenceIsCutAroundTheWordAtSpaces() {
        val before = (1..60).joinToString(" ") { "alpha$it" }
        val after = (1..60).joinToString(" ") { "omega$it" }
        val text = "$before needle $after."
        val c = Sentences.around(text, before.length + 1, before.length + 7)
        assertEquals("needle", c.word)
        assertTrue(c.text.length <= Sentences.MAX_LENGTH + 2)
        assertTrue(c.text.startsWith("…alpha"))
        assertTrue(c.text.endsWith("…"))
        assertTrue("cut inside a word: ${c.text}", c.text.removePrefix("…").removeSuffix("…").split(' ').all { it.startsWith("alpha") || it.startsWith("omega") || it == "needle" })
    }

    @Test
    fun wordAtTheStartOfALongSentence() {
        val text = "Needle " + (1..100).joinToString(" ") { "word$it" } + "."
        val c = Sentences.around(text, 0, 6)
        assertEquals("Needle", c.word)
        assertEquals(0, c.wordStart)
        assertTrue(c.text.endsWith("…"))
    }

    @Test
    fun softHyphensAreRemoved() {
        val text = "The ex\u00ADtra\u00ADor\u00ADdi\u00ADna\u00ADry ma\u00ADchine was built of nickel and ivory."
        val start = text.indexOf("ma\u00ADchine")
        val c = Sentences.around(text, start, start + "ma\u00ADchine".length)
        assertEquals("The extraordinary machine was built of nickel and ivory.", c.text)
        assertEquals("machine", c.word)
    }
}
