package com.hintreader.app.ui.reader

import android.content.pm.ApplicationInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.hintreader.app.R
import com.hintreader.app.settings.FontIds
import com.hintreader.app.ui.settings.rememberFontFamily
import com.hintreader.dict.ArticleParagraph
import com.hintreader.dict.LookupResult
import com.hintreader.dict.SentenceContext
import com.hintreader.dict.RunStyle
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer

/**
 * The dictionary articles for a pressed word, over the page like a footnote (M3): opens at half
 * height at most, a long article can be swiped up and scrolled; swipe down, tap outside or Back
 * (always, also when expanded) closes it. Renders only [LookupResult]: which dictionary and normaliser produced it is not
 * known here. Debuggable builds (HintReader Dev) add "Lookup details": the forms tried.
 *
 * An entry with a [com.hintreader.dict.DictEntry.focus] (the homonym or part of speech of the
 * pressed form, B-40) is marked by a bar on its left and, unless it is already in view at half
 * height, scrolled to the top. A short article gets empty space after it so that the block
 * can still scroll there: the sheet stays at half height and does not cover the pressed word
 * (B-41).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DictionarySheet(
    result: LookupResult,
    fontId: String?,
    onClose: () -> Unit,
    /** The sentence the word was read in (shown in the debug details only, for now). */
    sentence: SentenceContext? = null,
    /** The sheet's top in the window, px, whenever it moves (B-41: the page moves up). */
    onSheetTop: (Float) -> Unit = {},
    /** The reader hides the system bars: the sheet keeps them hidden (B-53). */
    hideSystemBars: Boolean = false,
) {
    val context = LocalContext.current
    val debuggable = remember(context) { context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 }
    // On a short window (a phone in landscape) half height shows little more than the headword:
    // the sheet opens expanded there (B-54).
    val short = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < ShortWindowHeight
    val sheetState = rememberBottomSheetState(
        SheetValue.Hidden,
        if (short) setOf(SheetValue.Hidden, SheetValue.Expanded) else setOf(SheetValue.Hidden, SheetValue.PartiallyExpanded, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val sheetTop by rememberUpdatedState(onSheetTop)
    LaunchedEffect(sheetState) {
        snapshotFlow { runCatching { sheetState.requireOffset() }.getOrNull() }.collect { it?.let(sheetTop) }
    }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
        SheetSystemBars(hidden = hideSystemBars)
        // Back closes the sheet. The sheet's own Back goes from Expanded to half height first,
        // which is invisible when the article fits at half height (it becomes "Expanded" when
        // its content grows): Back then seemed to do nothing.
        BackHandler { scope.launch { sheetState.hide() }.invokeOnCompletion { onClose() } }
        val family = rememberFontFamily(fontId ?: FontIds.DEFAULT)
        val secondary = LocalContentColor.current.copy(alpha = 0.65f)
        val mark = MaterialTheme.colorScheme.primary
        val scroll = rememberScrollState()
        // The first focused block, scrolled to once it is placed.
        val focused = result.entries.indexOfFirst { it.focus != null }
        var focusTop by remember(result) { mutableStateOf<Float?>(null) }
        var focusBottom by remember(result) { mutableStateOf<Float?>(null) }
        val density = LocalDensity.current
        var tail by remember(result) { mutableStateOf(0.dp) }
        val windowHeight = LocalWindowInfo.current.containerSize.height
        val screenHeight = with(density) { windowHeight.toDp() }
        LaunchedEffect(focusTop, focusBottom) {
            val top = focusTop ?: return@LaunchedEffect
            val bottom = focusBottom ?: return@LaunchedEffect
            // Already in view at half height (a short article): no scroll, the headword stays.
            val visible = windowHeight / 2f - with(density) { SheetHeaderHeight.toPx() }
            if (minOf(bottom, top + visible / 2) <= visible) return@LaunchedEffect
            val target = (top - with(density) { FocusMargin.toPx() }).toInt().coerceAtLeast(0)
            if (scroll.maxValue < target) {
                // Too short to scroll that far: room after the article (a screen's height makes
                // the content taller than any sheet), then scroll once it is laid out.
                tail = screenHeight
                withTimeoutOrNull(1000) { snapshotFlow { scroll.maxValue }.first { it >= target } }
            }
            scroll.scrollTo(target)
        }
        Column(
            Modifier
                .testTag(DICTIONARY_TAG)
                .verticalScroll(scroll)
                .padding(horizontal = 32.dp)
                .padding(bottom = 32.dp),
        ) {
            if (!result.found) {
                Headword(result.word, family)
                Text(stringResource(R.string.dictionary_not_found), color = secondary, fontSize = 16.sp)
            }
            for ((e, entry) in result.entries.withIndex()) {
                Headword(entry.headword, family)
                entry.via?.let { Text(it, color = secondary, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 4.dp)) }
                val block = entry.focus?.let { it until entry.article.blockEnd(it) } ?: IntRange.EMPTY
                for ((i, paragraph) in entry.article.paragraphs.withIndex()) {
                    Text(
                        paragraph.annotated(secondary),
                        fontFamily = family,
                        fontSize = 18.sp,
                        lineHeight = 1.4.em,
                        modifier = Modifier
                            .then(if (i in block) Modifier.testTag(FOCUS_TAG).drawBehind { focusBar(mark) } else Modifier)
                            .then(if (e == focused && i == block.first) Modifier.onPlaced { focusTop = it.positionInParent().y } else Modifier)
                            .then(
                                if (e == focused && i == block.last) {
                                    Modifier.onPlaced { focusBottom = it.positionInParent().y + it.size.height }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(start = (paragraph.indent * 20).dp, bottom = 4.dp),
                    )
                }
            }
            val sources = result.entries.map { it.source }.distinct()
            if (sources.isNotEmpty()) {
                Text(sources.joinToString(" · "), color = secondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 16.dp))
            }
            if (debuggable) LookupDetails(result, sentence, secondary)
            Spacer(Modifier.height(tail))
        }
    }
}

/** The bar left of a focused block's paragraph, running into the gap below it. */
private fun DrawScope.focusBar(color: Color) {
    val width = 3.dp.toPx()
    drawRect(color, topLeft = Offset(-16.dp.toPx(), 0f), size = Size(width, size.height))
}

/** Space above a focused block when it is scrolled to the top of the sheet. */
private val FocusMargin = 12.dp

/** The sheet's drag handle area above the article. */
private val SheetHeaderHeight = 48.dp

/** Windows shorter than this (a phone in landscape) open the sheet expanded (B-54). */
private val ShortWindowHeight = 480.dp

/** Test tag of the sentence in the debug details (UI tests). */
internal const val SENTENCE_TAG = "dictionary-sentence"

/** Test tag of the paragraphs of a focused block (UI tests). */
internal const val FOCUS_TAG = "dictionary-focus"

@Composable
private fun Headword(text: String, family: FontFamily) {
    Text(text, fontFamily = family, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

/** Debug only: every form the normaliser proposed, its rule and whether it had an article. */
@Composable
private fun LookupDetails(result: LookupResult, sentence: SentenceContext?, color: Color) {
    var open by remember { mutableStateOf(false) }
    Text(
        stringResource(R.string.dictionary_details),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 16.dp).clickable { open = !open }.padding(vertical = 8.dp),
    )
    if (open) {
        val lines = result.tried.joinToString("\n") { "${if (it.matched) "✓" else "·"} ${it.form}   (${it.rule})" }
        Text(lines.ifEmpty { "—" }, color = color, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        sentence?.let {
            Text(
                buildAnnotatedString {
                    append(it.text.substring(0, it.wordStart))
                    withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)) { append(it.word) }
                    append(it.text.substring(it.wordEnd))
                },
                color = color,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp).testTag(SENTENCE_TAG),
            )
        }
    }
}

/**
 * Article styles: markers bold, labels italic and dimmed, transcriptions in the system font
 * (reading fonts may lack IPA letters).
 */
private fun ArticleParagraph.annotated(labelColor: Color): AnnotatedString = buildAnnotatedString {
    for (run in runs) when (run.style) {
        RunStyle.Plain -> append(run.text)
        RunStyle.Marker -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(run.text) }
        RunStyle.Label -> withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = labelColor)) { append(run.text) }
        RunStyle.Transcription -> withStyle(SpanStyle(fontFamily = FontFamily.Default)) { append(run.text) }
    }
}

/** Test tag of the scrollable article text (UI tests). */
internal const val DICTIONARY_TAG = "dictionary"
