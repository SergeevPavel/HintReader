package com.bookreader.app.ui.library

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.bookreader.app.R
import com.bookreader.fb2.BinaryPolicy
import com.bookreader.fb2.Fb2ParseOptions
import com.bookreader.fb2.PullFb2Parser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** SCAFFOLD: in-memory library entry; replaced by the Room entity in T2. */
private data class PickedBook(val uri: Uri, val title: String, val authors: String)

/** Parses the book description; returns null (and logs) if the file is not a valid FB2. */
private fun readBookInfo(context: android.content.Context, uri: Uri): PickedBook? {
    val fileName = displayName(context, uri)
    return try {
        val book = context.contentResolver.openInputStream(uri)!!.use {
            PullFb2Parser().parse(it, Fb2ParseOptions(readBodies = false, binaries = BinaryPolicy.None))
        }
        PickedBook(
            uri = uri,
            title = book.description.title.ifBlank { fileName },
            authors = book.description.authors.joinToString(", ") { it.displayName },
        )
    } catch (e: Exception) {
        android.util.Log.w("Library", "Cannot parse $uri", e)
        null
    }
}

/** User-visible file name of a SAF document (falls back to the last URI segment). */
private fun displayName(context: android.content.Context, uri: Uri): String =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        ?: uri.lastPathSegment.orEmpty().substringAfterLast('/')

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(onOpenBook: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picked = remember { mutableStateListOf<PickedBook>() }
    val snackbar = remember { SnackbarHostState() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            if (picked.any { it.uri == uri }) {
                snackbar.showSnackbar(context.getString(R.string.already_in_library))
                return@launch
            }
            val book = withContext(Dispatchers.IO) { readBookInfo(context, uri) }
            if (book != null) {
                picked += book
            } else {
                val name = withContext(Dispatchers.IO) { displayName(context, uri) }
                snackbar.showSnackbar(context.getString(R.string.error_not_fb2, name))
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { TopAppBar(title = { Text(stringResource(R.string.library_title)) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { picker.launch(arrayOf("*/*")) }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_book))
            }
        },
    ) { padding ->
        if (picked.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.library_empty), textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(Modifier.padding(padding)) {
                items(picked.withIndex().toList()) { (index, book) ->
                    ListItem(
                        headlineContent = { Text(book.title) },
                        supportingContent = { Text(book.authors) },
                        modifier = Modifier.clickable { onOpenBook(index.toLong()) },
                    )
                }
            }
        }
    }
}
