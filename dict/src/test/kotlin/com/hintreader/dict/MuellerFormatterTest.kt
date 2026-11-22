package com.hintreader.dict

import org.junit.Assert.assertEquals
import org.junit.Test

class MuellerFormatterTest {

    private val bank = """
        |bank
        |
        |  I [bæŋk]
        |
        |    1. _n.
        |
        |      1) вал, насыпь
        |
        |      4) нанос; занос; bank of snow снежный занос; сугроб; bank of clouds
        |      гряда облаков
        |
        |      5) _ав. крен
        |
        |  II [bæŋk] _n. _ист.
        |
        |    1) скамья (на галере)
        |""".trimMargin()

    @Test
    fun headwordLineIsDropped() {
        val text = MuellerFormatter.format(bank)
        assertEquals("I [bæŋk]", text.paragraphs.first().runs.joinToString("") { it.text })
    }

    @Test
    fun indentationGivesNesting() {
        val text = MuellerFormatter.format(bank)
        assertEquals(listOf(0, 1, 2, 2, 2, 0, 1), text.paragraphs.map { it.indent })
    }

    @Test
    fun wrappedLinesAreJoined() {
        val text = MuellerFormatter.format(bank)
        assertEquals(
            "4) нанос; занос; bank of snow снежный занос; сугроб; bank of clouds гряда облаков",
            text.paragraphs[3].runs.joinToString("") { it.text },
        )
    }

    @Test
    fun markersTranscriptionsAndLabelsAreStyled() {
        val text = MuellerFormatter.format(bank)
        assertEquals(
            listOf(ArticleRun("II", RunStyle.Marker), ArticleRun(" ", RunStyle.Plain),
                ArticleRun("[bæŋk]", RunStyle.Transcription), ArticleRun(" ", RunStyle.Plain),
                ArticleRun("n.", RunStyle.Label), ArticleRun(" ", RunStyle.Plain),
                ArticleRun("ист.", RunStyle.Label)),
            text.paragraphs[5].runs,
        )
        assertEquals(ArticleRun("ав.", RunStyle.Label), text.paragraphs[4].runs[2])
    }

    @Test
    fun underscoreInsideWordIsNotLabel() {
        val text = MuellerFormatter.format("x\n\n  [x] snake_case _n. слово")
        assertEquals(
            listOf(RunStyle.Transcription, RunStyle.Plain, RunStyle.Label, RunStyle.Plain),
            text.paragraphs[0].runs.map { it.style },
        )
        assertEquals(" snake_case ", text.paragraphs[0].runs[1].text)
    }
}
