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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.LazyGridState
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
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hintreader.app.R
import com.hintreader.app.data.BookEntity
import com.hintreader.app.library.LibrarySort
import com.hintreader.app.library.Shelf

/** What can be done with a book of the library: a tap opens it, a long press offers the rest. */
internal class BookActions(val open: (BookEntity) -> Unit, val details: (BookEntity) -> Unit, val delete: (BookEntity) -> Unit)

/** The first tab: the book being read on top, then as many of the others, opened or added last first, as the screen holds. */
@Composable
internal fun RecentView(state: LibraryState, actions: BookActions, onAllBooks: () -> Unit, contentPadding: PaddingValues) {
    val (current, others) = state.recent
    val scroll = rememberScrollState()
    // Saved: a book is opened on another screen.
    val top = (current ?: others.firstOrNull())?.id
    var shown by rememberSaveable { mutableStateOf(top) }
    LaunchedEffect(top) {
        if (shown != top) scroll.scrollTo(0)
        shown = top
    }
    val bottom = contentPadding.calculateBottomPadding()
    BoxWithConstraints(Modifier.fillMaxSize().sidePadding(contentPadding).padding(top = contentPadding.calculateTopPadding())) {
        val isWide = maxWidth >= WideScreen
        FittingRows(
            others,
            columns = if (isWide) 2 else 1,
            space = constraints.maxHeight - with(LocalDensity.current) { bottom.roundToPx() },
            top = { if (current != null) CurrentBook(current, actions, if (isWide) 88.dp else 84.dp) },
            more = { AllBooksRow(state.books.size, onAllBooks) },
            modifier = Modifier.verticalScroll(scroll).padding(bottom = bottom),
        ) { book -> BookRow(book, actions, isWide) }
    }
}

/**
 * [top] and, under it, whole rows of [books], as many as fit in the height [space]: a page that
 * does not scroll. [more] stands between them if books are left out. Where not even one row fits
 * (a phone on its side, a very large font), there are a few rows all the same, to be scrolled.
 */
@Composable
private fun FittingRows(
    books: List<BookEntity>,
    columns: Int,
    space: Int,
    top: @Composable () -> Unit,
    more: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    row: @Composable (BookEntity) -> Unit,
) {
    SubcomposeLayout(modifier) { constraints ->
        val width = constraints.maxWidth
        val margin = 8.dp.roundToPx()
        val lines = books.chunked(columns)
        val measured = mutableListOf<List<Placeable>>()
        /** Measures no more rows than are asked for. */
        fun line(index: Int): List<Placeable> {
            while (measured.size <= index) {
                measured += lines[measured.size].map { book -> subcompose(book.id) { row(book) }.single().measure(Constraints.fixedWidth(width / columns)) }
            }
            return measured[index]
        }
        fun countIn(height: Int): Int {
            var left = height
            return lines.indices.takeWhile { index -> left -= line(index).height(); left >= 0 }.size
        }

        val head = subcompose("top", top).map { it.measure(Constraints.fixedWidth(width)) }.toMutableList()
        val free = space - 2 * margin - head.sumOf { it.height }
        var count = countIn(free)
        if (count < lines.size) {
            val bar = subcompose("more", more).map { it.measure(Constraints.fixedWidth(width)) }
            head += bar
            count = countIn(free - bar.height()).takeIf { it > 0 } ?: minOf(ROWS_TO_SCROLL, lines.size)
        }
        val shown = List(count) { line(it) }
        layout(width, 2 * margin + head.sumOf { it.height } + shown.sumOf { it.height() }) {
            var y = margin
            for (item in head) {
                item.placeRelative(0, y)
                y += item.height
            }
            for (items in shown) {
                items.forEachIndexed { column, item -> item.placeRelative(column * (width / columns), y) }
                y += items.height()
            }
        }
    }
}

private fun List<Placeable>.height() = maxOfOrNull { it.height } ?: 0

private const val ROWS_TO_SCROLL = 4

@Composable
private fun AllBooksRow(count: Int, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = SideMargin, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.recent_books), fontSize = 14.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Row(
            Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(start = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.all_books), fontSize = 15.sp)
            Text("$count", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Every book, in the order the reader chooses. */
@Composable
internal fun AllBooks(state: LibraryState, actions: BookActions, onSort: (LibrarySort) -> Unit, contentPadding: PaddingValues) {
    val gridState = rememberLazyGridState()
    var shown by rememberSaveable { mutableStateOf(state.sort) }
    LaunchedEffect(state.sort) {
        if (shown != state.sort) gridState.scrollToItem(0)
        shown = state.sort
    }
    RowsGrid(contentPadding, gridState) { isWide ->
        wideItem("sort") { SortButton(state.sort, state.sorts, onSort) }
        items(state.books, key = { it.id }) { book -> BookRow(book, actions, isWide) }
    }
}

@Composable
private fun SortButton(sort: LibrarySort, sorts: List<LibrarySort>, onSort: (LibrarySort) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.padding(horizontal = SideMargin)) {
        Row(
            Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.DropdownList) { menu = true }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(sortName(sort), fontSize = 15.sp)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            for (option in sorts) {
                DropdownMenuItem(
                    text = { Text(sortName(option)) },
                    trailingIcon = { if (option == sort) Icon(Icons.Default.Check, contentDescription = null) },
                    onClick = { menu = false; onSort(option) },
                    modifier = Modifier.semantics { selected = option == sort },
                )
            }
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

/** Authors or genres that have a book, with the number of their books. */
@Composable
internal fun ShelvesView(shelves: List<Shelf>, onShelf: (Shelf) -> Unit, contentPadding: PaddingValues, gridState: LazyGridState = rememberLazyGridState()) {
    RowsGrid(contentPadding, gridState) {
        items(shelves, key = { it.key }) { shelf -> NameRow(shelfName(shelf), onClick = { onShelf(shelf) }, count = shelf.books.size) }
    }
}

@Composable
internal fun shelfName(shelf: Shelf) = shelf.title ?: stringResource(R.string.unknown_author)

@Composable
internal fun BookRow(book: BookEntity, actions: BookActions, isWide: Boolean) {
    val series = book.seriesName?.let { name -> book.seriesNumber?.let { stringResource(R.string.series_format, name, it) } ?: name }
    BookWithMenu(book, actions) {
        BookRowLayout(
            book.title,
            listOfNotNull(book.authors.ifEmpty { null }, series),
            isWide,
            cover = { width -> BookCover(book, width) },
            note = { ReadingProgress(book.readingProgress, Modifier.padding(top = 3.dp).widthIn(max = 220.dp).fillMaxWidth()) },
        )
    }
}

@Composable
private fun CurrentBook(book: BookEntity, actions: BookActions, coverWidth: Dp) {
    Column {
        BookWithMenu(book, actions, Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = SideMargin, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BookCover(book, coverWidth)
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
        HorizontalDivider(Modifier.padding(horizontal = SideMargin).padding(top = 10.dp, bottom = 6.dp))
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
