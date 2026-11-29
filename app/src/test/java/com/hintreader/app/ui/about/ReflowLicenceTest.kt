package com.hintreader.app.ui.about

import org.junit.Assert.assertEquals
import org.junit.Test

class ReflowLicenceTest {

    @Test
    fun linesOfAParagraphAreJoined() {
        val text = "  The licenses for most software are designed to take away your\nfreedom to share and change it.\n"
        assertEquals(
            listOf("The licenses for most software are designed to take away your freedom to share and change it."),
            reflowLicence(text),
        )
    }

    @Test
    fun blankLinesSeparateParagraphs() {
        val text = "                    GNU GENERAL PUBLIC LICENSE\n                       Version 3, 29 June 2007\n\n" +
            "                            Preamble\n  \n  First paragraph.\r\n\r\nSecond\nparagraph.\n"
        assertEquals(
            listOf("GNU GENERAL PUBLIC LICENSE Version 3, 29 June 2007", "Preamble", "First paragraph.", "Second paragraph."),
            reflowLicence(text),
        )
    }

    @Test
    fun separatorLinesAreDropped() {
        val text = "Attribution-ShareAlike 4.0 International\n\n=======================================\n\nCreative Commons"
        assertEquals(listOf("Attribution-ShareAlike 4.0 International", "Creative Commons"), reflowLicence(text))
    }
}
