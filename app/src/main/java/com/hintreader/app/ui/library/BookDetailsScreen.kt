package com.hintreader.app.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hintreader.app.HintReaderApplication
import com.hintreader.app.R
import com.hintreader.app.data.BookEntity
import com.hintreader.app.library.BookDetails
import com.hintreader.app.library.LibraryRepository
import com.hintreader.app.library.fileSizeText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

sealed interface DetailsState {
    data object Loading : DetailsState
    /** Not in the library (deleted). */
    data object Missing : DetailsState
    /** [details] is null while the file is being read, or if it cannot be read. */
    data class Ready(val book: BookEntity, val details: BookDetails?) : DetailsState
}

/** Book details (M2 T13): the library row (live: progress, deletion) + the file's description. */
class BookDetailsViewModel(private val bookId: Long, private val repository: LibraryRepository) : ViewModel() {

    private val details = MutableStateFlow<BookDetails?>(null)

    val state: StateFlow<DetailsState> = repository.books
        .map { books -> books.firstOrNull { it.id == bookId } }
        .combine(details) { book, details -> if (book == null) DetailsState.Missing else DetailsState.Ready(book, details) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailsState.Loading)

    init {
        viewModelScope.launch {
            repository.getBook(bookId)?.let { details.value = repository.details(it) }
        }
    }

    fun delete() {
        val book = (state.value as? DetailsState.Ready)?.book ?: return
        viewModelScope.launch { repository.delete(book) }
    }

    companion object {
        fun factory(bookId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HintReaderApplication
                BookDetailsViewModel(bookId, app.container.library)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailsScreen(
    bookId: Long,
    onBack: () -> Unit,
    onRead: (Long) -> Unit,
    viewModel: BookDetailsViewModel = viewModel(key = "details-$bookId", factory = BookDetailsViewModel.factory(bookId)),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    // Deleted (here or elsewhere): nothing left to show.
    LaunchedEffect(state) { if (state is DetailsState.Missing) onBack() }

    LibraryTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.book_details_title)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                )
            },
        ) { padding ->
            val ready = state as? DetailsState.Ready ?: return@Scaffold
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                DetailsContent(
                    book = ready.book,
                    details = ready.details,
                    onRead = { onRead(ready.book.id) },
                    onDelete = { confirmDelete = true },
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                )
            }
            if (confirmDelete) {
                DeleteBookDialog(
                    title = ready.book.title,
                    onConfirm = { confirmDelete = false; viewModel.delete() },
                    onDismiss = { confirmDelete = false },
                )
            }
        }
    }
}

@Composable
private fun DetailsContent(book: BookEntity, details: BookDetails?, onRead: () -> Unit, onDelete: () -> Unit, modifier: Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row {
            BookCover(book, DetailsCoverWidth)
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Text(book.title, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif)
                if (book.authors.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(book.authors, style = MaterialTheme.typography.titleMedium)
                }
                book.seriesName?.let { series ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        book.seriesNumber?.let { stringResource(R.string.series_format, series, it) } ?: series,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                book.readingProgress?.let {
                    Spacer(Modifier.height(6.dp))
                    ReadingProgress(it, Modifier.width(180.dp))
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onRead) { Text(stringResource(R.string.read)) }
            OutlinedButton(onClick = onDelete) { Text(stringResource(R.string.delete)) }
        }
        details?.annotation?.takeIf { it.isNotEmpty() }?.let { paragraphs ->
            Spacer(Modifier.height(24.dp))
            for (paragraph in paragraphs) {
                Text(paragraph, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        details?.let { d ->
            if (d.genres.isNotEmpty()) {
                InfoRow(stringResource(if (d.genres.size == 1) R.string.details_genre else R.string.details_genres), d.genres.joinToString(", "))
            }
            d.language?.let { InfoRow(stringResource(R.string.details_language), it) }
            if (d.translators.isNotEmpty()) {
                InfoRow(
                    stringResource(if (d.translators.size == 1) R.string.details_translator else R.string.details_translators),
                    d.translators.joinToString(", "),
                )
            }
            d.publisher?.let { InfoRow(stringResource(R.string.details_publisher), it) }
            d.year?.let { InfoRow(stringResource(R.string.details_year), it) }
        }
        InfoRow(stringResource(R.string.details_file_size), fileSizeText(book.fileSize))
        // English UI (M2 decision): dates in English too, whatever the device language.
        InfoRow(stringResource(R.string.details_added), DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.ENGLISH).format(Date(book.addedAt)))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(InfoLabelWidth),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

private val DetailsCoverWidth = 128.dp
private val InfoLabelWidth = 112.dp
