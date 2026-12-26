package com.hintreader.app.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hintreader.app.HintReaderApplication
import com.hintreader.app.catalog.DownloadState
import com.hintreader.app.catalog.Downloads
import com.hintreader.app.data.BookEntity
import com.hintreader.catalog.Catalog
import com.hintreader.catalog.CatalogDetails
import com.hintreader.catalog.CatalogError
import com.hintreader.catalog.CatalogException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The page of a book in the catalog. All null while it is loading. */
data class CatalogBookState(
    val details: CatalogDetails? = null,
    val error: CatalogError? = null,
    val download: DownloadState? = null,
    /** The book in the library, once it is there. */
    val libraryId: Long? = null,
)

class CatalogBookViewModel(
    private val bookId: Int,
    private val catalog: Catalog,
    libraryBooks: Flow<List<BookEntity>>,
    private val downloads: Downloads,
) : ViewModel() {

    private val details = MutableStateFlow<CatalogDetails?>(null)
    private val error = MutableStateFlow<CatalogError?>(null)

    val state: StateFlow<CatalogBookState> =
        combine(details, error, downloads.states, libraryBooks) { details, error, downloads, books ->
            CatalogBookState(details, error, downloads[bookId], books.firstOrNull { it.gutenbergId == bookId }?.id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogBookState())

    init {
        load()
    }

    fun load() {
        error.value = null
        viewModelScope.launch {
            try {
                details.value = withContext(Dispatchers.IO) { catalog.details(bookId) }
            } catch (e: CatalogException) {
                error.value = e.error
            }
        }
    }

    fun download() {
        details.value?.let(downloads::start)
    }

    fun cancel() = downloads.cancel(bookId)

    companion object {
        fun factory(bookId: Int): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HintReaderApplication).container
                CatalogBookViewModel(bookId, container.catalog, container.library.books, container.downloads)
            }
        }
    }
}
