package com.hintreader.app.reader.layout

import android.text.Layout

/**
 * Line geometry of a laid-out text block — all the paginator needs, without keeping the
 * [Layout] (and its text) in memory. Accessors mirror [Layout]'s.
 */
class LineMetrics private constructor(
    /** Line tops; the extra last entry is the layout height (= bottom of the last line). */
    private val tops: IntArray,
    /** Line start offsets; the extra last entry is the text end. */
    private val starts: IntArray,
) {
    val lineCount: Int get() = tops.size - 1
    val height: Int get() = tops[lineCount]

    fun getLineTop(line: Int): Int = tops[line]
    fun getLineBottom(line: Int): Int = tops[line + 1]
    fun getLineStart(line: Int): Int = starts[line]
    fun getLineEnd(line: Int): Int = starts[line + 1]

    companion object {
        fun of(layout: Layout): LineMetrics {
            val n = layout.lineCount
            val tops = IntArray(n + 1) { layout.getLineTop(it) }
            val starts = IntArray(n + 1) { if (it < n) layout.getLineStart(it) else layout.getLineEnd(n - 1) }
            return LineMetrics(tops, starts)
        }
    }
}
