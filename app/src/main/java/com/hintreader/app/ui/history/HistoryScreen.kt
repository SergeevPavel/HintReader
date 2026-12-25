package com.hintreader.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hintreader.ai.AiResult
import com.hintreader.app.ai.ExplainState
import com.hintreader.app.ai.Explainer
import com.hintreader.app.ai.Explanation
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import com.hintreader.app.HintReaderApplication
import com.hintreader.app.R
import com.hintreader.app.data.LookupDao
import com.hintreader.app.data.LookupEntity
import com.hintreader.app.ui.reader.DictionarySheet
import com.hintreader.dict.LookupResult
import com.hintreader.dict.SentenceContext
import com.hintreader.dict.WordLookup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A history row opened again: the row and its word looked up anew. */
data class OpenedLookup(val entry: LookupEntity, val result: LookupResult)

class HistoryViewModel(
    private val dao: LookupDao,
    private val wordLookup: WordLookup,
    private val explainer: Explainer? = null,
) : ViewModel() {
    /** Newest first; null while loading. */
    val entries: StateFlow<List<LookupEntity>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _opened = MutableStateFlow<OpenedLookup?>(null)
    val opened: StateFlow<OpenedLookup?> = _opened.asStateFlow()

    private val _explain = MutableStateFlow<ExplainState>(ExplainState.Ready)
    private var explainJob: Job? = null

    /** "Translate" for the opened row: its saved answer, else the button; null without an AI server. */
    val explain: StateFlow<ExplainState?> =
        (explainer?.available ?: flowOf(false))
            .combine(_explain) { available, state -> if (available || state is ExplainState.Answered) state else null }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Shows the article of [entry]'s word (the dictionary may have changed since). */
    fun open(entry: LookupEntity) {
        explainJob?.cancel()
        _explain.value = entry.aiAnswer?.let { ExplainState.Answered(Explanation(it, entry.aiModel.orEmpty())) } ?: ExplainState.Ready
        viewModelScope.launch {
            _opened.value = OpenedLookup(entry, withContext(Dispatchers.IO) { wordLookup.lookup(entry.word) })
        }
    }

    /** Explains the opened row's word in its sentence and saves the answer to the row. */
    fun explainOpened() {
        val explainer = explainer ?: return
        val entry = _opened.value?.entry ?: return
        explainJob?.cancel()
        _explain.value = ExplainState.Loading
        explainJob = viewModelScope.launch {
            val context = SentenceContext(entry.sentence, entry.wordStart, entry.wordEnd)
            when (val result = explainer.explain(context, entry.bookTitle, entry.bookAuthors)) {
                is AiResult.Success -> {
                    _explain.value = ExplainState.Answered(result.value)
                    withContext(NonCancellable + Dispatchers.IO) { dao.saveAiAnswer(entry.id, result.value.text, result.value.model) }
                }
                is AiResult.Failure -> _explain.value = ExplainState.Failed(result.error)
            }
        }
    }

    fun close() {
        explainJob?.cancel()
        _opened.value = null
    }

    fun delete(entry: LookupEntity) = io { dao.delete(entry.id) }

    /** Undo of [delete]: the same row, same id. */
    fun restore(entry: LookupEntity) = io { dao.insert(entry) }

    fun deleteAll() = io { dao.deleteAll() }

    private fun io(block: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) { block() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HintReaderApplication
                HistoryViewModel(app.container.database.lookups(), app.container.wordLookup, app.container.explainer)
            }
        }
    }
}

/** Settings → Lookup history (B-42): every word looked up, with its sentence and book. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onBack: () -> Unit, viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory)) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val opened by viewModel.opened.collectAsStateWithLifecycle()
    val explain by viewModel.explain.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var confirmDeleteAll by rememberSaveable { mutableStateOf(false) }
    val deletedMessage = stringResource(R.string.history_deleted)
    val undo = stringResource(R.string.undo)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (!entries.isNullOrEmpty()) {
                        IconButton(onClick = { confirmDeleteAll = true }, modifier = Modifier.testTag("historyDeleteAll")) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = stringResource(R.string.history_delete_all))
                        }
                    }
                },
            )
        },
        // Lifted clear of the bottom gesture area: on the tablet taps in the screen's bottom
        // ~80 px go to the system (not reported as an inset), so "Undo" was half dead there.
        snackbarHost = { SnackbarHost(snackbar, Modifier.navigationBarsPadding().padding(bottom = 48.dp)) },
    ) { padding ->
        val list = entries ?: return@Scaffold
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.history_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding).testTag("historyList")) {
            items(list, key = { it.id }) { entry ->
                val state = rememberSwipeToDismissBoxState()
                SwipeToDismissBox(
                    state = state,
                    backgroundContent = { DeleteBackground() },
                    onDismiss = {
                        viewModel.delete(entry)
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            val result = snackbar.showSnackbar(deletedMessage.format(entry.word), undo, duration = SnackbarDuration.Long)
                            if (result == SnackbarResult.ActionPerformed) viewModel.restore(entry)
                        }
                    },
                ) {
                    HistoryRow(entry, onClick = { viewModel.open(entry) })
                }
                HorizontalDivider()
            }
        }
    }
    if (confirmDeleteAll) {
        val count = entries?.size ?: 0
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text(stringResource(R.string.history_delete_all_title)) },
            text = { Text(pluralStringResource(R.plurals.history_delete_all_message, count, count)) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteAll(); confirmDeleteAll = false }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    opened?.let {
        DictionarySheet(
            it.result,
            fontId = null,
            onClose = viewModel::close,
            sentence = SentenceContext(it.entry.sentence, it.entry.wordStart, it.entry.wordEnd),
            explain = explain,
            onExplain = viewModel::explainOpened,
        )
    }
}

@Composable
private fun DeleteBackground() {
    Row(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End,
    ) {
        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
    }
}

@Composable
private fun HistoryRow(entry: LookupEntity, onClick: () -> Unit) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(entry.headwordList.firstOrNull() ?: entry.word) }
                append(" · ")
                // The dictionary's translation, else the first line of the AI's answer.
                withStyle(SpanStyle(color = secondary)) { append(entry.translation ?: entry.aiAnswer?.lineSequence()?.firstOrNull() ?: "—") }
            },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            markedSentence(entry, MaterialTheme.colorScheme.primaryContainer),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp).widthIn(max = 720.dp),
        )
        Text(
            listOf(entry.bookTitle, entry.bookAuthors, formatTime(entry.lookedUpAt)).filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** The sentence with the looked-up word bold on a tint (the page highlight's role). */
private fun markedSentence(entry: LookupEntity, mark: androidx.compose.ui.graphics.Color): AnnotatedString = buildAnnotatedString {
    val start = entry.wordStart.coerceIn(0, entry.sentence.length)
    val end = entry.wordEnd.coerceIn(start, entry.sentence.length)
    append(entry.sentence.substring(0, start))
    withStyle(SpanStyle(fontWeight = FontWeight.Bold, background = mark)) { append(entry.sentence.substring(start, end)) }
    append(entry.sentence.substring(end))
}

/** "14:02" today, "28 Nov" this year, "28 Nov 2025" before (the UI is English throughout). */
internal fun formatTime(millis: Long, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): String {
    val time = Instant.ofEpochMilli(millis).atZone(zone)
    val pattern = when {
        time.toLocalDate() == today -> "HH:mm"
        time.year == today.year -> "d MMM"
        else -> "d MMM yyyy"
    }
    return time.format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
}
