package com.hintreader.app.ui.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hintreader.app.HintReaderApplication
import com.hintreader.app.R
import com.hintreader.app.catalog.CatalogEntry
import com.hintreader.app.ui.library.Cover
import com.hintreader.app.ui.library.Label
import com.hintreader.app.ui.library.SideMargin
import com.hintreader.app.ui.library.sidePadding
import com.hintreader.catalog.CatalogBook
import com.hintreader.catalog.CatalogError
import kotlinx.coroutines.flow.first

/** Books of the catalog; more are loaded when the end comes in sight. On a wide screen in two columns. */
@Composable
internal fun CatalogBooks(
    state: CatalogListState,
    downloaded: Set<Int>,
    /** Shown when there are no books at all. */
    emptyText: String,
    onBook: (Int) -> Unit,
    onMore: () -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    if (state.hasMore && !state.loading && state.error == null) {
        val more by rememberUpdatedState(onMore)
        LaunchedEffect(state.books.size) {
            // By the layout, not by an effect in the last row: that one is composed once more with
            // the new books before it goes out of sight, and would ask for the next part at once.
            snapshotFlow { gridState.layoutInfo }.first { it.totalItemsCount == state.books.size + 1 && it.visibleItemsInfo.lastOrNull()?.index == state.books.size }
            more()
        }
    }
    CatalogGrid(contentPadding, gridState) {
        items(state.books, key = { it.id }) { book -> CatalogRow(book, book.id in downloaded, onClick = { onBook(book.id) }) }
        // Another key once there are books: the list holds on to the item at its top, and would
        // follow the first progress sign to the end (and so ask for the next part).
        item(key = if (state.books.isEmpty()) "start" else "end", span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    state.error != null -> ErrorWithRetry(state.error, onRetry)
                    state.loading -> CircularProgressIndicator()
                    state.books.isEmpty() -> Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Lists of the catalog under headings: heading to entries. */
@Composable
internal fun CatalogEntries(
    groups: List<Pair<String, List<CatalogEntry>>>,
    onEntry: (CatalogEntry) -> Unit,
    contentPadding: PaddingValues,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    CatalogGrid(contentPadding, gridState) {
        for ((heading, entries) in groups) {
            item(key = heading, span = { GridItemSpan(maxLineSpan) }) { Label(heading) }
            items(entries, key = { "$heading ${it.id}" }) { entry ->
                Column(Modifier.clickable(role = Role.Button) { onEntry(entry) }) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = SideMargin, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(entry.name, fontFamily = FontFamily.Serif, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(Modifier.padding(horizontal = SideMargin))
                }
            }
        }
    }
}

@Composable
private fun CatalogGrid(contentPadding: PaddingValues, gridState: LazyGridState, content: LazyGridScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().sidePadding(contentPadding)) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (maxWidth >= 600.dp) 2 else 1),
            state = gridState,
            contentPadding = PaddingValues(top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding()),
            modifier = Modifier.fillMaxSize(),
            content = content,
        )
    }
}

@Composable
private fun CatalogRow(book: CatalogBook, inLibrary: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = SideMargin, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CatalogCover(book.id, book.title, book.authors, 52.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(book.title, fontFamily = FontFamily.Serif, fontSize = 17.sp, lineHeight = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (book.authors.isNotEmpty()) {
                Text(
                    book.authors, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (inLibrary) {
            Spacer(Modifier.width(12.dp))
            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.catalog_in_library), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The cover from the site; drawn if there is none. */
@Composable
internal fun CatalogCover(bookId: Int, title: String, authors: String, width: Dp) {
    val covers = (LocalContext.current.applicationContext as HintReaderApplication).container.catalogCovers
    // null: not known yet; "": none.
    val path by produceState<String?>(null, bookId) { value = covers.path(bookId).orEmpty() }
    Cover(title, authors, path?.ifEmpty { null }, width, loading = path == null)
}

@Composable
internal fun ErrorWithRetry(error: CatalogError, onRetry: () -> Unit) {
    Text(errorText(error), textAlign = TextAlign.Center)
    OutlinedButton(onClick = onRetry, modifier = Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.try_again)) }
}

@Composable
internal fun errorText(error: CatalogError) = stringResource(
    when (error) {
        CatalogError.Network -> R.string.catalog_error_network
        CatalogError.Timeout -> R.string.catalog_error_timeout
        CatalogError.Site -> R.string.catalog_error_site
        CatalogError.BadAnswer -> R.string.catalog_error_bad_answer
        CatalogError.Storage -> R.string.catalog_error_storage
    },
)
