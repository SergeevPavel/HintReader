package com.bookreader.app.reader.style

import com.bookreader.fb2.PullFb2Parser
import org.junit.Assert.assertEquals
import org.junit.Test

class TypographyTest {
    private val nbsp = ' '

    @Test
    fun typewriterDashBecomesEmDashBoundToPreviousWord() {
        assertEquals("думаю,$nbsp— сказал", typography("думаю, -- сказал"))
        assertEquals("a$nbsp— b", typography("a --- b"))
    }

    @Test
    fun dialogueDashKeepsNormalSpace() {
        assertEquals("— Я думаю,$nbsp— сказал князь.", typography("-- Я думаю, -- сказал князь."))
        assertEquals("— Да", typography("— Да"))
    }

    @Test
    fun hyphensInsideWordsAndRangesAreKept() {
        assertEquals("кто-то 1885-1886 --flag", typography("кто-то 1885-1886 --flag"))
    }

    @Test
    fun existingDashesAreBound() {
        assertEquals("слово$nbsp— другое", typography("слово — другое"))
        assertEquals("слово$nbsp– другое", typography("слово – другое"))
    }

    @Test
    fun appliedThroughStyler() {
        val xml = """<FictionBook><body><section><p>-- Сейчас, -- прибавила <emphasis>она</emphasis>.</p></section></body></FictionBook>"""
        val block = BlockStyler().style(PullFb2Parser().parse(xml.byteInputStream())).blocks.single() as TextBlock
        assertEquals("— Сейчас,$nbsp— прибавила она.", block.text)
        assertEquals("она", block.text.substring(block.spans.single().start, block.spans.single().end))
    }

    @Test
    fun entityNamesWithoutAmpersandAreRepaired() {
        assertEquals("REGISTRY OF MISDEEDS & REDRESS", typography("REGISTRY OF MISDEEDS amp; REDRESS"))
        assertEquals("said \"Hi!\" twice", typography("said quot;Hi!quot; twice"))
        assertEquals("a < b > c", typography("a lt; b gt; c"))
        // Limitation: right after a letter it is not repaired (indistinguishable from a word).
        assertEquals("'quotedapos;", typography("apos;quotedapos;"))
        assertEquals("${nbsp}x", typography("nbsp;x"))
    }

    @Test
    fun entityLikeTextInsideWordsIsKept() {
        assertEquals("camp; lamp; 5amp; &amp;", typography("camp; lamp; 5amp; &amp;"))
    }

    @Test
    fun dashesNextToNonBreakingSpaces() {
        assertEquals("a$nbsp— b", typography("a$nbsp-- b"))
        assertEquals("— Я", typography("-- Я"))
    }
}
