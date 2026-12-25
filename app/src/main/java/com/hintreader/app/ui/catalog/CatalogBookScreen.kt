package com.hintreader.app.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hintreader.app.R
import com.hintreader.app.catalog.DownloadState
import com.hintreader.app.library.Genre
import com.hintreader.app.library.fileSizeText
import com.hintreader.app.library.genresOf
import com.hintreader.app.ui.library.LibraryTheme
import com.hintreader.app.ui.library.SideMargin
import com.hintreader.catalog.CatalogAuthor
import com.hintreader.catalog.CatalogDetails
import com.hintreader.catalog.ReadingLevel

/** A book of the catalog: what it is, how hard to read, how large; downloads it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogBookScreen(
    bookId: Int,
    onBack: () -> Unit,
    onRead: (Long) -> Unit,
    onAuthor: (Int, String) -> Unit,
    viewModel: CatalogBookViewModel = viewModel(key = "catalog-$bookId", factory = CatalogBookViewModel.factory(bookId)),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LibraryTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
                    },
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                val error = state.error
                when {
                    state.details != null -> CatalogBookContent(
                        state, onRead, onAuthor, viewModel::download, viewModel::cancel, Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                    )
                    error != null -> Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ErrorWithRetry(error, viewModel::load)
                    }
                    else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                }
            }
        }
    }
}

@Composable
internal fun CatalogBookContent(
    state: CatalogBookState,
    onRead: (Long) -> Unit,
    onAuthor: (Int, String) -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val book = state.details ?: return
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = SideMargin)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CatalogCover(book.id, book.title, book.authors.joinToString(", ") { it.name }, 128.dp)
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(book.title, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 25.sp, lineHeight = 30.sp)
                for (author in book.authors) AuthorLink(author, onAuthor)
            }
        }
        Spacer(Modifier.height(22.dp))
        Facts(book)
        Spacer(Modifier.height(22.dp))
        DownloadArea(state, book, onRead, onDownload, onCancel)
        book.summary?.let {
            Spacer(Modifier.height(20.dp))
            Text(it, style = MaterialTheme.typography.bodyLarge)
        }
        val genres = genresOf(book.categories.ifEmpty { book.subjects }) - Genre.Other
        if (genres.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (genre in genres) {
                    Text(
                        genre.title, fontSize = 14.sp,
                        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
        Text(
            stringResource(R.string.catalog_source), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 20.dp),
        )
    }
}

@Composable
private fun AuthorLink(author: CatalogAuthor, onAuthor: (Int, String) -> Unit) {
    val id = author.id
    Text(
        author.name, fontSize = 16.sp,
        textDecoration = if (id != null) TextDecoration.Underline else null,
        modifier = Modifier
            .then(if (id != null) Modifier.clickable(role = Role.Button) { onAuthor(id, author.name) } else Modifier)
            .heightIn(min = 40.dp)
            .padding(vertical = 9.dp),
    )
}

@Composable
private fun Facts(book: CatalogDetails) {
    val facts = listOfNotNull(
        book.readingLevel?.let { levelName(it) to gradeText(it) },
        stringResource(R.string.catalog_english) to stringResource(R.string.catalog_language),
        book.epub?.takeIf { it.size > 0 }?.let {
            fileSizeText(it.size) to stringResource(if (it.url.endsWith(".noimages")) R.string.catalog_without_pictures else R.string.catalog_with_pictures)
        },
    )
    HorizontalDivider()
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for ((value, label) in facts) {
            Column(Modifier.weight(1f)) {
                Text(value, fontFamily = FontFamily.Serif, fontSize = 17.sp)
                Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    HorizontalDivider()
}

/** "Easy to read" → "Easy", "Neither easy nor difficult to read" → "Medium". */
internal fun levelName(level: ReadingLevel): String =
    if (level.text.startsWith("Neither")) "Medium" else level.text.removeSuffix(" to read").ifEmpty { level.score.toString() }

@Composable
private fun gradeText(level: ReadingLevel): String = when {
    level.grade.isEmpty() -> stringResource(R.string.catalog_reading_level)
    level.grade.endsWith("grade") -> stringResource(R.string.catalog_grade_level, level.grade)
    else -> level.grade
}

@Composable
private fun DownloadArea(state: CatalogBookState, book: CatalogDetails, onRead: (Long) -> Unit, onDownload: () -> Unit, onCancel: () -> Unit) {
    val wide = Modifier.fillMaxWidth().height(52.dp)
    val download = state.download
    val libraryId = state.libraryId
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when {
            download is DownloadState.Running -> {
                val done = download.total > 0 && download.bytes >= download.total
                if (download.total > 0 && !done) {
                    LinearProgressIndicator(progress = { download.bytes.toFloat() / download.total }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                Hint(
                    when {
                        done -> stringResource(R.string.catalog_adding)
                        download.total > 0 -> stringResource(R.string.catalog_downloading, fileSizeText(download.bytes), fileSizeText(download.total))
                        else -> fileSizeText(download.bytes)
                    },
                )
                OutlinedButton(onClick = onCancel, modifier = wide) { Text(stringResource(R.string.cancel), fontSize = 16.sp) }
            }
            libraryId != null -> {
                Button(onClick = { onRead(libraryId) }, modifier = wide) { Text(stringResource(R.string.read), fontSize = 16.sp) }
                Hint(stringResource(R.string.search_books))
            }
            download is DownloadState.Failed -> {
                Text(errorText(download.error), textAlign = TextAlign.Center)
                Button(onClick = onDownload, modifier = wide) { Text(stringResource(R.string.try_again), fontSize = 16.sp) }
            }
            book.epub == null -> Text(stringResource(R.string.catalog_no_epub), textAlign = TextAlign.Center)
            else -> {
                Button(onClick = onDownload, modifier = wide) { Text(stringResource(R.string.catalog_download), fontSize = 16.sp) }
                Hint(stringResource(R.string.catalog_download_hint))
            }
        }
    }
}

@Composable
private fun Hint(text: String) = Text(text, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
