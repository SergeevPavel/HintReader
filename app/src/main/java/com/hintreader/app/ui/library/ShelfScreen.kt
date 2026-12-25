package com.hintreader.app.ui.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hintreader.app.R

enum class ShelfKind { Author, Genre }

/** All books of one author or genre. */
@OptIn(ExperimentalMaterial3Api::class)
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

    LibraryTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { if (shelf != null) Text(shelfName(shelf), fontFamily = FontFamily.Serif, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
                    },
                )
            },
        ) { padding ->
            if (shelf != null) WithBookActions(viewModel, onOpenBook, onDetails) { actions -> BookGrid(shelf.books, actions, padding) }
        }
    }
}
