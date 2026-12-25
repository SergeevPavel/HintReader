package com.hintreader.app.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hintreader.app.HintReaderApplication
import com.hintreader.app.R
import com.hintreader.app.catalog.FICTION_CATEGORIES
import com.hintreader.app.catalog.OTHER_CATEGORIES
import com.hintreader.app.catalog.POPULAR_AUTHORS
import com.hintreader.app.ui.library.LibraryTheme
import com.hintreader.app.ui.library.PageTabs
import com.hintreader.app.ui.library.SearchField

/** "Find books": the free books of Project Gutenberg, by popularity, author or genre. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    onBook: (Int) -> Unit,
    onAuthor: (Int, String) -> Unit,
    onCategory: (Int, String) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    bottomBar: @Composable () -> Unit,
    viewModel: CatalogListViewModel = viewModel(key = "popular", factory = CatalogListViewModel.Factory),
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val scroll = List(3) { rememberLazyGridState() }
    val covers = (LocalContext.current.applicationContext as HintReaderApplication).container.catalogCovers
    LaunchedEffect(Unit) { covers.trim() }

    LibraryTheme {
        Scaffold(
            bottomBar = bottomBar,
            topBar = {
                Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                    TopAppBar(
                        title = {
                            Text(
                                stringResource(R.string.find_books), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 26.sp,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        },
                        actions = {
                            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title)) }
                        },
                    )
                    SearchButton(onSearch)
                    PageTabs(listOf(R.string.tab_popular, R.string.tab_authors, R.string.tab_genres).map { stringResource(it) }, tab, onSelect = { tab = it })
                }
            },
        ) { padding ->
            when (tab) {
                0 -> {
                    LaunchedEffect(Unit) { viewModel.open(CatalogQuery.Popular) }
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    val downloaded by viewModel.downloaded.collectAsStateWithLifecycle()
                    CatalogBooks(state, downloaded, stringResource(R.string.catalog_empty), onBook, viewModel::loadMore, viewModel::retry, padding, scroll[0])
                }
                1 -> CatalogEntries(listOf(stringResource(R.string.catalog_popular_authors) to POPULAR_AUTHORS), { onAuthor(it.id, it.name) }, padding, scroll[1])
                else -> CatalogEntries(
                    listOf(stringResource(R.string.catalog_fiction) to FICTION_CATEGORIES, stringResource(R.string.catalog_other) to OTHER_CATEGORIES),
                    { onCategory(it.id, it.name) }, padding, scroll[2],
                )
            }
        }
    }
}

/** Looks like the search field and opens the screen with it. */
@Composable
private fun SearchButton(onClick: () -> Unit) {
    Row(
        Modifier
            .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 8.dp)
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.catalog_search_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The books of an author or of a category. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogListScreen(
    query: CatalogQuery,
    title: String,
    onBack: () -> Unit,
    onBook: (Int) -> Unit,
    viewModel: CatalogListViewModel = viewModel(factory = CatalogListViewModel.Factory),
) {
    LaunchedEffect(query) { viewModel.open(query) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val downloaded by viewModel.downloaded.collectAsStateWithLifecycle()
    LibraryTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title, fontFamily = FontFamily.Serif, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
                    },
                )
            },
        ) { padding ->
            CatalogBooks(state, downloaded, stringResource(R.string.catalog_empty), onBook, viewModel::loadMore, viewModel::retry, padding)
        }
    }
}

/** Search in the catalog. Asks the site when the reader is done typing, not for every letter. */
@Composable
fun CatalogSearchScreen(
    /** From the search in the library; may be empty. */
    initialQuery: String,
    onBack: () -> Unit,
    onBook: (Int) -> Unit,
    viewModel: CatalogListViewModel = viewModel(factory = CatalogListViewModel.Factory),
) {
    var text by rememberSaveable { mutableStateOf(initialQuery) }
    var words by rememberSaveable { mutableStateOf(initialQuery) }
    LaunchedEffect(words) { if (words.isNotBlank()) viewModel.open(CatalogQuery.Search(words)) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val downloaded by viewModel.downloaded.collectAsStateWithLifecycle()
    LibraryTheme {
        Scaffold(
            topBar = { SearchField(text, onQuery = { text = it }, stringResource(R.string.catalog_search_hint), onBack, onSearch = { words = text.trim() }) },
        ) { padding ->
            if (words.isNotBlank()) {
                CatalogBooks(state, downloaded, stringResource(R.string.catalog_nothing, words), onBook, viewModel::loadMore, viewModel::retry, padding)
            }
        }
    }
}
