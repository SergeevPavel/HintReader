package com.hintreader.app.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hintreader.app.R
import com.hintreader.app.data.BookEntity
import com.hintreader.app.library.LibrarySort
import com.hintreader.app.library.Shelf

/** What can be done with a book of the library: a tap opens it, a long press offers the rest. */
internal class BookActions(val open: (BookEntity) -> Unit, val details: (BookEntity) -> Unit, val delete: (BookEntity) -> Unit)

/**
 * All books, as covers (as many in a row as fit) or a list. In the order of reading, the last
 * opened book stands on top, apart from the others; in any other order it is one of them.
 */
@Composable
internal fun BooksView(
    state: LibraryState,
    actions: BookActions,
    onSort: (LibrarySort) -> Unit,
    onShowAsList: (Boolean) -> Unit,
    contentPadding: PaddingValues,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    val current = state.books.firstOrNull()?.takeIf { state.sort == LibrarySort.Recent && it.lastOpenedAt != null }
    // The list holds on to the row at its top, which would hide a current book that appears above
    // it; another order starts from the top too. Saved: the first book is opened on another screen.
    val arrangement = "${state.sort} ${current != null}"
    var shown by rememberSaveable { mutableStateOf(arrangement) }
    LaunchedEffect(arrangement) {
        if (shown != arrangement) gridState.scrollToItem(0)
        shown = arrangement
    }
    BookGrid(
        books = if (current == null) state.books else state.books.drop(1),
        actions = actions,
        contentPadding = contentPadding,
        gridState = gridState,
        asList = state.asList,
    ) {
        // One key for whichever book it is: the list stays at the top when another is opened.
        if (current != null) item(key = "current", span = { GridItemSpan(maxLineSpan) }) { CurrentBook(current, actions) }
        if (state.recent.size > 1) {
            item(key = "sort", span = { GridItemSpan(maxLineSpan) }) { SortRow(state.sort, state.asList, onSort, onShowAsList) }
        }
    }
}

/** [books] below what [header] adds. */
@Composable
internal fun BookGrid(
    books: List<BookEntity>,
    actions: BookActions,
    contentPadding: PaddingValues,
    gridState: LazyGridState = rememberLazyGridState(),
    asList: Boolean = false,
    header: LazyGridScope.() -> Unit = {},
) {
    BoxWithConstraints(Modifier.fillMaxSize().sidePadding(contentPadding)) {
        val width = maxWidth - SideMargin * 2
        val columns = ((width + CoverGap) / (MinCoverWidth + CoverGap)).toInt().coerceAtLeast(2)
        val coverWidth = (width - CoverGap * (columns - 1)) / columns
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            contentPadding = PaddingValues(
                start = SideMargin,
                end = SideMargin,
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(CoverGap),
            modifier = Modifier.fillMaxSize(),
        ) {
            header()
            if (asList) {
                items(books, key = { it.id }, span = { GridItemSpan(maxLineSpan) }) { book -> BookRow(book, actions) }
            } else {
                items(books, key = { it.id }) { book -> BookCard(book, coverWidth, actions, Modifier.padding(bottom = 18.dp)) }
            }
        }
    }
}

/** The order of the books and a switch between covers and a list. */
@Composable
private fun SortRow(sort: LibrarySort, asList: Boolean, onSort: (LibrarySort) -> Unit, onShowAsList: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        var menu by remember { mutableStateOf(false) }
        Box {
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.DropdownList) { menu = true }.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(sortName(sort), fontSize = 15.sp)
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                for (option in LibrarySort.entries) {
                    DropdownMenuItem(
                        text = { Text(sortName(option)) },
                        trailingIcon = { if (option == sort) Icon(Icons.Default.Check, contentDescription = null) },
                        onClick = { menu = false; onSort(option) },
                        modifier = Modifier.semantics { selected = option == sort },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = { onShowAsList(!asList) }, modifier = Modifier.offset(x = 12.dp)) {
            Icon(
                if (asList) Icons.Default.GridView else Icons.AutoMirrored.Filled.List,
                contentDescription = stringResource(if (asList) R.string.show_covers else R.string.show_list),
            )
        }
    }
}

@Composable
private fun sortName(sort: LibrarySort) = stringResource(
    when (sort) {
        LibrarySort.Recent -> R.string.sort_recent
        LibrarySort.Title -> R.string.sort_title
        LibrarySort.Author -> R.string.sort_author
        LibrarySort.Series -> R.string.sort_series
    },
)

/** A shelf of covers for every author or genre; on a wide screen the shelves stand in two columns. */
@Composable
internal fun ShelvesView(
    shelves: List<Shelf>,
    actions: BookActions,
    onShelf: (Shelf) -> Unit,
    contentPadding: PaddingValues,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    BoxWithConstraints(Modifier.fillMaxSize().sidePadding(contentPadding)) {
        val wide = maxWidth >= 600.dp
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (wide) 2 else 1),
            state = gridState,
            contentPadding = PaddingValues(top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(shelves, key = { it.key }) { shelf ->
                Column(Modifier.padding(bottom = 14.dp)) {
                    ShelfTitle(shelf, onClick = { onShelf(shelf) }, Modifier.padding(horizontal = SideMargin - 8.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = SideMargin), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(shelf.books, key = { it.id }) { book -> BookCard(book, if (wide) 106.dp else 92.dp, actions) }
                    }
                }
            }
        }
    }
}

/** The sides of [contentPadding]: room for a camera or the system's buttons when the screen is turned. */
@Composable
internal fun Modifier.sidePadding(contentPadding: PaddingValues): Modifier {
    val direction = LocalLayoutDirection.current
    return padding(start = contentPadding.calculateStartPadding(direction), end = contentPadding.calculateEndPadding(direction))
}

/** Name and number of books; opens all of them. */
@Composable
internal fun ShelfTitle(shelf: Shelf, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            shelfName(shelf), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 18.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        val spoken = pluralStringResource(R.plurals.books_count, shelf.books.size, shelf.books.size)
        Text(
            "${shelf.books.size}",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { contentDescription = spoken },
        )
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun shelfName(shelf: Shelf) = shelf.title ?: stringResource(R.string.unknown_author)

/** A book in a list. */
@Composable
internal fun BookRow(book: BookEntity, actions: BookActions) {
    BookWithMenu(book, actions, Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BookCover(book, 48.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(book.title, fontFamily = FontFamily.Serif, fontSize = 17.sp, lineHeight = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val series = book.seriesName?.let { name -> book.seriesNumber?.let { stringResource(R.string.series_format, name, it) } ?: name }
                val line = listOfNotNull(book.authors.takeIf { it.isNotEmpty() }, series).joinToString(" · ")
                if (line.isNotEmpty()) {
                    Text(
                        line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            ReadingProgress(book.readingProgress, Modifier.width(92.dp), Arrangement.End)
        }
    }
}

@Composable
private fun CurrentBook(book: BookEntity, actions: BookActions) {
    Column {
        BookWithMenu(book, actions, Modifier.fillMaxWidth()) {
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BookCover(book, CurrentCoverWidth)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(if (isFinished(book)) R.string.last_read else R.string.continue_reading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(book.title, fontFamily = FontFamily.Serif, fontSize = 20.sp, lineHeight = 25.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (book.authors.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            book.authors,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ReadingProgress(book.readingProgress, Modifier.padding(top = 10.dp).widthIn(max = 420.dp).fillMaxWidth())
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 10.dp, bottom = 6.dp))
    }
}

@Composable
private fun BookCard(book: BookEntity, width: Dp, actions: BookActions, modifier: Modifier = Modifier) {
    BookWithMenu(book, actions, modifier) {
        Column(Modifier.width(width)) {
            BookCover(book, width)
            Spacer(Modifier.height(6.dp))
            // Always two lines high, so that the progress of all books in a row stands level.
            Text(book.title, fontFamily = FontFamily.Serif, fontSize = 14.sp, lineHeight = 18.sp, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            ReadingProgress(book.readingProgress, Modifier.padding(top = 4.dp).fillMaxWidth())
        }
    }
}

/** [content] opens the book on a tap and its menu (Details, Delete) on a long press. */
@Composable
private fun BookWithMenu(book: BookEntity, actions: BookActions, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        Box(
            Modifier
                .clip(RoundedCornerShape(3.dp))
                // Shows which book the open menu is for.
                .background(if (menu) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
                .combinedClickable(onClick = { actions.open(book) }, onLongClick = { menu = true }),
        ) { content() }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.details)) }, onClick = { menu = false; actions.details(book) })
            DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, onClick = { menu = false; actions.delete(book) })
        }
    }
}

private fun isFinished(book: BookEntity) = (book.readingProgress ?: 0f) >= 1f

/**
 * How far a book has been read: a thin bar and a percentage, "Finished" once the last page of the
 * main text was shown, "New" ([progress] = null) if it was never opened.
 */
@Composable
internal fun ReadingProgress(progress: Float?, modifier: Modifier = Modifier, arrangement: Arrangement.Horizontal = Arrangement.Start) {
    Row(modifier.heightIn(min = 18.dp), horizontalArrangement = arrangement, verticalAlignment = Alignment.CenterVertically) {
        val text = when {
            progress == null -> stringResource(R.string.reading_new)
            progress >= 1f -> stringResource(R.string.reading_finished)
            // Rounded down: 99.6 % is not "100 %" until the book is finished.
            else -> stringResource(R.string.reading_progress, (progress * 100).toInt())
        }
        if (progress != null && progress < 1f) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                gapSize = 0.dp,
                drawStopIndicator = {},
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** A library without books: what to do first. */
@Composable
internal fun EmptyLibrary(onFindBooks: () -> Unit, onOpenFile: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(32.dp).widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            EmptyShelf()
            Spacer(Modifier.height(28.dp))
            Text(
                stringResource(R.string.library_empty),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Medium,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.library_empty_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Button(onClick = onFindBooks, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.find_free_book), fontSize = 16.sp) }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onOpenFile, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.open_file), fontSize = 16.sp) }
        }
    }
}

/** A shelf with the outlines of the books to come. */
@Composable
private fun EmptyShelf() {
    val color = MaterialTheme.colorScheme.secondary
    val shelf = remember { PathParser().parsePathString("M8 100h152").toPath() }
    val books = remember { PathParser().parsePathString("M36 100V36h20v64M62 100V24h24v76M92 100V42h18v58M116 100l-1-1 14-60 18 4-13 57").toPath() }
    Canvas(Modifier.size(168.dp, 112.dp)) {
        scale(size.width / 168f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(shelf, color, style = Stroke(2.5f, cap = StrokeCap.Round))
            drawPath(books, color, style = Stroke(2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f))))
        }
    }
}

internal val SideMargin = 20.dp
private val CoverGap = 16.dp
/** Three covers in a row on a phone 360 dp wide. */
private val MinCoverWidth = 96.dp
private val CurrentCoverWidth = 84.dp
