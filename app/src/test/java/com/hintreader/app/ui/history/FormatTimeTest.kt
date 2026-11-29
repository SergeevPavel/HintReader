package com.hintreader.app.ui.history

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class FormatTimeTest {
    private val today = LocalDate.of(2026, 11, 29)
    private fun millis(y: Int, m: Int, d: Int, h: Int, min: Int) =
        LocalDate.of(y, m, d).atTime(h, min).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun timeTodayDateThisYearFullDateBefore() {
        assertEquals("14:02", formatTime(millis(2026, 11, 29, 14, 2), ZoneOffset.UTC, today))
        assertEquals("28 Nov", formatTime(millis(2026, 11, 28, 23, 59), ZoneOffset.UTC, today))
        assertEquals("3 Feb 2025", formatTime(millis(2025, 2, 3, 8, 0), ZoneOffset.UTC, today))
    }
}
