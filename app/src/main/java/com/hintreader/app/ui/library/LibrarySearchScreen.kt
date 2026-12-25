package com.hintreader.app.ui.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hintreader.app.R
import com.hintreader.app.library.LibraryMatches
import com.hintreader.app.library.search

/** Search in the library by title, author or series, while typing. */
@Composable
fun LibrarySearchScreen(
    onBack: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onDetails: (Long) -> Unit,
    onAuthor: (String) -> Unit,
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(state, query) { search(state?.recent.orEmpty(), query) }
    LibraryTheme {
        Scaffold(topBar = { SearchField(query, onQuery = { query = it }, onBack) }) { padding ->
            if (state == null) return@Scaffold // still loading: nothing can be said about matches
            WithBookActions(viewModel, onOpenBook, onDetails) { actions -> SearchResults(query, matches, actions, onAuthor, padding) }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, onBack: () -> Unit) {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // The keyboard opens with the screen, but not again on the way back from a book.
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) focus.requestFocus()
        opened = true
    }
    Row(
        Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 4.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
        TextField(
            value = query,
            onValueChange = onQuery,
            placeholder = { Text(stringResource(R.string.search_hint)) },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQuery(""); focus.requestFocus() }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.search_clear))
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
    }
}

@Composable
internal fun SearchResults(query: String, matches: LibraryMatches, actions: BookActions, onAuthor: (String) -> Unit, contentPadding: PaddingValues) {
    if (query.isBlank()) return
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().imePadding()) {
        if (matches.isEmpty) {
            item { Label(stringResource(R.string.search_nothing, query.trim())) }
        }
        if (matches.books.isNotEmpty()) {
            item { Label(stringResource(R.string.search_books)) }
            items(matches.books, key = { it.id }) { book -> Row(Modifier.padding(horizontal = 20.dp)) { BookRow(book, actions) } }
        }
        if (matches.authors.isNotEmpty()) {
            item { Label(stringResource(R.string.tab_authors)) }
            items(matches.authors, key = { "author ${it.key}" }) { ShelfTitle(it, onClick = { onAuthor(it.key) }, Modifier.padding(horizontal = 12.dp)) }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp))
}
