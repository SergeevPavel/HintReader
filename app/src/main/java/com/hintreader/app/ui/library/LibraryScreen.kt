package com.hintreader.app.ui.library

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.rememberUpdatedState
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hintreader.app.R
import com.hintreader.app.data.BookEntity
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onOpenBook: (Long) -> Unit,
    onSettings: () -> Unit,
    onDetails: (Long) -> Unit = {},
    openFileRequest: Uri? = null,
    onOpenFileHandled: () -> Unit = {},
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val resources = LocalResources.current
    val books by viewModel.books.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var toDelete by remember { mutableStateOf<BookEntity?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.import(uri)
    }

    LaunchedEffect(openFileRequest) {
        if (openFileRequest != null) {
            viewModel.open(openFileRequest)
            onOpenFileHandled()
        }
    }
    val openBook by rememberUpdatedState(onOpenBook)
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            val text = when (message) {
                is LibraryMessage.NotABook -> resources.getString(R.string.error_not_a_book, message.fileName)
                is LibraryMessage.Protected -> resources.getString(R.string.error_protected, message.fileName)
                is LibraryMessage.AlreadyInLibrary -> resources.getString(R.string.already_in_library)
                is LibraryMessage.Open -> {
                    openBook(message.bookId)
                    return@collect
                }
            }
            launch { snackbar.showSnackbar(text) } // not blocking later messages (Open)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(R.string.library_title)) },
                    actions = {
                        IconButton(onClick = onSettings) {
                            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title))
                        }
                    },
                )
                if (importing > 0) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { picker.launch(arrayOf("*/*")) }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_book))
            }
        },
    ) { padding ->
        val list = books ?: return@Scaffold // still loading
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.library_empty), textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                items(list, key = { it.id }) { book ->
                    BookRow(
                        book = book,
                        onClick = { onOpenBook(book.id) },
                        onDetails = { onDetails(book.id) },
                        onDelete = { toDelete = book },
                    )
                    HorizontalDivider(Modifier.padding(start = 16.dp + CoverWidth + 16.dp))
                }
            }
        }
    }

    toDelete?.let { book ->
        DeleteBookDialog(
            title = book.title,
            onConfirm = { viewModel.delete(book); toDelete = null },
            onDismiss = { toDelete = null },
        )
    }
}

/** Confirmation before a book is deleted (library menu, details screen). */
@Composable
internal fun DeleteBookDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_book_title)) },
        text = { Text(stringResource(R.string.delete_book_message, title)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookRow(book: BookEntity, onClick: () -> Unit, onDetails: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        // Highlighted while its menu is open: near the bottom the menu opens upwards, over the
        // row above, and the highlight shows which book it is for.
        BookRowContent(book, highlighted = menu, Modifier.combinedClickable(onClick = onClick, onLongClick = { menu = true }))
        // Long-press menu (M2 T13), opening at the text, just below the row's middle.
        Box(Modifier.align(Alignment.CenterStart).padding(start = 16.dp + CoverWidth + 16.dp)) {
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.details)) }, onClick = { menu = false; onDetails() })
                DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
private fun BookRowContent(book: BookEntity, highlighted: Boolean, modifier: Modifier) {
    ListItem(
        modifier = modifier,
        colors = if (highlighted) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceVariant) else ListItemDefaults.colors(),
        leadingContent = { BookCover(book.coverPath) },
        supportingContent = {
            Column {
                if (book.authors.isNotEmpty()) {
                    Text(book.authors, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                book.seriesName?.let { series ->
                    val text = book.seriesNumber?.let { stringResource(R.string.series_format, series, it) } ?: series
                    Text(
                        text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                book.readingProgress?.let { ReadingProgress(it) }
            }
        },
    ) {
        Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * How far a book has been read (M2 T11): a thin bar and a percentage, "Finished" once the last
 * page of the main text was shown. Books never read have no progress (null) and show nothing.
 */
@Composable
internal fun ReadingProgress(progress: Float, modifier: Modifier = Modifier) {
    val finished = progress >= 1f
    Row(modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.width(ProgressBarWidth),
            drawStopIndicator = {},
        )
        Spacer(Modifier.width(12.dp))
        Text(
            // Rounded down: 99.6 % is not "100 %" until the book is finished.
            if (finished) stringResource(R.string.reading_finished) else stringResource(R.string.reading_progress, (progress * 100).toInt()),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

private val ProgressBarWidth = 120.dp
