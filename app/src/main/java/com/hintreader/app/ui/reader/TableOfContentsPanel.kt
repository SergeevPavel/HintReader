package com.hintreader.app.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hintreader.app.R
import com.hintreader.app.reader.layout.TocItem
import com.hintreader.app.reader.layout.currentTocIndex
import com.hintreader.app.reader.layout.tableOfContents
import com.hintreader.app.reader.layout.tocPath
import com.hintreader.app.reader.layout.visibleTocRows

private val TocPanelWidth = 400.dp
private val LevelIndent = 20.dp
private val ArrowSize = 48.dp

/**
 * Left panel with the table of contents. [opening] counts the times it was opened: each time
 * it starts at the chapter being read, with only the parts around that chapter open.
 */
@Composable
internal fun TableOfContentsPanel(state: ReaderState.Ready?, opening: Int, onSelect: (pageIndex: Int) -> Unit) {
    ModalDrawerSheet(Modifier.fillMaxWidth(0.85f).widthIn(max = TocPanelWidth)) {
        if (state != null) {
            val items = remember(state.book, state.pagination) {
                tableOfContents(state.book.toc, state.pagination, state.book.notesStart)
            }
            val current = currentTocIndex(items, state.pagination.pages[state.pageIndex].start.blockIndex)
            key(opening) { TableOfContentsList(state.title, items, current, onSelect) }
        }
    }
}

@Composable
internal fun TableOfContentsList(bookTitle: String, items: List<TocItem>, current: Int, onSelect: (pageIndex: Int) -> Unit) {
    val path = remember(items, current) { tocPath(items, current) }
    var expanded by remember { mutableStateOf(path.toSet()) }
    val rows = remember(items, expanded) { visibleTocRows(items, expanded) }
    // The chapter being read, or the closed part it is in.
    val selected = path.lastOrNull { it in rows }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (rows.indexOf(selected) - 3).coerceAtLeast(0))
    val nested = items.any { it.hasChildren }
    Column {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)) {
            Text(stringResource(R.string.toc_title), style = MaterialTheme.typography.titleLarge)
            Text(
                bookTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HorizontalDivider()
        if (items.isEmpty()) {
            Text(
                stringResource(R.string.toc_empty),
                modifier = Modifier.padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(state = listState, contentPadding = PaddingValues(vertical = 8.dp)) {
                items(rows, key = { it }) { index ->
                    TocRow(
                        items[index],
                        selected = index == selected,
                        nested = nested,
                        expanded = index in expanded,
                        onToggle = { expanded = if (index in expanded) expanded - index else expanded + index },
                        onClick = { onSelect(items[index].pageIndex) },
                    )
                }
            }
        }
    }
}

/** [nested]: the book has levels, so every row leaves room for the arrow. */
@Composable
private fun TocRow(item: TocItem, selected: Boolean, nested: Boolean, expanded: Boolean, onToggle: () -> Unit, onClick: () -> Unit) {
    val background = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(background)
            .semantics { this.selected = selected }
            .clickable(onClick = onClick)
            .padding(start = if (nested) LevelIndent * item.level else 16.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.hasChildren) {
            IconButton(onClick = onToggle, modifier = Modifier.size(ArrowSize)) {
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(if (expanded) R.string.toc_collapse else R.string.toc_expand, item.title),
                )
            }
        } else if (nested) {
            Box(Modifier.width(ArrowSize))
        }
        Text(
            item.title,
            modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            (item.pageIndex + 1).toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
