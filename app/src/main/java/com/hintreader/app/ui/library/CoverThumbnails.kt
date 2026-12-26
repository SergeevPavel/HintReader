package com.hintreader.app.ui.library

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.core.graphics.scale
import kotlin.math.roundToInt

/** Decodes cover images downsampled to thumbnail size, with an in-memory LRU cache. */
object CoverThumbnails {

    private val cache = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Blocking; call off the main thread. Returns null if the file is missing or not an image. */
    fun load(path: String, targetWidth: Int, targetHeight: Int): Bitmap? {
        val key = "$path@${targetWidth}x$targetHeight"
        cache.get(key)?.let { return it }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, targetWidth, targetHeight)
        }
        val decoded = BitmapFactory.decodeFile(path, options) ?: return null
        // To the exact size: subsampling alone leaves up to four times the pixels, and a grid of
        // such covers would not fit into the cache.
        val scale = maxOf(targetWidth.toFloat() / decoded.width, targetHeight.toFloat() / decoded.height)
        val bitmap = if (scale >= 1f) decoded else decoded.scale((decoded.width * scale).roundToInt(), (decoded.height * scale).roundToInt())
        cache.put(key, bitmap)
        return bitmap
    }
}

/** Largest power-of-two subsampling that keeps the image at least as large as the target. */
internal fun sampleSize(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Int {
    var size = 1
    while (width / (size * 2) >= targetWidth && height / (size * 2) >= targetHeight) size *= 2
    return size
}
