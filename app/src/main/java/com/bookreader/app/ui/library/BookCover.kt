package com.bookreader.app.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val CoverWidth = 72.dp
val CoverHeight = 108.dp

/** Book cover thumbnail; a book-icon placeholder when there is no (decodable) cover. */
@Composable
fun BookCover(coverPath: String?, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val widthPx = with(density) { CoverWidth.roundToPx() }
    val heightPx = with(density) { CoverHeight.roundToPx() }
    val bitmap: Bitmap? by produceState<Bitmap?>(null, coverPath) {
        value = coverPath?.let { withContext(Dispatchers.IO) { CoverThumbnails.load(it, widthPx, heightPx) } }
    }
    Box(
        modifier
            .size(CoverWidth, CoverHeight)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(image.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(
                Icons.AutoMirrored.Filled.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}
