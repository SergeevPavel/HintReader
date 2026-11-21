package com.bookreader.app.reader.layout

import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.LeadingMarginSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.SubscriptSpan
import android.text.style.SuperscriptSpan
import android.text.style.TypefaceSpan
import com.bookreader.app.reader.style.Align
import com.bookreader.app.reader.style.BlockStyle
import com.bookreader.app.reader.style.SpanStyle
import com.bookreader.app.reader.style.TextBlock

/**
 * Builds the [StaticLayout] of a text block. Used by both the paginator and the renderer, so
 * measured and drawn lines are identical. Not thread-safe (caches paints): one per thread.
 */
class TextLayoutFactory(
    private val geometry: PageGeometry,
    private val textColor: Int = 0xFF000000.toInt(),
    private val baseTypeface: Typeface = Typeface.SERIF,
    // HIGH_QUALITY is required for hyphenation: with BREAK_STRATEGY_SIMPLE the baseline tablet
    // (Android 10) does not hyphenate at all, leaving wide gaps in justified Russian text.
    // Cost: ~2.3 s vs ~0.9 s (SIMPLE) for 723K chars of Russian text.
    private val breakStrategy: Int = Layout.BREAK_STRATEGY_HIGH_QUALITY,
    private val hyphenationFrequency: Int = Layout.HYPHENATION_FREQUENCY_NORMAL,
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
        if (style.firstLineIndentEm > 0f) {
            text.setSpan(LeadingMarginSpan.Standard(geometry.em(style.firstLineIndentEm), 0), 0, text.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
        }
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint(style), contentWidth(style))
            .setAlignment(
                when (style.align) {
                    Align.Start, Align.Justify -> Layout.Alignment.ALIGN_NORMAL
                    Align.Center -> Layout.Alignment.ALIGN_CENTER
                    Align.End -> Layout.Alignment.ALIGN_OPPOSITE
                },
            )
            .setLineSpacing(0f, geometry.lineSpacingMultiplier)
            .setIncludePad(false)
            .setBreakStrategy(breakStrategy)
            .setHyphenationFrequency(hyphenationFrequency)
        if (style.align == Align.Justify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
        }
        return builder.build()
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
            val typefaceStyle = when {
                style.bold && style.italic -> Typeface.BOLD_ITALIC
                style.bold -> Typeface.BOLD
                style.italic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            typeface = Typeface.create(baseTypeface, typefaceStyle)
        }
    }

    private fun SpanStyle.toAndroidSpans(): List<Any> = when (this) {
        SpanStyle.Bold -> listOf(StyleSpan(Typeface.BOLD))
        SpanStyle.Italic -> listOf(StyleSpan(Typeface.ITALIC))
        SpanStyle.Strikethrough -> listOf(StrikethroughSpan())
        SpanStyle.Subscript -> listOf(SubscriptSpan(), RelativeSizeSpan(SCRIPT_SCALE))
        SpanStyle.Superscript -> listOf(SuperscriptSpan(), RelativeSizeSpan(SCRIPT_SCALE))
        SpanStyle.Monospace -> listOf(TypefaceSpan("monospace"))
        is SpanStyle.Link -> if (isNote) listOf(SuperscriptSpan(), RelativeSizeSpan(SCRIPT_SCALE)) else emptyList()
    }

    private companion object {
        const val SCRIPT_SCALE = 0.7f
    }
}
