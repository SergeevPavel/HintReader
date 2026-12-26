package com.hintreader.app.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hintreader.app.ui.about.AboutScreen
import com.hintreader.app.ui.about.Credit
import com.hintreader.app.ui.about.LicenceScreen
import com.hintreader.app.ui.catalog.CatalogBookScreen
import com.hintreader.app.ui.catalog.CatalogListScreen
import com.hintreader.app.ui.catalog.CatalogQuery
import com.hintreader.app.ui.catalog.CatalogScreen
import com.hintreader.app.ui.catalog.CatalogSearchScreen
import com.hintreader.app.ui.history.HistoryScreen
import com.hintreader.app.ui.library.AllBooksScreen
import com.hintreader.app.ui.library.BookDetailsScreen
import com.hintreader.app.ui.library.LibraryScreen
import com.hintreader.app.ui.library.LibrarySearchScreen
import com.hintreader.app.ui.library.ShelfKind
import com.hintreader.app.ui.library.ShelfScreen
import com.hintreader.app.ui.reader.ReaderScreen
import com.hintreader.app.ui.settings.AiSettingsScreen
import com.hintreader.app.ui.settings.SettingsScreen

object Routes {
    const val LIBRARY = "library"
    const val READER = "reader/{bookId}"
    const val SETTINGS = "settings"
    const val AI_SETTINGS = "settings/ai"
    const val HISTORY = "settings/history"
    const val DETAILS = "details/{bookId}"
    const val SEARCH = "search"
    const val SHELF = "shelf/{kind}?key={key}"
    const val ALL_BOOKS = "books"
    const val CATALOG_SEARCH = "catalog/search?words={words}"
    const val CATALOG_AUTHOR = "catalog/author/{id}?name={name}"
    const val CATALOG_CATEGORY = "catalog/category/{id}?name={name}"
    const val CATALOG_BOOK = "catalog/book/{id}"
    const val ABOUT = "about"
    const val LICENCE = "licence/{creditId}"
    fun licence(credit: Credit) = "licence/${credit.id}"
    fun reader(bookId: Long) = "reader/$bookId"
    fun details(bookId: Long) = "details/$bookId"
    fun catalogSearch(words: String) = "catalog/search?words=${Uri.encode(words)}"
    fun catalogAuthor(id: Int, name: String) = "catalog/author/$id?name=${Uri.encode(name)}"
    fun catalogCategory(id: Int, name: String) = "catalog/category/$id?name=${Uri.encode(name)}"
    fun catalogBook(id: Int) = "catalog/book/$id"
    /** [key]: of the [com.hintreader.app.library.Shelf]; empty for books without an author. */
    fun shelf(kind: ShelfKind, key: String) = "shelf/$kind?key=${Uri.encode(key)}"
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
            HomeScreen(
                showLibrary = openFileRequest != null,
                library = { bar, onFindBooks ->
                    LibraryScreen(
                        onOpenBook = { id -> nav.navigate(Routes.reader(id)) },
                        onSettings = { nav.navigate(Routes.SETTINGS) },
                        onDetails = { id -> nav.navigate(Routes.details(id)) },
                        onSearch = { nav.navigate(Routes.SEARCH) },
                        onShelf = { kind, key -> nav.navigate(Routes.shelf(kind, key)) },
                        onAllBooks = { nav.navigate(Routes.ALL_BOOKS) },
                        onFindBooks = onFindBooks,
                        bottomBar = bar,
                        openFileRequest = openFileRequest,
                        onOpenFileHandled = onOpenFileHandled,
                    )
                },
                findBooks = { bar ->
                    CatalogScreen(
                        onBook = { id -> nav.navigate(Routes.catalogBook(id)) },
                        onAuthor = { id, name -> nav.navigate(Routes.catalogAuthor(id, name)) },
                        onCategory = { id, name -> nav.navigate(Routes.catalogCategory(id, name)) },
                        onSearch = { nav.navigate(Routes.catalogSearch("")) },
                        onSettings = { nav.navigate(Routes.SETTINGS) },
                        bottomBar = bar,
                    )
                },
            )
        }
        composable(Routes.ALL_BOOKS) {
            AllBooksScreen(
                onBack = { nav.popBackStack() },
                onOpenBook = { id -> nav.navigate(Routes.reader(id)) },
                onDetails = { id -> nav.navigate(Routes.details(id)) },
            )
        }
        catalog(nav)
        composable(Routes.SEARCH) {
            LibrarySearchScreen(
                onBack = { nav.popBackStack() },
                onOpenBook = { id -> nav.navigate(Routes.reader(id)) },
                onDetails = { id -> nav.navigate(Routes.details(id)) },
                onAuthor = { key -> nav.navigate(Routes.shelf(ShelfKind.Author, key)) },
                onFindOnline = { words -> nav.navigate(Routes.catalogSearch(words)) },
            )
        }
        composable(
            Routes.SHELF,
            arguments = listOf(
                navArgument("kind") { type = NavType.StringType },
                navArgument("key") { defaultValue = "" },
            ),
        ) { entry ->
            ShelfScreen(
                kind = ShelfKind.valueOf(entry.arguments!!.getString("kind")!!),
                shelfKey = entry.arguments!!.getString("key").orEmpty(),
                onBack = { nav.popBackStack() },
                onOpenBook = { id -> nav.navigate(Routes.reader(id)) },
                onDetails = { id -> nav.navigate(Routes.details(id)) },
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
            SettingsScreen(
                onBack = { nav.popBackStack() },
                onAbout = { nav.navigate(Routes.ABOUT) },
                onAi = { nav.navigate(Routes.AI_SETTINGS) },
                onHistory = { nav.navigate(Routes.HISTORY) },
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(onBack = { nav.popBackStack() })
        }
        composable(Routes.AI_SETTINGS) {
            AiSettingsScreen(onBack = { nav.popBackStack() })
        }
        composable(Routes.ABOUT) {
            AboutScreen(onBack = { nav.popBackStack() }, onCredit = { nav.navigate(Routes.licence(it)) })
        }
        composable(Routes.LICENCE) { entry ->
            val credit = Credit.byId(entry.arguments?.getString("creditId"))
            if (credit == null) LaunchedEffect(Unit) { nav.popBackStack() } else LicenceScreen(credit, onBack = { nav.popBackStack() })
        }
    }
}

/** The screens of the catalog behind "Find books". */
private fun NavGraphBuilder.catalog(nav: NavController) {
    val onBook = { id: Int -> nav.navigate(Routes.catalogBook(id)) }
    composable(Routes.CATALOG_SEARCH, arguments = listOf(navArgument("words") { defaultValue = "" })) { entry ->
        CatalogSearchScreen(entry.arguments!!.getString("words").orEmpty(), onBack = { nav.popBackStack() }, onBook = onBook)
    }
    val list = listOf(navArgument("id") { type = NavType.IntType }, navArgument("name") { defaultValue = "" })
    composable(Routes.CATALOG_AUTHOR, arguments = list) { entry ->
        val query = CatalogQuery.Author(entry.arguments!!.getInt("id"))
        CatalogListScreen(query, entry.arguments!!.getString("name").orEmpty(), onBack = { nav.popBackStack() }, onBook = onBook)
    }
    composable(Routes.CATALOG_CATEGORY, arguments = list) { entry ->
        val query = CatalogQuery.Category(entry.arguments!!.getInt("id"))
        CatalogListScreen(query, entry.arguments!!.getString("name").orEmpty(), onBack = { nav.popBackStack() }, onBook = onBook)
    }
    composable(Routes.CATALOG_BOOK, arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
        CatalogBookScreen(
            bookId = entry.arguments!!.getInt("id"),
            onBack = { nav.popBackStack() },
            onRead = { id -> nav.navigate(Routes.reader(id)) },
            onAuthor = { id, name -> nav.navigate(Routes.catalogAuthor(id, name)) },
        )
    }
}
