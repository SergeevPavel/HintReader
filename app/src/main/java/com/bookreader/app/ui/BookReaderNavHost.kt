package com.bookreader.app.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bookreader.app.ui.library.LibraryScreen
import com.bookreader.app.ui.reader.ReaderScreen

object Routes {
    const val LIBRARY = "library"
    const val READER = "reader/{bookId}"
    fun reader(bookId: Long) = "reader/$bookId"
}

@Composable
fun BookReaderNavHost() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.LIBRARY) {
        composable(Routes.LIBRARY) {
            LibraryScreen(onOpenBook = { id -> nav.navigate(Routes.reader(id)) })
        }
        composable(
            Routes.READER,
            arguments = listOf(navArgument("bookId") { type = NavType.LongType }),
        ) { entry ->
            ReaderScreen(
                bookId = entry.arguments!!.getLong("bookId"),
                onBack = { nav.popBackStack() },
            )
        }
    }
}
