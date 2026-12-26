package com.hintreader.app.reader.layout

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.text.StaticLayout
import android.util.LruCache
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.core.graphics.withTranslation
import com.hintreader.app.reader.style.SpanStyle
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.app.reader.style.TextBlock
import com.hintreader.dict.Words
import kotlin.math.abs

/** A word on a page: its block, its character range in the block's text and the word itself. */
data class WordHit(val blockIndex: Int, val start: Int, val end: Int, val text: String)

/**
 * Draws [Page]s. Layouts are rebuilt on demand with the same [TextLayoutFactory] settings as
 * the paginator (so lines match exactly) and cached. Main-thread only.
 */
class PageRenderer(
    private val book: StyledBook,
    private val geometry: PageGeometry,
    textColor: Int,
) {
    private val factory = TextLayoutFactory(geometry, textColor)
    private val layouts = LruCache<Int, StaticLayout>(256)
    private val bitmaps = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val bleed = geometry.em(1f) // horizontal clip slack for italic overhangs
    /** Justification extra per line as drawn (see [justificationExtra]), per layout. */
    private val drawnExtras = java.util.WeakHashMap<StaticLayout, MutableMap<Int, Float>>()
    private var lineBitmap: Bitmap? = null

    /** Draws [page] with its content area's top-left at the canvas origin. */
    fun draw(canvas: Canvas, page: Page) {
        for (slice in page.slices) when (slice) {
            is TextSlice -> drawText(canvas, slice)
            is ImageSlice -> drawImage(canvas, slice)
        }
    }

    fun layout(blockIndex: Int): StaticLayout =
        layouts.get(blockIndex) ?: factory.layout(book.blocks[blockIndex] as TextBlock).also { layouts.put(blockIndex, it) }

    /**
     * The note link under a tap at ([x], [y]) in content-area coordinates (B-7), or null. Note
     * marks are small superscripts, so each mark's box is enlarged by [slopPx] on every side;
     * the nearest mark wins when several boxes contain the tap.
     */
    fun noteAt(page: Page, x: Float, y: Float, slopPx: Float): String? {
        var best: String? = null
        var bestDistance = Float.MAX_VALUE
        for (slice in page.slices) {
            if (slice !is TextSlice) continue
            if (y < slice.top - slopPx || y > slice.top + slice.height + slopPx) continue
            val block = book.blocks[slice.blockIndex] as TextBlock
            val notes = block.spans.filter { (it.style as? SpanStyle.Link)?.isNote == true && it.end > slice.charStart && it.start < slice.charEnd }
            if (notes.isEmpty()) continue
            val layout = layout(slice.blockIndex)
            val dy = slice.top - layout.getLineTop(slice.lineStart)
            for (span in notes) {
                val line = layout.getLineForOffset(span.start)
                if (line < slice.lineStart || line >= slice.lineEnd) continue
                val left = slice.left + minOf(layout.getPrimaryHorizontal(span.start), layout.getPrimaryHorizontal(span.end))
                val right = slice.left + maxOf(layout.getPrimaryHorizontal(span.start), layout.getPrimaryHorizontal(span.end))
                val top = (layout.getLineTop(line) + dy).toFloat()
                val bottom = (layout.getLineBottom(line) + dy).toFloat()
                if (x < left - slopPx || x > right + slopPx || y < top - slopPx || y > bottom + slopPx) continue
                val distance = maxOf(0f, left - x, x - right) + maxOf(0f, top - y, y - bottom)
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = (span.style as SpanStyle.Link).href
                }
            }
        }
        return best
    }

    /**
     * The word under a press at ([x], [y]) in content-area coordinates, or null when the press
     * is not on a word (space, punctuation, margin, image). A press up to [slopPx] beside a word
     * still finds it (fingers are imprecise); the word may continue on another line or page.
     */
    fun wordAt(page: Page, x: Float, y: Float, slopPx: Float): WordHit? {
        for (slice in page.slices) {
            if (slice !is TextSlice) continue
            if (y < slice.top || y >= slice.top + slice.height) continue
            val block = book.blocks[slice.blockIndex] as TextBlock
            val layout = layout(slice.blockIndex)
            val dy = slice.top - layout.getLineTop(slice.lineStart)
            val line = layout.getLineForVertical((y - dy).toInt()).coerceIn(slice.lineStart, slice.lineEnd - 1)
            val lx = x - slice.left
            for (probe in listOf(lx, lx - slopPx, lx + slopPx)) {
                val index = charAt(layout, line, probe) ?: continue
                val range = Words.at(block.text, index) ?: continue
                return WordHit(slice.blockIndex, range.first, range.last + 1, Words.text(block.text, range))
            }
            return null
        }
        return null
    }

    /** Index of the character on [line] whose drawn box contains [x], or null (outside the text). */
    private fun charAt(layout: StaticLayout, line: Int, x: Float): Int? {
        val start = layout.getLineStart(line)
        val end = layout.getLineEnd(line)
        // getOffsetForHorizontal ignores justification too: scan the line's drawn boxes.
        for (i in start until end) {
            val (left, right) = charBox(layout, line, i)
            if (x >= left && x <= right) return i
        }
        return null
    }

    /** Drawn horizontal box of character [i] on [line] (see [drawnX]). */
    private fun charBox(layout: StaticLayout, line: Int, i: Int): Pair<Float, Float> {
        val a = drawnX(layout, line, i)
        val b = if (i + 1 < layout.getLineEnd(line)) drawnX(layout, line, i + 1)
        else a + layout.paint.measureText(layout.text, i, i + 1)
        return minOf(a, b) to maxOf(a, b)
    }

    /**
     * Where the boundary before [offset] is drawn on [line]. `getPrimaryHorizontal` ignores
     * inter-word justification on the baseline tablet (Android 10): each space before [offset] on
     * a justified line is drawn wider (or narrower) by the line's extra (as Android's TextLine
     * stretches only U+0020, not trailing spaces).
     */
    private fun drawnX(layout: StaticLayout, line: Int, offset: Int): Float {
        val natural = layout.getPrimaryHorizontal(offset)
        val extra = justificationExtra(layout, line)
        if (extra == 0f) return natural
        val text = layout.text
        var spaces = 0
        for (i in layout.getLineStart(line) until minOf(offset, visibleEnd(layout, line))) if (text[i] == ' ') spaces++
        return natural + extra * spaces
    }

    /** End of [line] without trailing whitespace. */
    private fun visibleEnd(layout: StaticLayout, line: Int): Int {
        val text = layout.text
        val start = layout.getLineStart(line)
        var end = layout.getLineEnd(line)
        while (end > start && text[end - 1].isWhitespace()) end--
        return end
    }

    /**
     * Extra width of each space on a justified [line]; 0 for lines that are not stretched.
     * Negative when the line breaker fitted a line a few px wider than the column (most often
     * with PT Serif next to italic runs): Android then draws its spaces narrower (B-48).
     */
    private fun justificationExtra(layout: StaticLayout, line: Int): Float =
        drawnExtras.getOrPut(layout) { HashMap() }.getOrPut(line) {
            val computed = computedExtra(layout, line)
            if (computed == 0f) 0f else if (drawnStretched(layout, line, computed)) computed else 0f
        }

    /**
     * Whether [line] is drawn stretched by [extra] per space, as stock Android draws justified
     * lines, or at its natural width: realme UI (Android 13) leaves some lines of the bundled
     * fonts unstretched, so predicted boxes drifted right (B-50). The line is drawn once into a
     * bitmap and its ink's right edge compared with both widths.
     */
    private fun drawnStretched(layout: StaticLayout, line: Int, extra: Float): Boolean {
        val top = layout.getLineTop(line)
        val height = layout.getLineBottom(line) - top
        val width = layout.width + 2 * bleed
        val bitmap = lineBitmap?.takeIf { it.width >= width && it.height >= height }
            ?: createBitmap(width, height, Bitmap.Config.ALPHA_8).also { lineBitmap = it }
        bitmap.eraseColor(0)
        Canvas(bitmap).withTranslation(bleed.toFloat(), -top.toFloat()) {
            clipRect(-bleed, top, layout.width + bleed, top + height)
            layout.draw(this)
        }
        val inkRight = (width - 1 downTo 0).firstOrNull { x -> (0 until height).any { y -> Color.alpha(bitmap[x, y]) > 64 } }
            ?.let { it - bleed } ?: return true
        val stretchedRight = layout.getParagraphRight(line).toFloat()
        val naturalRight = stretchedRight - extra * spaces(layout, line)
        return abs(inkRight - stretchedRight) <= abs(inkRight - naturalRight)
    }

    /** U+0020 spaces on [line] before its trailing whitespace (the ones justification stretches). */
    private fun spaces(layout: StaticLayout, line: Int): Int {
        val text = layout.text
        return (layout.getLineStart(line) until visibleEnd(layout, line)).count { text[it] == ' ' }
    }

    /** The extra per space if [line] is drawn justified as stock Android draws it. */
    private fun computedExtra(layout: StaticLayout, line: Int): Float {
        if (!factory.isJustified(layout)) return 0f
        if (line == layout.lineCount - 1) return 0f // a paragraph's last line is not justified
        val text = layout.text
        val start = layout.getLineStart(line)
        val end = visibleEnd(layout, line)
        if (end <= start || text[layout.getLineEnd(line) - 1] == '\n') return 0f
        var spaces = 0
        for (i in start until end) if (text[i] == ' ') spaces++
        if (spaces == 0) return 0f
        val naturalRight = layout.getPrimaryHorizontal(end - 1) + layout.paint.measureText(text, end - 1, end) +
            hyphenWidth(layout, line)
        return (layout.getParagraphRight(line) - naturalRight) / spaces
    }

    /**
     * Width of the hyphen Android draws after [line] when it broke a word there (the line ends
     * between two letters); 0 otherwise. The hyphen is not in the text: measuring the line up
     * to its last character missed it and spread its width over the spaces, shifting the boxes
     * right (phones, whose narrow columns hyphenate often). Android draws U+002D (checked on
     * Android 10 and 17; `getLineMax` includes it but is wrong for PT Serif).
     */
    private fun hyphenWidth(layout: StaticLayout, line: Int): Float {
        val text = layout.text
        val end = layout.getLineEnd(line)
        if (end >= text.length || !text[end - 1].isLetter() || !text[end].isLetter()) return 0f
        return layout.paint.measureText("-")
    }

    /**
     * Boxes of [hit] on [page] (one per line), in content-area coordinates, for highlighting:
     * from the font's ascent to its descent around the baseline, not the whole line slot (whose
     * line spacing would show as a band under the word).
     */
    fun wordRects(page: Page, hit: WordHit): List<RectF> {
        val rects = mutableListOf<RectF>()
        for (slice in page.slices) {
            if (slice !is TextSlice || slice.blockIndex != hit.blockIndex) continue
            val layout = layout(slice.blockIndex)
            val metrics = layout.paint.fontMetrics
            val dy = slice.top - layout.getLineTop(slice.lineStart)
            for (line in slice.lineStart until slice.lineEnd) {
                val from = maxOf(hit.start, layout.getLineStart(line))
                val to = minOf(hit.end, layout.getLineEnd(line))
                if (from >= to) continue
                val left = charBox(layout, line, from).first
                val right = charBox(layout, line, to - 1).second
                val baseline = (layout.getLineBaseline(line) + dy).toFloat()
                rects += RectF(slice.left + left, baseline + metrics.ascent, slice.left + right, baseline + metrics.descent)
            }
        }
        return rects
    }

    private fun drawText(canvas: Canvas, slice: TextSlice) {
        val layout = layout(slice.blockIndex)
        val lineTop = layout.getLineTop(slice.lineStart)
        val lineBottom = layout.getLineBottom(slice.lineEnd - 1)
        canvas.withTranslation(slice.left.toFloat(), (slice.top - lineTop).toFloat()) {
            clipRect(-bleed, lineTop, layout.width + bleed, lineBottom)
            layout.draw(this)
        }
    }

    private fun drawImage(canvas: Canvas, slice: ImageSlice) {
        val id = (book.blocks[slice.blockIndex] as? com.hintreader.app.reader.style.ImageBlock)?.imageId ?: return
        val bitmap = bitmap(id, slice.width, slice.height) ?: return
        canvas.drawBitmap(bitmap, null, Rect(slice.left, slice.top, slice.left + slice.width, slice.top + slice.height), bitmapPaint)
    }

    private fun bitmap(id: String, width: Int, height: Int): Bitmap? {
        val key = "$id@${width}x$height"
        bitmaps.get(key)?.let { return it }
        val data = book.images[id]?.read() ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) sample *= 2
        val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        bitmaps.put(key, bitmap)
        return bitmap
    }
}
