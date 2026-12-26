package com.hintreader.app.ui.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hintreader.app.HintReaderApplication
import com.hintreader.app.R
import com.hintreader.app.catalog.CatalogEntry
import com.hintreader.app.ui.library.BookRowLayout
import com.hintreader.app.ui.library.Cover
import com.hintreader.app.ui.library.Label
import com.hintreader.app.ui.library.NameRow
import com.hintreader.app.ui.library.RowsGrid
import com.hintreader.app.ui.library.wideItem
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
    RowsGrid(contentPadding, gridState) { isWide ->
        items(state.books, key = { it.id }) { book -> CatalogRow(book, book.id in downloaded, isWide, onClick = { onBook(book.id) }) }
        // Another key once there are books: the list holds on to the item at its top, and would
        // follow the first progress sign to the end (and so ask for the next part).
        wideItem(if (state.books.isEmpty()) "start" else "end") {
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
    RowsGrid(contentPadding, gridState) {
        for ((heading, entries) in groups) {
            wideItem(heading) { Label(heading) }
            items(entries, key = { "$heading ${it.id}" }) { entry -> NameRow(entry.name, onClick = { onEntry(entry) }) }
        }
    }
}

@Composable
private fun CatalogRow(book: CatalogBook, inLibrary: Boolean, isWide: Boolean, onClick: () -> Unit) {
    BookRowLayout(
        book.title,
        listOfNotNull(book.authors.ifEmpty { null }),
        isWide,
        Modifier.clickable(role = Role.Button, onClick = onClick),
        cover = { width -> CatalogCover(book.id, book.title, book.authors, width) },
    ) {
        if (inLibrary) {
            Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.catalog_in_library), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
