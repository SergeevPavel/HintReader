package com.hintreader.app.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hintreader.app.data.BookEntity
import com.hintreader.app.ui.theme.LocalDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface CoverState {
    data object Loading : CoverState
    data object None : CoverState
    class Loaded(val bitmap: Bitmap) : CoverState
}

/**
 * The book's cover, [width] wide and half as high again; one drawn from the title and the author
 * if the book has none (or it cannot be decoded). Decorative: the title stands next to it.
 */
@Composable
internal fun BookCover(book: BookEntity, width: Dp, modifier: Modifier = Modifier) = Cover(book.title, book.authors, book.coverPath, width, modifier)

/** [path]: of the picture; null draws a cover. */
@Composable
internal fun Cover(title: String, authors: String, path: String?, width: Dp, modifier: Modifier = Modifier, loading: Boolean = false) {
    val height = width * 1.5f
    val density = LocalDensity.current
    val widthPx = with(density) { width.roundToPx() }
    val heightPx = with(density) { height.roundToPx() }
    val state by produceState(if (path == null && !loading) CoverState.None else CoverState.Loading, path, loading, widthPx, heightPx) {
        if (path == null) {
            value = if (loading) CoverState.Loading else CoverState.None
        } else {
            value = withContext(Dispatchers.IO) { CoverThumbnails.load(path, widthPx, heightPx) }?.let(CoverState::Loaded) ?: CoverState.None
        }
    }
    Box(modifier.size(width, height).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        when (val s = state) {
            CoverState.Loading -> Unit
            CoverState.None -> DrawnCover(title, authors, width)
            is CoverState.Loaded -> Image(
                s.bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                // A white cover would glare on the dark page.
                colorFilter = if (LocalDarkTheme.current) DIMMED else null,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun DrawnCover(title: String, authors: String, width: Dp) {
    // A picture, so its text follows the size of the cover, not the font scale of the device.
    val density = LocalDensity.current
    val titleSize = with(density) { (width * titleScale(title)).toSp() }
    val authorSize = with(density) { (width / 10).toSp() }
    Column(
        Modifier
            .fillMaxSize()
            .background(if (LocalDarkTheme.current) Color(0xFF4A4E3A) else Color(0xFF5A5E3A))
            .padding(horizontal = width / 14, vertical = width / 9)
            .clearAndSetSemantics {},
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val color = if (LocalDarkTheme.current) Color(0xFFCFC6B4) else Color(0xFFF2E7D3)
        Text(
            title, color = color, fontFamily = FontFamily.Serif, fontSize = titleSize, lineHeight = titleSize * 1.2f,
            textAlign = TextAlign.Center, maxLines = 6, overflow = TextOverflow.Ellipsis,
        )
        Text(
            authors, color = color, fontFamily = FontFamily.Serif, fontSize = authorSize, lineHeight = authorSize * 1.2f,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Text size of a drawn title, as a part of the cover's width: smaller if a long word would not fit in a line. */
internal fun titleScale(title: String): Float {
    val longest = title.split(' ', '-').maxOf { it.length }
    return (TEXT_WIDTH / (longest * LETTER_WIDTH)).coerceIn(1 / 14f, 1 / 7.5f)
}

/** The cover's width without its margins. */
private const val TEXT_WIDTH = 0.85f
/** Of a serif letter on average, in text sizes; rather too much than too little. */
private const val LETTER_WIDTH = 0.62f

private val DIMMED = ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(0.78f, 0.78f, 0.78f, 1f) })
