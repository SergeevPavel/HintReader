package com.hintreader.app.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hintreader.app.ui.library.BookDetailsScreen
import com.hintreader.app.ui.library.LibraryScreen
import com.hintreader.app.ui.reader.ReaderScreen
import com.hintreader.app.ui.settings.SettingsScreen

object Routes {
    const val LIBRARY = "library"
    const val READER = "reader/{bookId}"
    const val SETTINGS = "settings"
    const val DETAILS = "details/{bookId}"
    fun reader(bookId: Long) = "reader/$bookId"
    fun details(bookId: Long) = "details/$bookId"
}

/**
 * [openBookRequest]: a book to open right away (from an intent); [openFileRequest]: a file from
 * another app, imported by the library, which then opens it. Both are reported back once handled.
 */
@Composable
fun HintReaderNavHost(
    openBookRequest: Long? = null,
    onOpenRequestHandled: () -> Unit = {},
    openFileRequest: Uri? = null,
    onOpenFileHandled: () -> Unit = {},
) {
    val nav = rememberNavController()
    LaunchedEffect(openFileRequest) {
        // From wherever the app was (another book, settings): the library takes over.
        if (openFileRequest != null) nav.popBackStack(Routes.LIBRARY, inclusive = false)
    }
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
                onDetails = { id -> nav.navigate(Routes.details(id)) },
                openFileRequest = openFileRequest,
                onOpenFileHandled = onOpenFileHandled,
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
        composable(
            Routes.DETAILS,
            arguments = listOf(navArgument("bookId") { type = NavType.LongType }),
        ) { entry ->
            BookDetailsScreen(
                bookId = entry.arguments!!.getLong("bookId"),
                onBack = { nav.popBackStack() },
                // Back from the reader returns to the library, not to the details.
                onRead = { id -> nav.navigate(Routes.reader(id)) { popUpTo(Routes.LIBRARY) } },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { nav.popBackStack() })
        }
    }
}
