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
}
