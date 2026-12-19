package com.hintreader.app.ui.reader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.hintreader.app.reader.layout.TocItem
import com.hintreader.app.reader.layout.chapterLabel
import com.hintreader.app.ui.settings.rememberFontFamily
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hintreader.app.R

private val LabelHeight = 36.dp
/** How far the slider's touch area reaches up behind the chapter line, so that they sit close. */
private val SliderOverlap = 14.dp

/**
 * Shown with the top bar (B-15, B-46): the chapter and `X / N` over a slider for the whole book,
 * in the page's colours and the reading font; tapping the numbers opens "Go to page". While
 * dragging, the chapter and the numbers are those of the page under the thumb, which
 * [onPreview] gets to show (B-30; null: the drag is over); [onGoToPage] only on release. Until the
 * whole book is paginated (no page numbers yet) the slider is disabled.
 * [margin]: the page's side margin.
 */
@Composable
internal fun ReaderBottomBar(
    state: ReaderState.Ready,
    items: List<TocItem>,
    fontId: String,
    margin: Dp,
    prepared: () -> Float,
    onPreview: (Int?) -> Unit,
    onGoToPage: (Int) -> Unit,
) {
    val colors = readerColors()
    val pageCount = state.pagination.pageCount
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var askPage by remember { mutableStateOf(false) }
    // While dragging: the page the slider points at; otherwise the current page.
    val shown = state.at(dragFraction?.let { pageAtFraction(it, pageCount) })

    // A Material Surface already keeps touches from reaching the page below. Do not
    // consume events here: tap and drag detectors of the children cancel themselves when an
    // ancestor consumes their events (the slider could not be dragged, taps were lost).
    Surface(color = colors.background, contentColor = colors.text, modifier = Modifier.fillMaxWidth()) {
        Column {
            HorizontalDivider(color = colors.hairline)
            Box(
                Modifier
                    .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(horizontal = (margin - SliderInset).coerceAtLeast(0.dp))
                    .padding(top = 6.dp, bottom = 2.dp),
            ) {
                ChapterSlider(
                    pageIndex = state.pageIndex,
                    pageCount = pageCount,
                    items = items,
                    enabled = state.complete && pageCount > 1,
                    dragged = dragFraction,
                    onDrag = {
                        dragFraction = it
                        onPreview(pageAtFraction(it, pageCount))
                    },
                    onRelease = {
                        dragFraction?.let { onGoToPage(pageAtFraction(it, pageCount)) }
                        dragFraction = null
                        onPreview(null)
                    },
                    onCancel = {
                        dragFraction = null
                        onPreview(null)
                    },
                    onGoToPage = onGoToPage,
                    modifier = Modifier.padding(top = LabelHeight - SliderOverlap),
                )
                val style = TextStyle(fontFamily = rememberFontFamily(fontId), fontSize = 15.sp)
                Row(Modifier.padding(start = SliderInset).height(LabelHeight), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        chapterLabel(items, shown.chapterBlock()) ?: state.title,
                        style = style,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.complete) {
                        Box(Modifier.fillMaxHeight().clickable { askPage = true }.padding(horizontal = SliderInset), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.page_of, shown.pageIndex + 1, pageCount), style = style, color = colors.muted)
                        }
                    } else {
                        // Page numbers wait for the whole book; how far it has got (B-25).
                        PreparationRing(prepared, colors.muted, size = 16.dp, modifier = Modifier.padding(horizontal = SliderInset))
                    }
                }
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
