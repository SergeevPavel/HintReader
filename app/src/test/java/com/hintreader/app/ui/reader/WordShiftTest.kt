package com.hintreader.app.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class WordShiftTest {

    private val height = 2000f
    private val gap = 32f

    @Test
    fun wordAboveTheSheetDoesNotMove() = assertEquals(0f, wordShift(lineBottom = 600f, gap, sheetTop = 1000f, height), 0f)

    @Test
    fun wordUnderTheSheetMovesJustAboveIt() = assertEquals(682f, wordShift(lineBottom = 1650f, gap, sheetTop = 1000f, height), 0f)

    @Test
    fun shortSheetMovesThePageLess() = assertEquals(282f, wordShift(lineBottom = 1650f, gap, sheetTop = 1400f, height), 0f)

    @Test
    fun expandedSheetCountsAsHalfHeight() = assertEquals(682f, wordShift(lineBottom = 1650f, gap, sheetTop = 100f, height), 0f)

    @Test
    fun hiddenSheetDoesNotMoveThePage() = assertEquals(0f, wordShift(lineBottom = 1650f, gap, sheetTop = height, height), 0f)
}
