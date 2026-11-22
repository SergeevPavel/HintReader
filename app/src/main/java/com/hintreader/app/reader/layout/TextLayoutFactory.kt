package com.hintreader.app.reader.layout

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.LeadingMarginSpan
import android.text.style.MetricAffectingSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.SubscriptSpan
import android.text.style.SuperscriptSpan
import android.text.style.TypefaceSpan
import com.hintreader.app.reader.style.Align
import com.hintreader.app.reader.style.BlockStyle
import com.hintreader.app.reader.style.SpanStyle
import com.hintreader.app.reader.style.TextBlock

/**
 * Builds the [StaticLayout] of a text block. Used by both the paginator and the renderer, so
 * measured and drawn lines are identical. Not thread-safe (caches paints): one per thread.
 */
class TextLayoutFactory(
    private val geometry: PageGeometry,
    private val textColor: Int = 0xFF000000.toInt(),
    private val faces: FontFaces = ReaderFonts.faces(geometry.fontId),
) {
    private data class PaintKey(val scale: Float, val bold: Boolean, val italic: Boolean)

    private val paints = HashMap<PaintKey, TextPaint>()

    fun layout(block: TextBlock): StaticLayout {
        val style = block.style
        val text = SpannableString(block.text)
        for (span in block.spans) {
            for (what in span.style.toAndroidSpans()) {
                text.setSpan(what, span.start, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        applyFaces(text, block)
        if (style.firstLineIndentEm > 0f || style.hangingIndentEm > 0f) {
            val margin = LeadingMarginSpan.Standard(geometry.em(style.firstLineIndentEm), geometry.em(style.hangingIndentEm))
            text.setSpan(margin, 0, text.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
        }
        if (style.align != Align.Justify) return build(text, style, justify = false)
        val justified = build(text, style, justify = true)
        return if (overStretched(justified, withoutMargins(text), paint(style))) build(text, style, justify = false) else justified
    }

    // Lint expects the LineBreaker constants (API 29); the Layout ones have the same values
    // and exist since API 23 (minSdk 26).
    @SuppressLint("WrongConstant")
    private fun build(text: CharSequence, style: BlockStyle, justify: Boolean): StaticLayout {
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint(style), contentWidth(style))
            .setAlignment(
                when (style.align) {
                    Align.Start, Align.Justify -> Layout.Alignment.ALIGN_NORMAL
                    Align.Center -> Layout.Alignment.ALIGN_CENTER
                    Align.End -> Layout.Alignment.ALIGN_OPPOSITE
                },
            )
            .setLineSpacing(0f, uniformSpacing(paint(style), style.lineSpacing ?: geometry.lineSpacingMultiplier))
            .setIncludePad(false)
            // HIGH_QUALITY is required for hyphenation: with BREAK_STRATEGY_SIMPLE the baseline
            // tablet (Android 10) does not hyphenate at all, leaving wide gaps in justified
            // Russian text. Cost: ~2.3 s vs ~0.9 s (SIMPLE) for 723K chars of Russian text.
            .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NORMAL)
        if (justify) builder.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
        return builder.build().also { if (justify) justified += it }
    }

    /** Layouts this factory built justified (`Layout.getJustificationMode` needs API 33). */
    private val justified: MutableSet<Layout> =
        java.util.Collections.synchronizedSet(java.util.Collections.newSetFromMap(java.util.WeakHashMap())) // paginator threads

    /** Whether [layout], built by this factory, is justified (inter-word). */
    fun isJustified(layout: Layout): Boolean = layout in justified

    /**
     * True when justifying would stretch a word gap by more than [MAX_GAP_STRETCH_EM]: a short
     * line of few long words (front matter, URLs, narrow phone pages). Such a paragraph is set
     * ragged instead (B-4). Only lines with few gaps can stretch that much, so only those are
     * measured; the paragraph's last line is never justified.
     */
    /**
     * The line-spacing multiplier giving every font the line pitch the system serif has with
     * [spacing] (B-28): fonts differ in their own line height (at 18 sp: serif 1.17 em, PT Serif
     * 1.32 em, Literata 1.49 em), which made bundled fonts' pages up to 27 % airier.
     */
    private fun uniformSpacing(paint: TextPaint, spacing: Float): Float =
        spacing * referenceLineHeightEm / lineHeightEm(paint)

    /** [text] without leading-margin spans: `getDesiredWidth` would add the indent to every line. */
    private fun withoutMargins(text: SpannableString): CharSequence {
        val margins = text.getSpans(0, text.length, LeadingMarginSpan::class.java)
        if (margins.isEmpty()) return text
        return SpannableString(text).apply { margins.forEach(::removeSpan) }
    }

    private fun overStretched(layout: Layout, text: CharSequence, paint: TextPaint): Boolean {
        val limit = geometry.em(MAX_GAP_STRETCH_EM)
        for (line in 0 until layout.lineCount - 1) {
            val start = layout.getLineStart(line)
            var end = layout.getLineEnd(line)
            while (end > start && (text[end - 1] == ' ' || text[end - 1] == '\u00A0' || text[end - 1] == '\n')) end--
            var gaps = 0
            for (i in start until end) if (text[i] == ' ' || text[i] == '\u00A0') gaps++
            if (gaps == 0 || gaps > MAX_GAPS_MEASURED) continue
            val available = layout.getParagraphRight(line) - layout.getParagraphLeft(line)
            val natural = Layout.getDesiredWidth(text, start, end, paint)
            if ((available - natural) / gaps > limit) return true
        }
        return false
    }

    /** Width available to a block after its margins (never below a quarter of the page). */
    fun contentWidth(style: BlockStyle): Int =
        (geometry.widthPx - geometry.em(style.marginStartEm) - geometry.em(style.marginEndEm))
            .coerceAtLeast(geometry.widthPx / 4)

    fun left(style: BlockStyle): Int = geometry.em(style.marginStartEm)
        .coerceAtMost(geometry.widthPx - contentWidth(style))

    private fun paint(style: BlockStyle): TextPaint = paints.getOrPut(PaintKey(style.fontScale, style.bold, style.italic)) {
        TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            textSize = geometry.textSizePx * style.fontScale
            color = textColor
            textLocale = geometry.locale
            typeface = faces.get(style.bold, style.italic)
        }
    }

    /**
     * Bold/italic runs get the matching face of the reading font (the real bold and italic
     * files of bundled fonts, not synthesized ones): each run's style is the block's plus the
     * spans covering it.
     */
    private fun applyFaces(text: SpannableString, block: TextBlock) {
        val marks = block.spans.filter { it.style == SpanStyle.Bold || it.style == SpanStyle.Italic }
        if (marks.isEmpty()) return
        val cuts = (marks.flatMap { listOf(it.start, it.end) } + 0 + text.length).distinct().sorted()
        for ((from, to) in cuts.zipWithNext()) {
            if (from >= to) continue
            val covering = marks.filter { it.start <= from && it.end >= to }
            val bold = block.style.bold || covering.any { it.style == SpanStyle.Bold }
            val italic = block.style.italic || covering.any { it.style == SpanStyle.Italic }
            if (bold == block.style.bold && italic == block.style.italic) continue
            text.setSpan(FaceSpan(faces.get(bold, italic)), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    /** Sets the typeface of a run (TypefaceSpan(Typeface) needs API 28). */
    private class FaceSpan(private val face: Typeface) : MetricAffectingSpan() {
        override fun updateMeasureState(paint: TextPaint) { paint.typeface = face }
        override fun updateDrawState(paint: TextPaint) { paint.typeface = face }
    }

    private fun SpanStyle.toAndroidSpans(): List<Any> = when (this) {
        SpanStyle.Bold, SpanStyle.Italic -> emptyList() // see applyFaces
        SpanStyle.Strikethrough -> listOf(StrikethroughSpan())
        SpanStyle.Subscript -> listOf(SubscriptSpan(), RelativeSizeSpan(SCRIPT_SCALE))
        SpanStyle.Superscript -> listOf(SuperscriptSpan(), RelativeSizeSpan(SCRIPT_SCALE))
        SpanStyle.Monospace -> listOf(TypefaceSpan("monospace"))
        is SpanStyle.Link -> if (isNote) listOf(SuperscriptSpan(), RelativeSizeSpan(SCRIPT_SCALE)) else emptyList()
    }

    private companion object {
        /** Natural line height of the system serif in em: the reference for every font (B-28). */
        val referenceLineHeightEm: Float by lazy {
            lineHeightEm(TextPaint().apply { textSize = 100f; typeface = Typeface.SERIF })
        }

        fun lineHeightEm(paint: TextPaint): Float {
            val metrics = paint.fontMetrics
            return (metrics.descent - metrics.ascent) / paint.textSize
        }

        const val SCRIPT_SCALE = 0.7f

        /**
         * Largest extra width of one word gap for a justified line, in em (a space is ~0.25 em).
         * Measured on a phone (870 px, 18 sp): >1.5 em in ~15 % of paragraphs, >2.5 em in 3–4 %
         * (front matter, URLs, lines of one gap); on the tablet >2.5 em in ~0.03 %. A whole
         * paragraph set ragged is only worth it for the extreme gaps.
         */
        const val MAX_GAP_STRETCH_EM = 2.5f

        /** Lines with more gaps cannot exceed the stretch limit in practice; not measured. */
        const val MAX_GAPS_MEASURED = 4
    }
}
