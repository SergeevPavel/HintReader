package com.hintreader.app.ui.library

import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

enum class ShelfKind { Author, Genre }

/** All books of one author or genre. */
@Composable
fun ShelfScreen(
    kind: ShelfKind,
    shelfKey: String,
    onBack: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onDetails: (Long) -> Unit,
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shelves = state?.let { if (kind == ShelfKind.Author) it.authors else it.genres }
    val shelf = shelves?.firstOrNull { it.key == shelfKey }
    // The last book was deleted here: nothing left to show.
    LaunchedEffect(shelves != null && shelf == null) { if (shelves != null && shelf == null) onBack() }

    Scaffold(topBar = { BackBar(shelf?.let { shelfName(it) }.orEmpty(), onBack) }) { padding ->
        if (shelf != null) {
            WithBookActions(viewModel, onOpenBook, onDetails) { actions ->
                RowsGrid(padding) { isWide -> items(shelf.books, key = { it.id }) { book -> BookRow(book, actions, isWide) } }
            }
        }
    }
}
