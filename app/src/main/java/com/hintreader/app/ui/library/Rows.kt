package com.hintreader.app.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hintreader.app.R

/** The lists of the library and of the catalog: one column of rows, on a wide screen two. */
@Composable
internal fun RowsGrid(
    contentPadding: PaddingValues,
    gridState: LazyGridState = rememberLazyGridState(),
    modifier: Modifier = Modifier,
    content: LazyGridScope.(isWide: Boolean) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize().sidePadding(contentPadding)) {
        val isWide = maxWidth >= WideScreen
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (isWide) 2 else 1),
            state = gridState,
            contentPadding = PaddingValues(top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 8.dp),
            modifier = Modifier.fillMaxSize(),
        ) { content(isWide) }
    }
}

/** An item as wide as the screen. */
internal fun LazyGridScope.wideItem(key: Any, content: @Composable () -> Unit) = item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

/** The sides of [contentPadding]: room for a camera or the system's buttons when the screen is turned. */
@Composable
internal fun Modifier.sidePadding(contentPadding: PaddingValues): Modifier {
    val direction = LocalLayoutDirection.current
    return padding(start = contentPadding.calculateStartPadding(direction), end = contentPadding.calculateEndPadding(direction))
}

/**
 * A book in a list, of the library and of the catalog alike: [cover] in the width it is given,
 * title, [lines] about it and, under them, [note].
 */
@Composable
internal fun BookRowLayout(
    title: String,
    lines: List<String>,
    isWide: Boolean,
    modifier: Modifier = Modifier,
    cover: @Composable (width: Dp) -> Unit,
    note: @Composable () -> Unit,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = SideMargin, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        cover(if (isWide) 66.dp else 60.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontFamily = FontFamily.Serif, fontSize = 17.sp, lineHeight = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            for (line in lines) {
                Text(
                    line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            note()
        }
    }
}

/** An author or a genre; opens its books. [count]: how many there are, if known. */
@Composable
internal fun NameRow(name: String, onClick: () -> Unit, count: Int? = null) {
    Column(Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = SideMargin, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            // Two lines are as high as one, so that the dividers of two columns stand level.
            Text(name, fontFamily = FontFamily.Serif, fontSize = 17.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
            if (count != null) {
                val spoken = pluralStringResource(R.plurals.books_count, count, count)
                Text(
                    "$count", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp).semantics { contentDescription = spoken },
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider(Modifier.padding(horizontal = SideMargin))
    }
}

/** The top of the library and of the catalog: name, [actions] and, in [content], search and tabs. Lists scroll under it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PageHeader(title: String, actions: @Composable RowScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
        TopAppBar(
            title = {
                Text(
                    title, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 26.sp,
                    modifier = Modifier.padding(start = 4.dp), // level with the covers
                )
            },
            actions = actions,
        )
        content()
    }
}

/** Looks like the search field and opens the screen with it. */
@Composable
internal fun SearchButton(hint: String, onClick: () -> Unit) {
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
        Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal val SideMargin = 20.dp

/** From this width on, lists have two columns. */
internal val WideScreen = 600.dp
