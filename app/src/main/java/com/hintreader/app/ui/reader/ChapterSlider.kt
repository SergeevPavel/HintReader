package com.hintreader.app.ui.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.hintreader.app.R
import com.hintreader.app.reader.layout.TocItem
import com.hintreader.app.reader.layout.sliderMarks
import kotlin.math.abs
import kotlin.math.roundToInt

internal const val SLIDER_TAG = "chapter-slider"

/** The track starts this far inside the component, so that its ends can be touched. */
internal val SliderInset = 12.dp
private val TouchHeight = 48.dp
private val TrackHeight = 3.dp
private val MarkHeight = 8.dp
private val HandleWidth = 4.dp
private val HandleHeight = 20.dp
/** A touch this close to the handle picks it up where it is; elsewhere the handle jumps there. */
private val HandleReach = 24.dp
private const val CHAPTER_ALPHA = 0.55f

/**
 * The progress slider (B-46): one line over the whole book, the read portion in the accent
 * colour, with a divider where each chapter starts (thicker for parts, see [sliderMarks]) and an
 * upright bar as the handle. [dragged] is the handle's position (0..1) while the reader moves it,
 * null otherwise. Not [enabled] (the pages are not known yet): the bare line.
 */
@Composable
internal fun ChapterSlider(
    pageIndex: Int,
    pageCount: Int,
    items: List<TocItem>,
    enabled: Boolean,
    dragged: Float?,
    onDrag: (Float) -> Unit,
    onRelease: () -> Unit,
    onCancel: () -> Unit,
    onGoToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = readerColors()
    val position = dragged ?: fractionOfPage(pageIndex, pageCount)
    val restingPosition by rememberUpdatedState(fractionOfPage(pageIndex, pageCount))
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    val cancel by rememberUpdatedState(onCancel)
    val label = stringResource(R.string.slider_label)
    val pageOf = stringResource(R.string.page_of, pageAtFraction(position, pageCount) + 1, pageCount)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(TouchHeight)
            // On phones the track's ends lie where a sideways drag is the system's back gesture.
            .systemGestureExclusion()
            .testTag(SLIDER_TAG)
            .semantics {
                contentDescription = label
                if (enabled) {
                    stateDescription = pageOf
                    progressBarRangeInfo = ProgressBarRangeInfo(pageAtFraction(position, pageCount).toFloat(), 0f..(pageCount - 1).toFloat())
                    setProgress { page ->
                        onGoToPage(page.roundToInt().coerceIn(0, pageCount - 1))
                        true
                    }
                } else {
                    disabled()
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val inset = SliderInset.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val track = size.width - 2 * inset
                    val handle = inset + restingPosition * track
                    val grab = if (abs(down.position.x - handle) <= HandleReach.toPx()) handle - down.position.x else 0f
                    val at = { x: Float -> ((x + grab - inset) / track).coerceIn(0f, 1f) }
                    var released = false
                    // Also when the bar is closed during a drag: the gesture's coroutine is cancelled.
                    try {
                        drag(at(down.position.x))
                        released = drag(down.id) {
                            it.consume()
                            drag(at(it.position.x))
                        }
                    } finally {
                        if (released) release() else cancel()
                    }
                }
            },
    ) {
        val trackWidth = (maxWidth - SliderInset * 2).value
        val marks = remember(items, pageCount, trackWidth, enabled) { if (enabled) sliderMarks(items, pageCount, trackWidth) else emptyList() }
        Canvas(Modifier.fillMaxSize()) {
            val start = SliderInset.toPx()
            val width = size.width - 2 * start
            fun bar(color: Color, x: Float, barWidth: Float, barHeight: Float, radius: Float) =
                drawRoundRect(color, Offset(x, (size.height - barHeight) / 2), Size(barWidth, barHeight), CornerRadius(radius))

            val line = TrackHeight.toPx()
            bar(colors.track, start, width, line, line / 2)
            if (!enabled) return@Canvas
            bar(colors.accent, start, width * position, line, line / 2)
            for (mark in marks) {
                val markWidth = (1 + mark.weight).dp.toPx()
                val x = start + width * fractionOfPage(mark.pageIndex, pageCount) - markWidth / 2
                bar(if (mark.weight == 0) colors.text.copy(alpha = CHAPTER_ALPHA) else colors.text, x, markWidth, MarkHeight.toPx(), 0f)
            }
            val handle = HandleWidth.toPx()
            bar(colors.accent, start + width * position - handle / 2, handle, HandleHeight.toPx(), handle / 2)
        }
    }
}
