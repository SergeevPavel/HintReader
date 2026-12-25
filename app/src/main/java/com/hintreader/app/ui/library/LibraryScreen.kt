package com.hintreader.app.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberUpdatedState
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
                            if (!books.isNullOrEmpty()) {
                                IconButton(onClick = pickFile) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_book)) }
                            }
                            IconButton(onClick = onSettings) {
                                Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title))
                            }
                        },
                    )
                    if (importing > 0) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            },
        ) { padding ->
            val list = books ?: return@Scaffold // still loading
            if (list.isEmpty()) {
                EmptyLibrary(onOpenFile = pickFile, Modifier.padding(padding))
            } else {
                BookGrid(list, BookActions(open = { onOpenBook(it.id) }, details = { onDetails(it.id) }, delete = { toDelete = it }), padding)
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
