package com.hintreader.app.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hintreader.app.HintReaderApplication
import com.hintreader.app.data.BookEntity
import com.hintreader.catalog.Catalog
import com.hintreader.catalog.CatalogBook
import com.hintreader.catalog.CatalogError
import com.hintreader.catalog.CatalogException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What a list of the catalog shows. */
sealed interface CatalogQuery {
    data object Popular : CatalogQuery
    data class Author(val id: Int) : CatalogQuery
    data class Category(val id: Int) : CatalogQuery
    data class Search(val words: String) : CatalogQuery
}

data class CatalogListState(
    val books: List<CatalogBook> = emptyList(),
    val loading: Boolean = false,
    /** Loading stopped; asked again only when the reader wants to. */
    val error: CatalogError? = null,
    /** There is more after [books]. */
    val hasMore: Boolean = false,
)

/** A list of the catalog that grows as it is scrolled. Asks the site only for what is shown. */
class CatalogListViewModel(
    private val catalog: Catalog,
    libraryBooks: Flow<List<BookEntity>>,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _state = MutableStateFlow(CatalogListState())
    val state: StateFlow<CatalogListState> = _state.asStateFlow()

    /** Numbers of the books already downloaded. */
    val downloaded: StateFlow<Set<Int>> = libraryBooks
        .map { books -> books.mapNotNullTo(HashSet()) { it.gutenbergId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private var query: CatalogQuery? = null
    private var next: String? = null
    private var loading: Job? = null

    /** Shows [query] from its start; does nothing if it is shown already. */
    fun open(query: CatalogQuery) {
        if (query == this.query) return
        this.query = query
        loading?.cancel()
        next = null
        _state.value = CatalogListState()
        load()
    }

    /** The end of the list is in sight. */
    fun loadMore() {
        if (next != null && _state.value.error == null) load()
    }

    fun retry() = load()

    private fun load() {
        val query = query ?: return
        if (loading?.isActive == true) return
        _state.update { it.copy(loading = true, error = null) }
        loading = viewModelScope.launch {
            try {
                val from = next
                val page = withContext(io) {
                    when {
                        from != null -> catalog.page(from)
                        query is CatalogQuery.Author -> catalog.byAuthor(query.id)
                        query is CatalogQuery.Category -> catalog.byCategory(query.id)
                        query is CatalogQuery.Search -> catalog.search(query.words)
                        else -> catalog.popular()
                    }
                }
                next = page.next
                // The order can change between two requests: the same book may come again.
                _state.update { CatalogListState((it.books + page.books).distinctBy { book -> book.id }, hasMore = page.next != null) }
            } catch (e: CatalogException) {
                _state.update { it.copy(loading = false, error = e.error) }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HintReaderApplication
                CatalogListViewModel(app.container.catalog, app.container.library.books)
            }
        }
    }
}
