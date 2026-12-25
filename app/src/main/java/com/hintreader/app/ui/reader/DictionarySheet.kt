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
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import com.hintreader.ai.ExplainAnswer
import com.hintreader.app.ai.ExplainState
import com.hintreader.app.ui.settings.aiErrorText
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
    /** "Translate" with AI (B-61); null when no AI server is set up (nothing is shown). */
    explain: ExplainState? = null,
    onExplain: () -> Unit = {},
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
    // An answer to "Translate" makes a short article taller than half the window: the sheet, open
    // at its content's height, would grow up over the pressed word. It settles at half height
    // instead, unless the reader had already pulled it up.
    val windowHalf = LocalWindowInfo.current.containerSize.height / 2f
    var belowHalfWhenAsked by remember(result) { mutableStateOf(false) }
    LaunchedEffect(explain is ExplainState.Loading) {
        if (explain is ExplainState.Loading) {
            belowHalfWhenAsked = (runCatching { sheetState.requireOffset() }.getOrNull() ?: 0f) > windowHalf
        }
    }
    LaunchedEffect(explain is ExplainState.Answered || explain is ExplainState.Failed) {
        if ((explain is ExplainState.Answered || explain is ExplainState.Failed) && belowHalfWhenAsked && !short) {
            // Once the answer is laid out (the half-height anchor comes with the taller content).
            repeat(3) { withFrameNanos { } }
            if ((runCatching { sheetState.requireOffset() }.getOrNull() ?: windowHalf) < windowHalf) runCatching { sheetState.partialExpand() }
        }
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
        // Scrolled to the focused block once, when the article opens: an answer to "Translate"
        // appearing above it later moves the block, and following it would hide the answer.
        var focusShown by remember(result) { mutableStateOf(false) }
        // A saved answer (a history row) is what the reader came back for: no scroll then.
        val answeredAtOpen = remember(result) { explain is ExplainState.Answered }
        LaunchedEffect(focusTop, focusBottom) {
            if (focusShown || answeredAtOpen) return@LaunchedEffect
            val top = focusTop ?: return@LaunchedEffect
            val bottom = focusBottom ?: return@LaunchedEffect
            focusShown = true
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
        // The reader asked for an explanation: it appears at the top, so show the top.
        val asked = explain is ExplainState.Loading || explain is ExplainState.Answered || explain is ExplainState.Failed
        LaunchedEffect(asked) {
            if (asked && scroll.value > 0) scroll.animateScrollTo(0)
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
            explain?.let { ExplainSection(it, onExplain, family, secondary) }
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

/**
 * "✨ Translate" (B-61): a button until tapped, then the AI's answer (the word's translation in
 * context in bold, the translated sentence with the word's counterpart highlighted like the
 * word on the page, notes) or what went wrong with "Try again".
 */
@Composable
private fun ExplainSection(state: ExplainState, onExplain: () -> Unit, family: FontFamily, secondary: Color) {
    Column(Modifier.padding(top = 12.dp, bottom = 8.dp).testTag(EXPLAIN_TAG)) {
        when (state) {
            ExplainState.Ready -> FilledTonalButton(onClick = onExplain) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.explain))
            }
            ExplainState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.explain_loading), color = secondary, modifier = Modifier.padding(start = 12.dp))
            }
            is ExplainState.Answered -> Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        stringResource(R.string.explain_source, state.explanation.model),
                        style = MaterialTheme.typography.labelSmall,
                        color = secondary,
                    )
                    val answer = remember(state.explanation) { ExplainAnswer.parse(state.explanation.text) }
                    Text(answer.translation, fontFamily = family, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                    answer.sentence?.let {
                        Text(
                            markedText(it, answer.marks, readerColors().highlight),
                            fontFamily = family,
                            fontSize = 18.sp,
                            lineHeight = 1.4.em,
                            modifier = Modifier.padding(top = 4.dp).testTag(TRANSLATED_SENTENCE_TAG),
                        )
                    }
                    if (answer.notes.isNotEmpty()) {
                        Text(
                            answer.notes,
                            color = if (answer.sentence != null) secondary else Color.Unspecified,
                            fontFamily = family,
                            fontSize = if (answer.sentence != null) 16.sp else 17.sp,
                            lineHeight = 1.4.em,
                            modifier = Modifier.padding(top = if (answer.sentence != null) 8.dp else 4.dp),
                        )
                    }
                }
            }
            is ExplainState.Failed -> {
                Text(aiErrorText(state.error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onExplain, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.explain_retry)) }
            }
        }
    }
}

/** [text] with the [marks] bold on [highlight]. */
private fun markedText(text: String, marks: List<IntRange>, highlight: Color): AnnotatedString = buildAnnotatedString {
    append(text)
    for (mark in marks) addStyle(SpanStyle(fontWeight = FontWeight.Bold, background = highlight), mark.first, mark.last + 1)
}

/** Test tag of the translated sentence in the AI's answer (UI tests). */
internal const val TRANSLATED_SENTENCE_TAG = "dictionary-translated-sentence"

/** Test tag of the "Translate" section (UI tests). */
internal const val EXPLAIN_TAG = "dictionary-explain"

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
 * Article styles: markers bold, labels italic and dimmed, transcriptions in the system
 * serif: the bundled reading fonts lack phonetic symbols, and so does the system sans of some
 * devices, where Android then mixes in letters of another font.
 */
private fun ArticleParagraph.annotated(labelColor: Color): AnnotatedString = buildAnnotatedString {
    for (run in runs) when (run.style) {
        RunStyle.Plain -> append(run.text)
        RunStyle.Marker -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(run.text) }
        RunStyle.Label -> withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = labelColor)) { append(run.text) }
        RunStyle.Transcription -> withStyle(SpanStyle(fontFamily = FontFamily.Serif)) { append(run.text) }
    }
}

/** Test tag of the scrollable article text (UI tests). */
internal const val DICTIONARY_TAG = "dictionary"
