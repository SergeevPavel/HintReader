package com.hintreader.app.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hintreader.app.R
import com.hintreader.app.reader.style.chapterAt

/**
 * Shown with the top bar (M2 T7, B-15): chapter, a slider over the whole book and `X / N`;
 * tapping the numbers opens "Go to page". Dragging shows the target page and chapter in a
 * bubble above the thumb; the page changes on release. Until the whole book is paginated
 * (no page numbers yet) the slider is disabled.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderBottomBar(state: ReaderState.Ready, onGoToPage: (Int) -> Unit) {
    val pageCount = state.pagination.pageCount
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var askPage by remember { mutableStateOf(false) }
    val chapterOf = { page: Int -> state.book.chapterAt(state.pagination.pages[page].start.blockIndex) ?: state.title }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.95f),
        // A Material Surface already keeps touches from reaching the page below. Do not
        // consume events here: tap and drag detectors of the children cancel themselves when an
        // ancestor consumes their events (the slider could not be dragged, taps were lost).
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.navigationBarsPadding().padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)) {
            Text(
                chapterOf(state.pageIndex),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                BoxWithConstraints(Modifier.weight(1f)) {
                    val thumbPx = with(LocalDensity.current) { THUMB.toPx() }
                    val slider = remember { SliderState() }
                    // Follows the current page, except while the reader drags it.
                    val pageFraction = fractionOfPage(state.pageIndex, pageCount)
                    SideEffect { if (dragFraction == null) slider.value = pageFraction }
                    Slider(
                        state = slider,
                        onValueChange = {
                            dragFraction = it
                            slider.value = it
                        },
                        onValueChangeFinished = {
                            dragFraction?.let { onGoToPage(pageAtFraction(it, pageCount)) }
                            dragFraction = null
                        },
                        enabled = state.complete && pageCount > 1,
                        // No dot at the end of the track (the PM found it looks like a glitch, B-9).
                        track = { SliderDefaults.Track(sliderState = it, enabled = state.complete && pageCount > 1, drawStopIndicator = null) },
                    )
                    val drag = dragFraction
                    if (drag != null) {
                        val target = pageAtFraction(drag, pageCount)
                        Bubble(
                            text = "${target + 1} · ${chapterOf(target)}",
                            centerX = { width -> (drag * (constraints.maxWidth - thumbPx) + thumbPx / 2).toInt() - width / 2 },
                            maxWidth = constraints.maxWidth,
                        )
                    }
                }
                val numbers = if (state.complete) stringResource(R.string.page_of, state.pageIndex + 1, pageCount) else "…"
                Text(
                    numbers,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier
                        .clickable(enabled = state.complete) { askPage = true }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                )
            }
        }
    }
    if (askPage) {
        GoToPageDialog(pageCount, onDismiss = { askPage = false }, onGo = { page ->
            askPage = false
            onGoToPage(page)
        })
    }
}

/** Slider's thumb inset: the thumb's centre runs from THUMB/2 to width − THUMB/2 (approximately). */
private val THUMB = 20.dp

/** A label above the slider, centred on the thumb but kept inside the bar. */
@Composable
private fun Bubble(text: String, centerX: (width: Int) -> Int, maxWidth: Int) {
    Surface(
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0))
                layout(0, 0) {
                    val x = centerX(placeable.width).coerceIn(0, (maxWidth - placeable.width).coerceAtLeast(0))
                    placeable.place(x, -placeable.height - 8.dp.roundToPx())
                }
            },
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

@Composable
private fun GoToPageDialog(pageCount: Int, onDismiss: () -> Unit, onGo: (Int) -> Unit) {
    var input by remember { mutableStateOf("") }
    val page = parsePageInput(input, pageCount)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() } // keyboard at once
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.go_to_page)) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.filter(Char::isDigit).take(7) },
                label = { Text(stringResource(R.string.go_to_page_hint, pageCount)) },
                singleLine = true,
                modifier = Modifier.focusRequester(focus),
                isError = input.isNotEmpty() && page == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { page?.let(onGo) }),
            )
        },
        confirmButton = { TextButton(onClick = { page?.let(onGo) }, enabled = page != null) { Text(stringResource(R.string.go)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
