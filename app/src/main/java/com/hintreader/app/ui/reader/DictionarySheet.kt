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
import com.hintreader.dict.RunStyle
import kotlinx.coroutines.launch

/**
 * The dictionary articles for a pressed word, over the page like a footnote (M3): opens at half
 * height at most, a long article can be swiped up and scrolled; swipe down, tap outside or Back
 * (always, also when expanded) closes it. Renders only [LookupResult]: which dictionary and normaliser produced it is not
 * known here. Debuggable builds (HintReader Dev) add "Lookup details": the forms tried.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DictionarySheet(
    result: LookupResult,
    fontId: String?,
    onClose: () -> Unit,
    /** The sheet's top in the window, px, whenever it moves (B-41: the page moves up). */
    onSheetTop: (Float) -> Unit = {},
) {
    val context = LocalContext.current
    val debuggable = remember(context) { context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 }
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.PartiallyExpanded, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val sheetTop by rememberUpdatedState(onSheetTop)
    LaunchedEffect(sheetState) {
        snapshotFlow { runCatching { sheetState.requireOffset() }.getOrNull() }.collect { it?.let(sheetTop) }
    }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
        // Back closes the sheet. The sheet's own Back goes from Expanded to half height first,
        // which is invisible when the article fits at half height (it becomes "Expanded" when
        // its content grows): Back then seemed to do nothing.
        BackHandler { scope.launch { sheetState.hide() }.invokeOnCompletion { onClose() } }
        val family = rememberFontFamily(fontId ?: FontIds.DEFAULT)
        val secondary = LocalContentColor.current.copy(alpha = 0.65f)
        Column(
            Modifier
                .testTag(DICTIONARY_TAG)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp)
                .padding(bottom = 32.dp),
        ) {
            if (!result.found) {
                Headword(result.word, family)
                Text(stringResource(R.string.dictionary_not_found), color = secondary, fontSize = 16.sp)
            }
            for (entry in result.entries) {
                Headword(entry.headword, family)
                entry.via?.let { Text(it, color = secondary, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 4.dp)) }
                for (paragraph in entry.article.paragraphs) {
                    Text(
                        paragraph.annotated(secondary),
                        fontFamily = family,
                        fontSize = 18.sp,
                        lineHeight = 1.4.em,
                        modifier = Modifier.padding(start = (paragraph.indent * 20).dp, bottom = 4.dp),
                    )
                }
            }
            val sources = result.entries.map { it.source }.distinct()
            if (sources.isNotEmpty()) {
                Text(sources.joinToString(" · "), color = secondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 16.dp))
            }
            if (debuggable) LookupDetails(result, secondary)
        }
    }
}

@Composable
private fun Headword(text: String, family: FontFamily) {
    Text(text, fontFamily = family, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

/** Debug only: every form the normaliser proposed, its rule and whether it had an article. */
@Composable
private fun LookupDetails(result: LookupResult, color: Color) {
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
