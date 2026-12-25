package com.hintreader.app.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hintreader.app.R
import com.hintreader.app.ui.library.LibraryTheme

enum class HomePlace(@param:StringRes val title: Int, val icon: ImageVector) {
    Library(R.string.library_title, Icons.AutoMirrored.Filled.LibraryBooks),
    FindBooks(R.string.find_books, Icons.Default.Public),
}

/**
 * The two places of the app with the bar between them; each keeps its tab and scroll position.
 * [library] and [findBooks] get the bar for their layout; [library] also a way to the catalog.
 */
@Composable
internal fun HomeScreen(
    /** A file to add to the library: the library must be shown. */
    showLibrary: Boolean,
    library: @Composable (bar: @Composable () -> Unit, onFindBooks: () -> Unit) -> Unit,
    findBooks: @Composable (bar: @Composable () -> Unit) -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf(HomePlace.Library) }
    if (showLibrary) chosen = HomePlace.Library
    val place = chosen
    BackHandler(enabled = place != HomePlace.Library) { chosen = HomePlace.Library }
    val states = rememberSaveableStateHolder()
    // A phone on its side: a bar at the bottom would leave a third of the screen for the books.
    val isLow = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < 480.dp
    val bar: @Composable () -> Unit = { if (!isLow) HomeBar(place, onSelect = { chosen = it }) }
    Row {
        if (isLow) LibraryTheme { HomeRail(place, onSelect = { chosen = it }) }
        Box(Modifier.weight(1f).consumeWindowInsets(if (isLow) NavigationRailDefaults.windowInsets.only(WindowInsetsSides.Start) else WindowInsets(0))) {
            states.SaveableStateProvider(place) {
                when (place) {
                    HomePlace.Library -> library(bar) { chosen = HomePlace.FindBooks }
                    HomePlace.FindBooks -> findBooks(bar)
                }
            }
        }
    }
}

/** The bar on the left side of a low screen. */
@Composable
private fun HomeRail(selected: HomePlace, onSelect: (HomePlace) -> Unit) {
    val colors = MaterialTheme.colorScheme
    NavigationRail(containerColor = colors.surfaceContainerLow) {
        Spacer(Modifier.weight(1f))
        for (place in HomePlace.entries) {
            NavigationRailItem(
                selected = place == selected,
                onClick = { onSelect(place) },
                icon = { Icon(place.icon, contentDescription = null) },
                label = { Text(stringResource(place.title)) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = colors.onSecondaryContainer,
                    selectedTextColor = colors.onSurface,
                    indicatorColor = colors.secondaryContainer,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant,
                ),
            )
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun HomeBar(selected: HomePlace, onSelect: (HomePlace) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column {
        HorizontalDivider()
        NavigationBar(containerColor = colors.surfaceContainerLow) {
            for (place in HomePlace.entries) {
                NavigationBarItem(
                    selected = place == selected,
                    onClick = { onSelect(place) },
                    icon = { Icon(place.icon, contentDescription = null) },
                    label = { Text(stringResource(place.title)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.onSecondaryContainer,
                        selectedTextColor = colors.onSurface,
                        indicatorColor = colors.secondaryContainer,
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}
