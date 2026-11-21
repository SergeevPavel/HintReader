package com.hintreader.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hintreader.app.ui.library.LibraryScreen
import com.hintreader.app.ui.reader.ReaderScreen
import com.hintreader.app.ui.settings.SettingsScreen

object Routes {
    const val LIBRARY = "library"
    const val READER = "reader/{bookId}"
    const val SETTINGS = "settings"
    fun reader(bookId: Long) = "reader/$bookId"
}

/** [openBookRequest]: a book to open right away (from an intent); reported back once handled. */
@Composable
fun HintReaderNavHost(openBookRequest: Long? = null, onOpenRequestHandled: () -> Unit = {}) {
    val nav = rememberNavController()
    LaunchedEffect(openBookRequest) {
        if (openBookRequest != null) {
            nav.navigate(Routes.reader(openBookRequest)) { popUpTo(Routes.LIBRARY) }
            onOpenRequestHandled()
        }
    }
    NavHost(navController = nav, startDestination = Routes.LIBRARY) {
        composable(Routes.LIBRARY) {
            LibraryScreen(
                onOpenBook = { id -> nav.navigate(Routes.reader(id)) },
                onSettings = { nav.navigate(Routes.SETTINGS) },
            )
        }
        composable(
            Routes.READER,
            arguments = listOf(navArgument("bookId") { type = NavType.LongType }),
        ) { entry ->
            ReaderScreen(
                bookId = entry.arguments!!.getLong("bookId"),
                onBack = { nav.popBackStack() },
                onSettings = { nav.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { nav.popBackStack() })
        }
    }
}
