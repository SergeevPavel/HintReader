package com.hintreader.app.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onSearch: () -> Unit = {},
    onShelf: (ShelfKind, String) -> Unit = { _, _ -> },
    onFindBooks: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    openFileRequest: Uri? = null,
    onOpenFileHandled: () -> Unit = {},
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val resources = LocalResources.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(LibraryTab.Books) }
    val scroll = LibraryTab.entries.associateWith { rememberLazyGridState() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.import(uri)
    }
    val pickFile = { picker.launch(arrayOf("*/*")) }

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

    LibraryTheme {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = bottomBar,
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                stringResource(R.string.library_title), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 26.sp,
                                modifier = Modifier.padding(start = 4.dp), // level with the covers
                            )
                        },
                        actions = {
                            if (!state?.recent.isNullOrEmpty()) {
                                IconButton(onClick = onSearch) { Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search)) }
                                IconButton(onClick = pickFile) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_book)) }
                            }
                            IconButton(onClick = onSettings) {
                                Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title))
                            }
                        },
                    )
                    if (!state?.recent.isNullOrEmpty()) PageTabs(LibraryTab.entries.map { stringResource(it.title) }, tab.ordinal, onSelect = { tab = LibraryTab.entries[it] })
                    if (importing > 0) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            },
        ) { padding ->
            val library = state ?: return@Scaffold // still loading
            if (library.recent.isEmpty()) {
                EmptyLibrary(onFindBooks, onOpenFile = pickFile, Modifier.padding(padding))
                return@Scaffold
            }
            WithBookActions(viewModel, onOpenBook, onDetails) { actions ->
                when (tab) {
                    LibraryTab.Books -> BooksView(library, actions, viewModel::sort, viewModel::showAsList, padding, scroll.getValue(tab))
                    LibraryTab.Authors ->
                        ShelvesView(library.authors, actions, { onShelf(ShelfKind.Author, it.key) }, padding, scroll.getValue(tab))
                    LibraryTab.Genres ->
                        ShelvesView(library.genres, actions, { onShelf(ShelfKind.Genre, it.key) }, padding, scroll.getValue(tab))
                }
            }
        }
    }
}

internal enum class LibraryTab(@param:StringRes val title: Int) {
    Books(R.string.tab_books), Authors(R.string.tab_authors), Genres(R.string.tab_genres)
}

/** The three views of the library or of the catalog. */
@Composable
internal fun PageTabs(titles: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    SecondaryTabRow(
        selectedTabIndex = selected,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        indicator = { TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(selected), color = MaterialTheme.colorScheme.secondary) },
    ) {
        titles.forEachIndexed { index, title ->
            Tab(
                selected = index == selected,
                onClick = { onSelect(index) },
                text = { Text(title, fontSize = 15.sp) },
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** What [content] can do with a book; deleting asks first. */
@Composable
internal fun WithBookActions(
    viewModel: LibraryViewModel,
    onOpenBook: (Long) -> Unit,
    onDetails: (Long) -> Unit,
    content: @Composable (BookActions) -> Unit,
) {
    var toDelete by remember { mutableStateOf<BookEntity?>(null) }
    content(BookActions(open = { onOpenBook(it.id) }, details = { onDetails(it.id) }, delete = { toDelete = it }))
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
