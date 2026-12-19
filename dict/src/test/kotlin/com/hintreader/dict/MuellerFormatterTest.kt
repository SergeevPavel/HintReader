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
    fun longVowelsGetTheLengthMarkInTranscriptionsOnly() {
        val text = MuellerFormatter.format("bird\n\n  [bə:d] _n. птица: a bird in the bush")
        assertEquals("[bəːd] n. птица: a bird in the bush", text.paragraphs[0].runs.joinToString("") { it.text })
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

    @Test
    fun shortTranslationIsTheFirstOneUpToASemicolon() {
        assertEquals("вал, насыпь", MuellerFormatter.format(bank).shortTranslation())
        assertEquals("скамья", MuellerFormatter.format(bank).shortTranslation(from = 5))
        val dwindle = MuellerFormatter.format("dwindle\n\n  [ˈdwɪndl] _v.\n\n    1) уменьшаться, сокращаться; истощаться\n")
        assertEquals("уменьшаться, сокращаться", dwindle.shortTranslation())
        val labelled = MuellerFormatter.format("chap\n\n  [tʃæp] _n. _разг. парень (тж. old chap); малый\n")
        assertEquals("парень", labelled.shortTranslation())
    }

    @Test
    fun shortTranslationIsCutAtACommaAndNullWithoutRussian() {
        val long = MuellerFormatter.format("x\n\n  1) один, два, три, четыре, пять, шесть, семь, восемь, девять, десять, одиннадцать\n")
        assertEquals("один, два, три, четыре, пять, шесть, семь, восемь", long.shortTranslation(maxLength = 50))
        assertEquals(null, MuellerFormatter.format("x\n\n  see y\n").shortTranslation())
    }

    private val give = """
        |give
        |
        |  [gɪv] _v. (gave; given)
        |
        |    1) давать
        |
        |    #) give away а) отдавать; дарить; to give away the bride быть
        |    посажёным отцом; б) выдавать; give back возвращать (за обиду; долг);
        |    give up а) оставить, отказаться (от работы и т.п.); б) бросить
        |    (привычку)
        |
        |    *) to give as good as one gets не остаться в долгу; to give smb. the
        |    creeps нагнать страху на кого-л.; бросить кого-л. в дрожь; give or
        |    take с поправкой
        |""".trimMargin()

    private fun texts(a: ArticleText) = a.paragraphs.map { p -> p.runs.joinToString("") { it.text } }

    @Test
    fun phrasalVerbSectionHasOneParagraphPerEntry() {
        val a = MuellerFormatter.format(give)
        val entries = a.paragraphs.filter { it.phrase?.kind == PhraseKind.PhrasalVerb }
        assertEquals(listOf("give away", "give back", "give up"), entries.map { it.phrase!!.text })
        assertEquals("#) give away а) отдавать; дарить; to give away the bride быть посажёным отцом; б) выдавать", texts(a)[2])
        assertEquals("give back возвращать (за обиду; долг)", texts(a)[3])
        assertEquals("give up а) оставить, отказаться (от работы и т.п.); б) бросить (привычку)", texts(a)[4])
        assertEquals(setOf(1), entries.map { it.indent }.toSet())
        // Each entry is a block of its own: the focus bar marks just that entry.
        assertEquals(5, a.blockEnd(4))
    }

    @Test
    fun idiomSectionHasOneParagraphPerIdiom() {
        val a = MuellerFormatter.format(give)
        val idioms = a.paragraphs.filter { it.phrase?.kind == PhraseKind.Idiom }.map { it.phrase!!.text }
        assertEquals(listOf("to give as good as one gets", "to give smb. the creeps", "give or take"), idioms)
        assertEquals("to give smb. the creeps нагнать страху на кого-л.; бросить кого-л. в дрожь", texts(a)[6])
        assertEquals("*)", a.paragraphs[5].runs.first().text)
        assertEquals(RunStyle.Marker, a.paragraphs[5].runs.first().style)
    }

    @Test
    fun ordinaryParagraphsHaveNoPhrase() {
        val a = MuellerFormatter.format(give)
        assertEquals(listOf(null, null), a.paragraphs.take(2).map { it.phrase })
    }

    @Test
    fun anExampleRepeatingThePhraseStaysInItsEntry() {
        val come = MuellerFormatter.format("come\n\n  #) come down а) падать; к) _разг. come раскошелиться; come down with your money! раскошеливайтесь!; come for заходить за\n")
        assertEquals(listOf("come down", "come for"), come.paragraphs.mapNotNull { it.phrase?.text })
    }

    @Test
    fun shortTranslationSkipsMarkersAndParentheses() {
        val come = MuellerFormatter.format("come\n\n  #) come down а) падать (о снеге, дожде); б) спускаться\n")
        assertEquals("падать", come.shortTranslation(from = 0))
        val and = MuellerFormatter.format("and\n\n  [ænd] (полная форма); [ənd] _cj. и; а\n")
        assertEquals("и", and.shortTranslation())
    }
}
