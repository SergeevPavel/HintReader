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

/** Every book of the library, behind the few on its first page. */
@Composable
fun AllBooksScreen(
    onBack: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onDetails: (Long) -> Unit,
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The last book was deleted here: nothing left to show.
    LaunchedEffect(state?.books?.isEmpty()) { if (state?.books?.isEmpty() == true) onBack() }
    Scaffold(topBar = { BackBar(stringResource(R.string.all_books), onBack) }) { padding ->
        val library = state ?: return@Scaffold // still loading
        WithBookActions(viewModel, onOpenBook, onDetails) { actions -> AllBooks(library, actions, viewModel::sort, padding) }
    }
}

/** The top bar of a list opened from another one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title, fontFamily = FontFamily.Serif, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
        },
    )
}
