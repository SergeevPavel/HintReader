package com.hintreader.app.ui.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal const val PREPARATION_TAG = "preparation"

/**
 * How far the book's pages are prepared (B-25), in place of the page numbers until they are
 * known: a thin ring filling clockwise from the top, no text. [done] is read only when drawing,
 * so progress updates redraw the ring alone.
 */
@Composable
internal fun PreparationRing(done: () -> Float, color: Color, size: Dp, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(done().coerceIn(0f, 1f), label = "preparation")
    Canvas(modifier.size(size).testTag(PREPARATION_TAG)) {
        val stroke = 2.dp.toPx()
        val inset = stroke / 2
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        drawArc(color.copy(alpha = color.alpha * 0.3f), 0f, 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
        drawArc(color, -90f, 360f * shown, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}
